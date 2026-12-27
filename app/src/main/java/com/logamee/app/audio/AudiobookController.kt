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

data class SystemEngineOption(
    val packageName: String,
    val label: String
)

data class SystemVoiceOption(
    val name: String,
    val label: String,
    val isOffline: Boolean
)

data class AudiobookState(
    val isVisible: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val title: String = "",
    val sourceRoute: String? = null,
    val sourceUrl: String? = null,
    val paragraphs: List<String> = emptyList(),
    val segmentDomIndices: List<Int> = emptyList(),
    val currentIndex: Int = 0,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val autoScroll: Boolean = true,
    val preferLocalNeural: Boolean = true,
    val neuralSpeakerId: Int = 66,
    val voice: AudiobookVoice = AudiobookVoice.XIAOXIAO,
    val selectedSystemEngine: String? = null,
    val selectedSystemVoice: String? = null,
    val activeEngineLabel: String = AudiobookVoice.XIAOXIAO.shortLabel,
    val sleepTimerMinutes: Int? = null,
    val statusHint: String? = null
) {
    val currentText: String
        get() = paragraphs.getOrNull(currentIndex).orEmpty()

    val currentDomIndex: Int?
        get() = segmentDomIndices.getOrNull(currentIndex)

    val progressText: String
        get() = if (paragraphs.isEmpty()) "0/0" else "${currentIndex + 1}/${paragraphs.size}"
}

