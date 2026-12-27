package com.logamee.app.audio

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class AudiobookVoice(
    val id: String,
    val label: String,
    val shortLabel: String,
    val edgeVoiceName: String?,
    val isNeural: Boolean
) {
    XIAOXIAO("xiaoxiao", "晓晓（自然女声）", "晓晓", "zh-CN-XiaoxiaoNeural", true),
    YUNXI("yunxi", "云希（阳光男声）", "云希", "zh-CN-YunxiNeural", true),
    YUNJIAN("yunjian", "云健（沉稳播音）", "云健", "zh-CN-YunjianNeural", true),
    SYSTEM("system", "系统离线语音", "系统离线", null, false)
}

object EdgeTtsSynthesizer {
    private const val TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val CHROMIUM_FULL_VERSION = "143.0.3650.75"
    private const val SEC_MS_GEC_VERSION = "1-$CHROMIUM_FULL_VERSION"
    private const val WIN_EPOCH_OFFSET_SECONDS = 11644473600L

    private val wsClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun synthesizeToMp3(
        context: Context,
        text: String,
        voiceName: String,
        speed: Float
    ): File = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "Empty text" }

        val ratePercent = ((speed - 1.0f) * 100f).roundToInt().coerceIn(-50, 100)
        val rateStr = if (ratePercent >= 0) "+$ratePercent%" else "$ratePercent%"

        val reqId = UUID.randomUUID().toString().replace("-", "")
        val muid = UUID.randomUUID().toString().replace("-", "").uppercase(Locale.US)
        val secMsGec = generateSecMsGec()
        val url = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1" +
            "?TrustedClientToken=$TRUSTED_CLIENT_TOKEN" +
            "&Sec-MS-GEC=$secMsGec" +
            "&Sec-MS-GEC-Version=$SEC_MS_GEC_VERSION" +
            "&ConnectionId=$reqId"

        val request = Request.Builder()
            .url(url)
            .header("Pragma", "no-cache")
            .header("Cache-Control", "no-cache")
            .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
            .header("Cookie", "muid=$muid;")
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0"
            )
            .build()

        val result = CompletableDeferred<ByteArray>()
        val audioBuffer = ByteArrayOutputStream()

        val socket = wsClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val ts = rfc1123Timestamp()
                    val configMsg =
                        "X-Timestamp:$ts\r\n" +
                            "Content-Type:application/json; charset=utf-8\r\n" +
                            "Path:speech.config\r\n\r\n" +
                            "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"false\"},\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}"
                    webSocket.send(configMsg)

                    val ssml =
                        "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='zh-CN'>" +
                            "<voice name='$voiceName'>" +
                            "<prosody pitch='+0Hz' rate='$rateStr' volume='+0%'>" +
                            escapeXml(cleanText) +
                            "</prosody></voice></speak>"
                    val ssmlMsg =
                        "X-RequestId:$reqId\r\n" +
                            "Content-Type:application/ssml+xml\r\n" +
                            "X-Timestamp:${ts}Z\r\n" +
                            "Path:ssml\r\n\r\n" +
                            ssml
                    webSocket.send(ssmlMsg)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (text.contains("Path:turn.end")) {
                        if (!result.isCompleted) {
                            result.complete(audioBuffer.toByteArray())
                        }
                        webSocket.close(1000, "done")
                    }
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    val arr = bytes.toByteArray()
                    if (arr.size < 2) return
                    val headerLen = ((arr[0].toInt() and 0xFF) shl 8) or (arr[1].toInt() and 0xFF)
                    val audioStart = 2 + headerLen
                    if (audioStart < arr.size) {
                        val headerStr = String(arr, 2, headerLen, Charsets.UTF_8)
                        if (headerStr.contains("Path:audio")) {
                            audioBuffer.write(arr, audioStart, arr.size - audioStart)
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (!result.isCompleted) {
                        result.completeExceptionally(t)
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (!result.isCompleted) {
                        val data = audioBuffer.toByteArray()
                        if (data.isNotEmpty()) {
                            result.complete(data)
                        } else {
                            result.completeExceptionally(IllegalStateException("Edge TTS closed without audio ($code)"))
                        }
                    }
                }
            }
        )

        val mp3Bytes = try {
            withTimeout(12_000L) { result.await() }
        } catch (e: Throwable) {
            socket.cancel()
            throw e
        }

        if (mp3Bytes.size < 128) {
            error("Edge TTS returned empty audio")
        }

        val dir = File(context.cacheDir, "tts_audio").apply { mkdirs() }
        val file = File(dir, "seg_$reqId.mp3")
        file.writeBytes(mp3Bytes)
        file
    }

    private fun generateSecMsGec(): String {
        val unixSeconds = System.currentTimeMillis() / 1000L
        var ticks = unixSeconds + WIN_EPOCH_OFFSET_SECONDS
        ticks -= ticks % 300L
        val ticks100ns = ticks * 10_000_000L
        val strToHash = "$ticks100ns$TRUSTED_CLIENT_TOKEN"
        val digest = MessageDigest.getInstance("SHA-256").digest(strToHash.toByteArray(Charsets.US_ASCII))
        return digest.joinToString("") { "%02X".format(it) }
    }

    private fun rfc1123Timestamp(): String {
        val fmt = SimpleDateFormat("EEE MMM dd yyyy HH:mm:ss 'GMT+0000 (Coordinated Universal Time)'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    private fun escapeXml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
