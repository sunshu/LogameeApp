package com.logamee.app.audio

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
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
        NeuralSpeakerOption(0, "知性女声 (#0)"),
        NeuralSpeakerOption(21, "温柔女声 (#21)"),
        NeuralSpeakerOption(66, "沉稳男声 (#66)"),
        NeuralSpeakerOption(99, "阳光男声 (#99)"),
        NeuralSpeakerOption(120, "播音男声 (#120)"),
        NeuralSpeakerOption(150, "清新女声 (#150)")
    )

    private val lock = Any()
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

    fun getInstalledSizeLabel(context: Context): String {
        val dir = getModelDir(context)
        if (!dir.exists()) return "未下载"
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun deleteModel(context: Context) {
        synchronized(lock) {
            runCatching { offlineTts?.release() }
            offlineTts = null
        }
        runCatching { getModelDir(context).deleteRecursively() }
    }

    suspend fun downloadAndInstallModel(
        context: Context,
        onStatus: (String) -> Unit,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "tts_model_dl").apply { mkdirs() }
        val archiveFile = File(tempDir, "$MODEL_NAME.tar.bz2")
        archiveFile.delete()

        onStatus("正在下载离线神经语音包（$MODEL_SIZE_LABEL）…")
        onProgress(0f)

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
                body.byteStream().use { input ->
                    FileOutputStream(archiveFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            if (currentCoroutineContext()[Job]?.isActive == false) {
                                call.cancel()
                                archiveFile.delete()
                                throw CancellationException("已取消下载")
                            }
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.88f))
                        }
                        output.flush()
                    }
                }
            }

            onStatus("正在解压语音模型…")
            onProgress(0.90f)

            val targetParent = File(context.filesDir, "tts_models").apply { mkdirs() }
            val stagingDir = File(targetParent, "${MODEL_NAME}_staging").apply {
                deleteRecursively()
                mkdirs()
            }

            FileInputStream(archiveFile).use { fis ->
                BufferedInputStream(fis).use { bis ->
                    BZip2CompressorInputStream(bis).use { bzis ->
                        TarArchiveInputStream(bzis).use { tis ->
                            var entry = tis.nextEntry
                            while (entry != null) {
                                if (currentCoroutineContext()[Job]?.isActive == false) {
                                    stagingDir.deleteRecursively()
                                    throw CancellationException("已取消解压")
                                }
                                if (!entry.isDirectory) {
                                    val baseName = File(entry.name).name
                                    if (baseName.isNotBlank() && !baseName.startsWith(".")) {
                                        val outFile = File(stagingDir, baseName)
                                        FileOutputStream(outFile).use { fos ->
                                            tis.copyTo(fos)
                                        }
                                    }
                                }
                                entry = tis.nextEntry
                            }
                        }
                    }
                }
            }

            if (!File(stagingDir, "model.onnx").exists() || !File(stagingDir, "tokens.txt").exists()) {
                stagingDir.deleteRecursively()
                error("模型文件不完整，请重试")
            }

            synchronized(lock) {
                runCatching { offlineTts?.release() }
                offlineTts = null
            }

            val finalDir = getModelDir(context)
            finalDir.deleteRecursively()
            if (!stagingDir.renameTo(finalDir)) {
                stagingDir.copyRecursively(finalDir, overwrite = true)
                stagingDir.deleteRecursively()
            }

            archiveFile.delete()
            onProgress(1f)
            onStatus("离线神经语音包已就绪")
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
        val tts = getOrInitTts(context) ?: error("离线神经语音包未安装")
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

    private fun getOrInitTts(context: Context): OfflineTts? {
        if (!isModelInstalled(context)) return null
        offlineTts?.let { return it }
        synchronized(lock) {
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
}