object AudiobookController {
    private const val PREFS_NAME = "logamee_tts_prefs"
    private const val KEY_SPEED = "tts_speed"
    private const val KEY_PITCH = "tts_pitch"
    private const val KEY_ENGINE = "tts_engine"
    private const val KEY_VOICE = "tts_voice"
    private const val KEY_AUTO_SCROLL = "tts_auto_scroll"
    private const val KEY_PREFER_LOCAL_NEURAL = "tts_prefer_local_neural"
    private const val KEY_NEURAL_SPEAKER_ID = "tts_neural_speaker_id"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudiobookState())
    val state: StateFlow<AudiobookState> = _state.asStateFlow()

    private var appContext: Context? = null
    private var prefsLoaded = false
    private var mediaPlayer: MediaPlayer? = null
    private var previewPlayer: MediaPlayer? = null
    private var previewJob: Job? = null
    private var systemTts: TextToSpeech? = null
    private var systemTtsReady = false
    private var currentTtsEnginePkg: String? = null
    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var sleepJob: Job? = null
    private var edgeFallbackActive = false
    private val prefetchedFiles = ConcurrentHashMap<String, File>()

    fun ensurePrefsLoaded(context: Context) {
        appContext = context.applicationContext
        if (prefsLoaded) return
        prefsLoaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedSpeed = prefs.getFloat(KEY_SPEED, 1.0f).coerceIn(0.8f, 2.0f)
        val savedPitch = prefs.getFloat(KEY_PITCH, 1.0f).coerceIn(0.75f, 1.25f)
        val savedEngine = prefs.getString(KEY_ENGINE, null)
        val savedVoice = prefs.getString(KEY_VOICE, null)
        val savedAutoScroll = prefs.getBoolean(KEY_AUTO_SCROLL, true)
        val savedPreferLocalNeural = prefs.getBoolean(KEY_PREFER_LOCAL_NEURAL, true)
        val savedNeuralSpeakerId = prefs.getInt(KEY_NEURAL_SPEAKER_ID, 66)
        _state.update {
            it.copy(
                speed = savedSpeed,
                pitch = savedPitch,
                autoScroll = savedAutoScroll,
                preferLocalNeural = savedPreferLocalNeural,
                neuralSpeakerId = savedNeuralSpeakerId,
                selectedSystemEngine = savedEngine,
                selectedSystemVoice = savedVoice
            )
        }
    }

    private fun savePrefs() {
        val ctx = appContext ?: return
        val cur = _state.value
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_SPEED, cur.speed)
            .putFloat(KEY_PITCH, cur.pitch)
            .putBoolean(KEY_AUTO_SCROLL, cur.autoScroll)
            .putBoolean(KEY_PREFER_LOCAL_NEURAL, cur.preferLocalNeural)
            .putInt(KEY_NEURAL_SPEAKER_ID, cur.neuralSpeakerId)
            .putString(KEY_ENGINE, cur.selectedSystemEngine)
            .putString(KEY_VOICE, cur.selectedSystemVoice)
            .apply()
    }

    fun start(
        context: Context,
        title: String,
        rawParagraphs: List<String>,
        sourceRoute: String? = null,
        sourceUrl: String? = null
    ) {
        ensurePrefsLoaded(context)
        edgeFallbackActive = false
        val paired = splitIntoSpeakableSegmentsWithIndex(rawParagraphs)
        val segments = paired.map { it.first }
        val domIndices = paired.map { it.second }
        if (segments.isEmpty()) {
            _state.update {
                it.copy(
                    isVisible = true,
                    isPlaying = false,
                    isBuffering = false,
                    title = title,
                    sourceRoute = sourceRoute,
                    sourceUrl = sourceUrl,
                    paragraphs = emptyList(),
                    segmentDomIndices = emptyList(),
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
                sourceRoute = sourceRoute,
                sourceUrl = sourceUrl,
                paragraphs = segments,
                segmentDomIndices = domIndices,
                currentIndex = 0,
                statusHint = null
            )
        }
        speakCurrent()
    }

    fun seekTo(index: Int, context: Context? = null) {
        if (context != null) ensurePrefsLoaded(context)
        val cur = _state.value
        if (cur.paragraphs.isEmpty()) return
        val clamped = index.coerceIn(0, cur.paragraphs.lastIndex)
        stopPlaybackOnly()
        _state.update {
            it.copy(
                currentIndex = clamped,
                isPlaying = true,
                isBuffering = true,
                statusHint = null
            )
        }
        speakCurrent()
    }

    fun setAutoScroll(enabled: Boolean) {
        _state.update { it.copy(autoScroll = enabled) }
        savePrefs()
    }

    fun togglePlayPause(context: Context? = null) {
        if (context != null) ensurePrefsLoaded(context)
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
        if (context != null) ensurePrefsLoaded(context)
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
        if (context != null) ensurePrefsLoaded(context)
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
        savePrefs()
        if (wasPlaying) {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = true, isBuffering = true) }
            speakCurrent()
        }
    }

    fun setPitch(pitch: Float) {
        if (_state.value.pitch == pitch) return
        val wasPlaying = _state.value.isPlaying
        _state.update { it.copy(pitch = pitch) }
        savePrefs()
        if (wasPlaying) {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = true, isBuffering = true) }
            speakCurrent()
        }
    }

    fun setSystemEngine(context: Context, enginePkg: String?) {
        ensurePrefsLoaded(context)
        val wasPlaying = _state.value.isPlaying
        stopPlaybackOnly()
        shutdownSystemTts()
        _state.update {
            it.copy(
                selectedSystemEngine = enginePkg,
                selectedSystemVoice = null
            )
        }
        savePrefs()
        if (wasPlaying) {
            _state.update { it.copy(isPlaying = true, isBuffering = true) }
            speakCurrent()
        }
    }

    fun setSystemVoice(context: Context, voiceName: String?) {
        ensurePrefsLoaded(context)
        val wasPlaying = _state.value.isPlaying
        _state.update { it.copy(selectedSystemVoice = voiceName) }
        savePrefs()
        if (wasPlaying) {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = true, isBuffering = true) }
            speakCurrent()
        }
    }

    fun setPreferLocalNeural(context: Context, enabled: Boolean) {
        ensurePrefsLoaded(context)
        if (_state.value.preferLocalNeural == enabled) return
        val wasPlaying = _state.value.isPlaying
        clearAudioCache()
        _state.update {
            it.copy(
                preferLocalNeural = enabled,
                activeEngineLabel = if (enabled && SherpaTtsEngine.isModelInstalled(context)) {
                    "本地神经语音"
                } else {
                    "系统离线语音"
                }
            )
        }
        savePrefs()
        if (wasPlaying) {
            stopPlaybackOnly()
            _state.update { it.copy(isPlaying = true, isBuffering = true) }
            speakCurrent()
        }
    }

    fun setNeuralSpeakerId(context: Context, speakerId: Int) {
        ensurePrefsLoaded(context)
        if (_state.value.neuralSpeakerId == speakerId) return
        val wasPlaying = _state.value.isPlaying
        clearAudioCache()
        _state.update { it.copy(neuralSpeakerId = speakerId) }
        savePrefs()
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

    fun loadSystemTtsCatalog(
        context: Context,
        onLoaded: (List<SystemEngineOption>, List<SystemVoiceOption>) -> Unit
    ) {
        ensurePrefsLoaded(context)
        ensureSystemTts(context) { tts ->
            if (tts == null) {
                onLoaded(emptyList(), emptyList())
                return@ensureSystemTts
            }
            val engines = runCatching {
                tts.engines.map { eng ->
                    SystemEngineOption(
                        packageName = eng.name,
                        label = eng.label.ifBlank { eng.name }
                    )
                }
            }.getOrDefault(emptyList())

            val zhVoices = runCatching {
                tts.voices
                    ?.filter { v ->
                        v.locale?.language.equals("zh", ignoreCase = true)
                    }
                    ?.sortedWith(compareBy<android.speech.tts.Voice> { it.isNetworkConnectionRequired }.thenBy { it.name })
                    ?.mapIndexed { idx, v ->
                        val offlineTag = if (v.isNetworkConnectionRequired) "在线" else "离线"
                        val shortCode = v.name.substringAfterLast("-").take(14)
                        SystemVoiceOption(
                            name = v.name,
                            label = "中文音色 ${idx + 1}（$shortCode · $offlineTag）",
                            isOffline = !v.isNetworkConnectionRequired
                        )
                    }
                    .orEmpty()
            }.getOrDefault(emptyList())

            onLoaded(engines, zhVoices)
        }
    }

    fun previewCurrentTts(context: Context) {
        ensurePrefsLoaded(context)
        val cur = _state.value
        val sampleText = "你好，欢迎使用逻辑帧离线神经听书。保持专注，持续精进。"
        if (cur.preferLocalNeural && SherpaTtsEngine.isModelInstalled(context)) {
            previewJob?.cancel()
            releasePreviewPlayer()
            previewJob = scope.launch {
                val wavResult = runCatching {
                    SherpaTtsEngine.synthesizeToWav(
                        context = context.applicationContext,
                        text = sampleText,
                        speakerId = cur.neuralSpeakerId,
                        speed = cur.speed
                    )
                }
                wavResult.onSuccess { file ->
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
                                releasePreviewPlayer()
                                runCatching { file.delete() }
                            }
                            setOnErrorListener { _, _, _ ->
                                releasePreviewPlayer()
                                runCatching { file.delete() }
                                true
                            }
                            prepare()
                            start()
                        }
                        previewPlayer = mp
                    } catch (_: Throwable) {
                        releasePreviewPlayer()
                        previewWithSystemTts(context, sampleText)
                    }
                }.onFailure {
                    previewWithSystemTts(context, sampleText)
                }
            }
            return
        }
        previewWithSystemTts(context, sampleText)
    }

    private fun previewWithSystemTts(context: Context, text: String) {
        ensureSystemTts(context) { tts ->
            if (tts == null) return@ensureSystemTts
            applySystemTtsVoiceAndParams(tts)
            tts.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                Bundle(),
                "preview_${System.currentTimeMillis()}"
            )
        }
    }

    private fun releasePreviewPlayer() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
    }

    fun openSystemTtsSettings(context: Context) {
        runCatching {
            val intent = android.content.Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun shutdownSystemTts() {
        runCatching {
            systemTts?.stop()
            systemTts?.shutdown()
        }
        systemTts = null
        systemTtsReady = false
        currentTtsEnginePkg = null
    }

    private fun ensureSystemTts(context: Context, onReady: (TextToSpeech?) -> Unit) {
        val desiredEngine = _state.value.selectedSystemEngine
        val existing = systemTts
        if (existing != null && systemTtsReady && currentTtsEnginePkg == desiredEngine) {
            onReady(existing)
            return
        }
        shutdownSystemTts()
        currentTtsEnginePkg = desiredEngine
        val listener = TextToSpeech.OnInitListener { status ->
            scope.launch {
                if (status == TextToSpeech.SUCCESS) {
                    systemTtsReady = true
                    systemTts?.language = Locale.CHINA
                    onReady(systemTts)
                } else {
                    systemTtsReady = false
                    onReady(null)
                }
            }
        }
        systemTts = if (!desiredEngine.isNullOrBlank()) {
            TextToSpeech(context.applicationContext, listener, desiredEngine)
        } else {
            TextToSpeech(context.applicationContext, listener)
        }
    }

    private fun applySystemTtsVoiceAndParams(tts: TextToSpeech) {
        val cur = _state.value
        tts.setSpeechRate(cur.speed.coerceIn(0.6f, 2.2f))
        tts.setPitch(cur.pitch.coerceIn(0.75f, 1.25f))
        val targetVoiceName = cur.selectedSystemVoice
        if (!targetVoiceName.isNullOrBlank()) {
            runCatching {
                val matched = tts.voices?.firstOrNull { it.name == targetVoiceName }
                if (matched != null) {
                    tts.voice = matched
                }
            }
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
            if (cur.preferLocalNeural && SherpaTtsEngine.isModelInstalled(ctx)) {
                val cacheKey = "sherpa_${cur.currentIndex}_${cur.neuralSpeakerId}_${cur.speed}"
                val cachedFile = prefetchedFiles[cacheKey]?.takeIf { it.exists() && it.length() > 128 }
                val wavResult = if (cachedFile != null) {
                    Result.success(cachedFile)
                } else {
                    runCatching {
                        SherpaTtsEngine.synthesizeToWav(ctx, text, cur.neuralSpeakerId, cur.speed)
                    }
                }

                if (!_state.value.isPlaying) return@launch

                wavResult.onSuccess { file ->
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            activeEngineLabel = "本地神经语音",
                            statusHint = null
                        )
                    }
                    playMp3File(file)
                    prefetchNextLocalNeural(ctx, cur.currentIndex + 1, cur.neuralSpeakerId, cur.speed)
                }.onFailure {
                    _state.update {
                        it.copy(
                            activeEngineLabel = "系统离线语音",
                            statusHint = null
                        )
                    }
                    speakWithSystemTts(ctx, text)
                }
                return@launch
            }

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
                    speakWithSystemTts(ctx, text)
                }
            } else {
                _state.update { it.copy(activeEngineLabel = "系统离线语音") }
                speakWithSystemTts(ctx, text)
            }
        }
    }

    private fun prefetchNextLocalNeural(context: Context, nextIndex: Int, speakerId: Int, speed: Float) {
        val nextText = _state.value.paragraphs.getOrNull(nextIndex) ?: return
        val cacheKey = "sherpa_${nextIndex}_${speakerId}_$speed"
        if (prefetchedFiles.containsKey(cacheKey)) return
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val file = SherpaTtsEngine.synthesizeToWav(context, nextText, speakerId, speed)
                prefetchedFiles[cacheKey] = file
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
                            speakWithSystemTts(ctx, _state.value.currentText)
                        }
                    }
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
        } catch (_: Throwable) {
            appContext?.let { speakWithSystemTts(it, _state.value.currentText) }
        }
    }

    private fun speakWithSystemTts(context: Context, text: String) {
        ensureSystemTts(context) { tts ->
            if (tts == null) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        statusHint = "系统 TTS 初始化失败，请在「我的 -> 听书语音设置」检查系统引擎"
                    )
                }
                return@ensureSystemTts
            }
            if (!_state.value.isPlaying) return@ensureSystemTts
            applySystemTtsVoiceAndParams(tts)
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
                                statusHint = "系统语音引擎不可用，请在「我的 -> 听书语音设置」切换引擎"
                            )
                        }
                    }
                }
            })
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "seg_${_state.value.currentIndex}")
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

    private fun splitIntoSpeakableSegmentsWithIndex(rawParagraphs: List<String>): List<Pair<String, Int>> {
        val result = mutableListOf<Pair<String, Int>>()
        val maxLen = 200
        for ((origIdx, p) in rawParagraphs.withIndex()) {
            val trimmed = p.trim()
            if (trimmed.length < 2) continue
            if (trimmed.length <= maxLen) {
                result.add(trimmed to origIdx)
                continue
            }
            val sentences = trimmed.split(Regex("(?<=[。！？；!?.])"))
            val chunk = StringBuilder()
            for (s in sentences) {
                val seg = s.trim()
                if (seg.isEmpty()) continue
                if (chunk.length + seg.length > maxLen && chunk.isNotEmpty()) {
                    result.add(chunk.toString().trim() to origIdx)
                    chunk.clear()
                }
                chunk.append(seg)
            }
            if (chunk.isNotEmpty()) {
                result.add(chunk.toString().trim() to origIdx)
            }
        }
        return result
    }
}
