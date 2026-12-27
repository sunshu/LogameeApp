package com.logamee.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class AudiobookState(
    val isVisible: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val title: String = "",
    val paragraphs: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val speed: Float = 1.0f,
    val voice: AudiobookVoice = AudiobookVoice.XIAOXIAO,
    val activeEngineLabel: String = AudiobookVoice.XIAOXIAO.shortLabel,
    val sleepTimerMinutes: Int? = null,
    val statusHint: String? = null
) {
    val currentText: String
        get() = paragraphs.getOrNull(currentIndex).orEmpty()

    val progressText: String
        get() = if (paragraphs.isEmpty()) "0/0" else "${currentIndex + 1}/${paragraphs.size}"
}

object AudiobookController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudiobookState())
    val state: StateFlow<AudiobookState> = _state.asStateFlow()

    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var systemTts: TextToSpeech? = null
    private var systemTtsReady = false
    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var sleepJob: Job? = null
    private var edgeFallbackActive = false
    private val prefetchedFiles = ConcurrentHashMap<String, File>()

    fun start(context: Context, title: String, rawParagraphs: List<String>) {
        appContext = context.applicationContext
        edgeFallbackActive = false
        val segments = splitIntoSpeakableSegments(rawParagraphs)
        if (segments.isEmpty()) {
            _state.update {
                it.copy(
                    isVisible = true,
                    isPlaying = false,
                    isBuffering = false,
                    title = title,
                    paragraphs = emptyList(),
                    currentIndex = 0,
                    statusHint = "当前页面未检测到可朗读正文"
                )
            }
            return
        }

        stopPlaybackOnly()
        clearAudioCache()
        _state.update {
            it.copy(
                isVisible = true,
                isPlaying = true,
                isBuffering = true,
                title = title,
                paragraphs = segments,
                currentIndex = 0,
                statusHint = null
            )
        }
        speakCurrent()
    }

    fun togglePlayPause(context: Context? = null) {
        if (context != null) appContext = context.applicationContext
        val cur = _state.value
        if (cur.paragraphs.isEmpty()) return

        if (cur.isPlaying) {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            appContext?.let {
                AudiobookForegroundService.updateNotification(
                    it,
                    cur.title,
                    "已暂停 · ${cur.progressText}",
                    false
                )
            }
        } else {
            _state.update { it.copy(isPlaying = true, isBuffering = true, statusHint = null) }
            speakCurrent()
        }
    }

    fun next(context: Context? = null) {
        if (context != null) appContext = context.applicationContext
        val cur = _state.value
        if (cur.paragraphs.isEmpty()) return
        val nextIdx = (cur.currentIndex + 1).coerceAtMost(cur.paragraphs.lastIndex)
        if (nextIdx == cur.currentIndex && cur.isPlaying) return
        stopPlaybackOnly()
        _state.update {
            it.copy(currentIndex = nextIdx, isPlaying = true, isBuffering = true, statusHint = null)
        }
        speakCurrent()
    }

    fun previous(context: Context? = null) {
        if (context != null) appContext = context.applicationContext
        val cur = _state.value
        if (cur.paragraphs.isEmpty()) return
        val prevIdx = (cur.currentIndex - 1).coerceAtLeast(0)
        stopPlaybackOnly()
        _state.update {
            it.copy(currentIndex = prevIdx, isPlaying = true, isBuffering = true, statusHint = null)
        }
        speakCurrent()
    }

    fun setSpeed(speed: Float) {
        if (_state.value.speed == speed) return
        val wasPlaying = _state.value.isPlaying
        clearAudioCache()
        _state.update { it.copy(speed = speed) }
        if (wasPlaying) {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = true, isBuffering = true) }
            speakCurrent()
        }
    }

    fun setVoice(voice: AudiobookVoice) {
        val wasPlaying = _state.value.isPlaying
        edgeFallbackActive = false
        clearAudioCache()
        _state.update { it.copy(voice = voice, activeEngineLabel = voice.shortLabel, statusHint = null) }
        if (wasPlaying) {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = true, isBuffering = true) }
            speakCurrent()
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        sleepJob = null
        _state.update { it.copy(sleepTimerMinutes = minutes) }
        if (minutes != null && minutes > 0) {
            sleepJob = scope.launch {
                delay(minutes * 60_000L)
                if (_state.value.isPlaying) {
                    togglePlayPause()
                }
                _state.update { it.copy(sleepTimerMinutes = null, statusHint = "定时关闭已触发") }
            }
        }
    }

    fun stopAndClose() {
        sleepJob?.cancel()
        sleepJob = null
        edgeFallbackActive = false
        stopPlaybackOnly()
        clearAudioCache()
        appContext?.let { AudiobookForegroundService.stop(it) }
        _state.update {
            it.copy(
                isVisible = false,
                isPlaying = false,
                isBuffering = false,
                paragraphs = emptyList(),
                currentIndex = 0,
                sleepTimerMinutes = null,
                statusHint = null
            )
        }
    }

    private fun speakCurrent() {
        val ctx = appContext ?: return
        val cur = _state.value
        val text = cur.currentText
        if (text.isBlank()) {
            advanceOrFinish()
            return
        }

        AudiobookForegroundService.updateNotification(
            ctx,
            cur.title.ifBlank { "逻辑帧听书" },
            "${cur.progressText} · ${text.take(28)}",
            true
        )

        playJob?.cancel()
        playJob = scope.launch {
            val edgeVoice = cur.voice.edgeVoiceName
            if (cur.voice.isNeural && edgeVoice != null && !edgeFallbackActive) {
                val cacheKey = "${cur.currentIndex}_${edgeVoice}_${cur.speed}"
                val cachedFile = prefetchedFiles[cacheKey]?.takeIf { it.exists() && it.length() > 128 }
                val mp3Result = if (cachedFile != null) {
                    Result.success(cachedFile)
                } else {
                    runCatching {
                        EdgeTtsSynthesizer.synthesizeToMp3(ctx, text, edgeVoice, cur.speed)
                    }
                }

                if (!_state.value.isPlaying) return@launch

                mp3Result.onSuccess { file ->
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            activeEngineLabel = cur.voice.shortLabel,
                            statusHint = null
                        )
                    }
                    playMp3File(file)
                    prefetchNext(ctx, cur.currentIndex + 1, edgeVoice, cur.speed)
                }.onFailure {
                    edgeFallbackActive = true
                    _state.update {
                        it.copy(
                            activeEngineLabel = "系统离线语音",
                            statusHint = null
                        )
                    }
                    speakWithSystemTts(ctx, text, cur.speed)
                }
            } else {
                _state.update { it.copy(activeEngineLabel = "系统离线语音") }
                speakWithSystemTts(ctx, text, cur.speed)
            }
        }
    }

    private fun prefetchNext(context: Context, nextIndex: Int, edgeVoice: String, speed: Float) {
        val nextText = _state.value.paragraphs.getOrNull(nextIndex) ?: return
        val cacheKey = "${nextIndex}_${edgeVoice}_$speed"
        if (prefetchedFiles.containsKey(cacheKey)) return
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val file = EdgeTtsSynthesizer.synthesizeToMp3(context, nextText, edgeVoice, speed)
                prefetchedFiles[cacheKey] = file
            }
        }
    }

    private fun playMp3File(file: File) {
        releaseMediaPlayer()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    scope.launch {
                        if (_state.value.isPlaying) {
                            advanceOrFinish()
                        }
                    }
                }
                setOnErrorListener { _, _, _ ->
                    scope.launch {
                        val ctx = appContext
                        if (ctx != null && _state.value.isPlaying) {
                            speakWithSystemTts(ctx, _state.value.currentText, _state.value.speed)
                        }
                    }
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
        } catch (_: Throwable) {
            appContext?.let { speakWithSystemTts(it, _state.value.currentText, _state.value.speed) }
        }
    }

    private fun speakWithSystemTts(context: Context, text: String, speed: Float) {
        val speakNow: (TextToSpeech) -> Unit = { tts ->
            tts.setSpeechRate(speed.coerceIn(0.6f, 2.2f))
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    scope.launch { _state.update { it.copy(isBuffering = false) } }
                }

                override fun onDone(utteranceId: String?) {
                    scope.launch {
                        if (_state.value.isPlaying) {
                            advanceOrFinish()
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    scope.launch {
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                statusHint = "系统语音引擎不可用，请在系统设置中启用文字转语音"
                            )
                        }
                    }
                }
            })
            val params = Bundle()
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "seg_${_state.value.currentIndex}")
        }

        val existing = systemTts
        if (existing != null && systemTtsReady) {
            speakNow(existing)
            return
        }

        systemTts = TextToSpeech(context.applicationContext) { status ->
            scope.launch {
                if (status == TextToSpeech.SUCCESS) {
                    systemTtsReady = true
                    systemTts?.language = Locale.CHINA
                    if (_state.value.isPlaying) {
                        systemTts?.let(speakNow)
                    }
                } else {
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            statusHint = "系统 TTS 初始化失败，请检查手机语音引擎设置"
                        )
                    }
                }
            }
        }
    }

    private fun advanceOrFinish() {
        val cur = _state.value
        if (cur.currentIndex + 1 < cur.paragraphs.size) {
            _state.update { it.copy(currentIndex = cur.currentIndex + 1, isBuffering = true) }
            speakCurrent()
        } else {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = false, isBuffering = false, statusHint = "本节已朗读完毕") }
            appContext?.let {
                AudiobookForegroundService.updateNotification(it, cur.title, "本节已朗读完毕", false)
            }
        }
    }

    private fun stopPlaybackOnly() {
        playJob?.cancel()
        playJob = null
        prefetchJob?.cancel()
        prefetchJob = null
        releaseMediaPlayer()
        runCatching { systemTts?.stop() }
    }

    private fun releaseMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun clearAudioCache() {
        prefetchedFiles.values.forEach { runCatching { it.delete() } }
        prefetchedFiles.clear()
        appContext?.let { ctx ->
            File(ctx.cacheDir, "tts_audio").listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    fun extractParagraphsFromMarkdown(markdown: String, skipCodeBlocks: Boolean = true): List<String> {
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val paragraphs = mutableListOf<String>()
        val buffer = StringBuilder()
        var inCode = false

        fun flush() {
            val cleaned = cleanMarkdownInline(buffer.toString())
            if (cleaned.length >= 2) {
                paragraphs.add(cleaned)
            }
            buffer.clear()
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                flush()
                inCode = !inCode
                if (inCode && skipCodeBlocks) {
                    paragraphs.add("此处为代码示例。")
                }
                continue
            }
            if (inCode) continue
            if (trimmed.isEmpty() || trimmed.startsWith("![") || trimmed.startsWith("|")) {
                flush()
                continue
            }
            if (Regex("^[-*_]{3,}$").matches(trimmed)) {
                flush()
                continue
            }
            if (trimmed.startsWith("#")) {
                flush()
                val heading = cleanMarkdownInline(trimmed.replace(Regex("^#+\\s*"), ""))
                if (heading.isNotBlank()) paragraphs.add(heading)
                continue
            }
            if (buffer.isNotEmpty()) buffer.append(" ")
            buffer.append(trimmed.removePrefix(">").trim().replace(Regex("^[-*+]\\s+"), ""))
        }
        flush()
        return paragraphs
    }

    private fun cleanMarkdownInline(text: String): String =
        text.replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")
            .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
            .replace(Regex("https?://\\S+"), "")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun splitIntoSpeakableSegments(rawParagraphs: List<String>): List<String> {
        val result = mutableListOf<String>()
        val maxLen = 200
        for (p in rawParagraphs) {
            val trimmed = p.trim()
            if (trimmed.length < 2) continue
            if (trimmed.length <= maxLen) {
                result.add(trimmed)
                continue
            }
            val sentences = trimmed.split(Regex("(?<=[。！？；!?.])"))
            val chunk = StringBuilder()
            for (s in sentences) {
                val seg = s.trim()
                if (seg.isEmpty()) continue
                if (chunk.length + seg.length > maxLen && chunk.isNotEmpty()) {
                    result.add(chunk.toString().trim())
                    chunk.clear()
                }
                chunk.append(seg)
            }
            if (chunk.isNotEmpty()) {
                result.add(chunk.toString().trim())
            }
        }
        return result
    }
}
