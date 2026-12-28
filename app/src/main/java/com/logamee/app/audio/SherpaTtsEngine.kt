package com.logamee.app.audio

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class NeuralSpeakerOption(
    val id: Int,
    val label: String
)

object SherpaTtsEngine {
    const val MODEL_NAME = "vits-icefall-zh-aishell3"
    const val MODEL_SIZE_LABEL = "约 30 MB"
    const val MODEL_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-icefall-zh-aishell3.tar.bz2"

    val SPEAKERS = listOf(
        NeuralSpeakerOption(0, "知性女声"),
        NeuralSpeakerOption(21, "温柔女声"),
        NeuralSpeakerOption(66, "沉稳男声"),
        NeuralSpeakerOption(99, "阳光男声"),
        NeuralSpeakerOption(120, "播音男声"),
        NeuralSpeakerOption(150, "清新女声")
    )

    // Serializes all native OfflineTts lifecycle & synthesis calls to prevent JNI use-after-free
    private val ttsMutex = Mutex()
    @Volatile
    private var offlineTts: OfflineTts? = null

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun getModelDir(context: Context): File =
        File(context.filesDir, "tts_models/$MODEL_NAME")

    fun isModelInstalled(context: Context): Boolean {
        val dir = getModelDir(context)
        return File(dir, "model.onnx").exists() &&
            File(dir, "tokens.txt").exists() &&
            File(dir, "lexicon.txt").exists()
    }

    suspend fun deleteModel(context: Context) = withContext(Dispatchers.IO) {
        ttsMutex.withLock {
            runCatching { offlineTts?.release() }
            offlineTts = null
            runCatching { getModelDir(context).deleteRecursively() }
        }
    }

    suspend fun downloadAndInstallModel(
        context: Context,
        onStatus: (String) -> Unit,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "tts_model_dl").apply { mkdirs() }
        val archiveFile = File(tempDir, "$MODEL_NAME.tar.bz2")
        archiveFile.delete()

        withContext(Dispatchers.Main) {
            onStatus("正在下载离线神经语音包（$MODEL_SIZE_LABEL）…")
            onProgress(0f)
        }

        val request = Request.Builder()
            .url(MODEL_URL)
            .header("User-Agent", "LogameeApp-Android/TTS")
            .build()
        val call = httpClient.newCall(request)

        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("下载失败 (HTTP ${resp.code})")
                }
                val body = resp.body ?: error("响应体为空")
                val total = body.contentLength().takeIf { it > 0L } ?: (31L * 1024L * 1024L)
                var lastReported = -1f
                body.byteStream().use { input ->
                    FileOutputStream(archiveFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            ensureActive()
                            output.write(buffer, 0, read)
                            downloaded += read
                            val p = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.88f)
                            if (abs(p - lastReported) >= 0.01f) {
                                lastReported = p
                                withContext(Dispatchers.Main) { onProgress(p) }
                            }
                        }
                        output.flush()
                    }
                }
            }

            withContext(Dispatchers.Main) {
                onStatus("正在解压语音模型…")
                onProgress(0.90f)
            }

            val extractRoot = File(tempDir, "extracted").apply {
                deleteRecursively()
                mkdirs()
            }

            FileInputStream(archiveFile).use { fis ->
                BufferedInputStream(fis).use { bis ->
                    BZip2CompressorInputStream(bis).use { bzIn ->
                        TarArchiveInputStream(bzIn).use { tarIn ->
                            var entry = tarIn.nextEntry
                            while (entry != null) {
                                ensureActive()
                                val cleanName = entry.name.removePrefix("./").trimStart('/')
                                if (cleanName.isNotBlank() && !cleanName.contains("..")) {
                                    val outFile = File(extractRoot, cleanName)
                                    if (entry.isDirectory) {
                                        outFile.mkdirs()
                                    } else {
                                        outFile.parentFile?.mkdirs()
                                        FileOutputStream(outFile).use { out ->
                                            tarIn.copyTo(out)
                                        }
                                    }
                                }
                                entry = tarIn.nextEntry
                            }
                        }
                    }
                }
            }

            val modelSourceDir = File(extractRoot, MODEL_NAME).takeIf { it.isDirectory }
                ?: extractRoot.listFiles()?.firstOrNull { it.isDirectory && File(it, "model.onnx").exists() }
                ?: extractRoot

            if (!File(modelSourceDir, "model.onnx").exists()) {
                error("模型文件不完整，请重试")
            }

            val targetDir = getModelDir(context)
            ttsMutex.withLock {
                runCatching { offlineTts?.release() }
                offlineTts = null
                targetDir.deleteRecursively()
                targetDir.parentFile?.mkdirs()
                if (!modelSourceDir.renameTo(targetDir)) {
                    modelSourceDir.copyRecursively(targetDir, overwrite = true)
                }
            }

            archiveFile.delete()
            extractRoot.deleteRecursively()
            withContext(Dispatchers.Main) {
                onProgress(1f)
                onStatus("离线神经语音包已就绪")
            }
        } catch (e: CancellationException) {
            call.cancel()
            archiveFile.delete()
            throw e
        }
    }

    suspend fun synthesizeToWav(
        context: Context,
        text: String,
        speakerId: Int,
        speed: Float
    ): File = withContext(Dispatchers.IO) {
        ttsMutex.withLock {
            val tts = getOrInitTtsLocked(context) ?: error("离线神经语音包未安装")
            val safeSid = speakerId.coerceIn(0, (tts.numSpeakers() - 1).coerceAtLeast(0))
            val safeSpeed = speed.coerceIn(0.6f, 2.0f)
            val audio = tts.generate(text = text.trim(), sid = safeSid, speed = safeSpeed)
            if (audio.samples.isEmpty()) {
                error("本地合成音频为空")
            }
            val outDir = File(context.cacheDir, "tts_audio").apply { mkdirs() }
            val wavFile = File(outDir, "sherpa_${UUID.randomUUID()}.wav")
            val saved = audio.save(wavFile.absolutePath)
            if (!saved || !wavFile.exists() || wavFile.length() < 128) {
                error("写入本地 WAV 失败")
            }
            wavFile
        }
    }

    private fun getOrInitTtsLocked(context: Context): OfflineTts? {
        if (!isModelInstalled(context)) return null
        offlineTts?.let { return it }
        val dir = getModelDir(context)
        val ruleFsts = listOf("phone.fst", "date.fst", "number.fst", "new_heteronym.fst")
            .map { File(dir, it) }
            .filter { it.exists() }
            .joinToString(",") { it.absolutePath }
        val ruleFar = File(dir, "rule.far").takeIf { it.exists() }?.absolutePath.orEmpty()

        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = File(dir, "model.onnx").absolutePath,
                    lexicon = File(dir, "lexicon.txt").absolutePath,
                    tokens = File(dir, "tokens.txt").absolutePath
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu"
            ),
            ruleFsts = ruleFsts,
            ruleFars = ruleFar
        )
        val created = OfflineTts(assetManager = null, config = config)
        offlineTts = created
        return created
    }
}
