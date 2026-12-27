package com.logamee.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.logamee.app.audio.AudiobookController
import com.logamee.app.audio.SherpaTtsEngine
import com.logamee.app.audio.SystemEngineOption
import com.logamee.app.audio.SystemVoiceOption
import com.logamee.app.ui.theme.LogicBlue
import com.logamee.app.ui.theme.LogicBlueDeep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun TtsSettingsDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by AudiobookController.state.collectAsState()

    var engines by remember { mutableStateOf<List<SystemEngineOption>>(emptyList()) }
    var voices by remember { mutableStateOf<List<SystemVoiceOption>>(emptyList()) }
    var isLoadingCatalog by remember { mutableStateOf(true) }

    var modelInstalled by remember { mutableStateOf(SherpaTtsEngine.isModelInstalled(context)) }
    var modelSizeLabel by remember { mutableStateOf(SherpaTtsEngine.getInstalledSizeLabel(context)) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var isDownloadingModel by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatus by remember { mutableStateOf<String?>(null) }
    var downloadError by remember { mutableStateOf(false) }

    LaunchedEffect(state.selectedSystemEngine) {
        AudiobookController.ensurePrefsLoaded(context)
        isLoadingCatalog = true
        AudiobookController.loadSystemTtsCatalog(context) { loadedEngines, loadedVoices ->
            engines = loadedEngines
            voices = loadedVoices
            isLoadingCatalog = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            downloadJob?.cancel()
        }
    }

    Dialog(
        onDismissRequest = {
            downloadJob?.cancel()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(LogicBlue, LogicBlueDeep)))
                        .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "听书语音设置 (TTS)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "本地离线神经语音包 + 系统 TTS 双引擎",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                        IconButton(onClick = {
                            downloadJob?.cancel()
                            onDismiss()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "关闭",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Section 1: On-device Offline Neural TTS Model (Sherpa-ONNX)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "离线拟人神经语音包（推荐）",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Sherpa-ONNX 中文多说话人模型 · 断网免费使用",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = if (modelInstalled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (modelInstalled) "已安装 · $modelSizeLabel" else SherpaTtsEngine.MODEL_SIZE_LABEL,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (modelInstalled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (isDownloadingModel) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = downloadStatus ?: "正在下载…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(downloadProgress * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { downloadProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            } else if (!downloadStatus.isNullOrBlank()) {
                                Text(
                                    text = downloadStatus!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (downloadError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }

                            if (!modelInstalled) {
                                Button(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = if (isDownloadingModel) {
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    } else {
                                        ButtonDefaults.buttonColors()
                                    },
                                    onClick = {
                                        if (isDownloadingModel) {
                                            downloadJob?.cancel()
                                            downloadJob = null
                                            isDownloadingModel = false
                                            downloadError = false
                                            downloadStatus = "已取消下载"
                                            return@Button
                                        }
                                        isDownloadingModel = true
                                        downloadError = false
                                        downloadProgress = 0f
                                        downloadJob = scope.launch {
                                            runCatching {
                                                SherpaTtsEngine.downloadAndInstallModel(
                                                    context = context,
                                                    onStatus = { s -> downloadStatus = s },
                                                    onProgress = { p -> downloadProgress = p }
                                                )
                                            }.onSuccess {
                                                isDownloadingModel = false
                                                modelInstalled = true
                                                modelSizeLabel = SherpaTtsEngine.getInstalledSizeLabel(context)
                                                AudiobookController.setPreferLocalNeural(context, true)
                                                downloadStatus = "安装成功！已自动启用本地离线神经语音"
                                            }.onFailure { e ->
                                                isDownloadingModel = false
                                                if (e !is CancellationException) {
                                                    downloadError = true
                                                    downloadStatus = "下载失败：${e.message ?: "请检查网络后重试"}"
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    if (!isDownloadingModel) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (isDownloadingModel) "取消下载" else "应用内下载离线语音包 (${SherpaTtsEngine.MODEL_SIZE_LABEL})")
                                }
                            } else {
                                // Toggle neural vs system + neural speaker chips + delete
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TtsOptionChip(
                                        text = "使用离线神经语音",
                                        selected = state.preferLocalNeural,
                                        onClick = { AudiobookController.setPreferLocalNeural(context, true) }
                                    )
                                    TtsOptionChip(
                                        text = "仅用系统 TTS",
                                        selected = !state.preferLocalNeural,
                                        onClick = { AudiobookController.setPreferLocalNeural(context, false) }
                                    )
                                }

                                if (state.preferLocalNeural) {
                                    Text(
                                        text = "选择本地神经主播（男声 / 女声）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SherpaTtsEngine.SPEAKERS.forEach { spk ->
                                            TtsOptionChip(
                                                text = spk.label,
                                                selected = state.neuralSpeakerId == spk.id,
                                                onClick = {
                                                    AudiobookController.setNeuralSpeakerId(context, spk.id)
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            SherpaTtsEngine.deleteModel(context)
                                            modelInstalled = false
                                            modelSizeLabel = "未下载"
                                            downloadStatus = "已删除本地语音包"
                                            downloadError = false
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("删除语音包", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    // Speed
                    Column {
                        Text(
                            text = "默认朗读语速",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                TtsOptionChip(
                                    text = "${spd}x",
                                    selected = state.speed == spd,
                                    onClick = { AudiobookController.setSpeed(spd) }
                                )
                            }
                        }
                    }

                    // System TTS fallback settings
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    if (isLoadingCatalog) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    } else if (engines.isNotEmpty()) {
                        Column {
                            Text(
                                text = "兜底系统语音引擎",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TtsOptionChip(
                                    text = "跟随系统默认",
                                    selected = state.selectedSystemEngine.isNullOrBlank(),
                                    onClick = { AudiobookController.setSystemEngine(context, null) }
                                )
                                engines.forEach { eng ->
                                    TtsOptionChip(
                                        text = eng.label,
                                        selected = state.selectedSystemEngine == eng.packageName,
                                        onClick = { AudiobookController.setSystemEngine(context, eng.packageName) }
                                    )
                                }
                            }
                        }

                        if (voices.isNotEmpty()) {
                            Column {
                                Text(
                                    text = "系统中文音色 (${voices.size})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TtsOptionChip(
                                        text = "默认音色",
                                        selected = state.selectedSystemVoice.isNullOrBlank(),
                                        onClick = { AudiobookController.setSystemVoice(context, null) }
                                    )
                                    voices.take(10).forEach { v ->
                                        TtsOptionChip(
                                            text = v.label,
                                            selected = state.selectedSystemVoice == v.name,
                                            onClick = { AudiobookController.setSystemVoice(context, v.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Actions
                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { AudiobookController.previewCurrentTts(context) }
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("试听当前语音")
                    }

                    OutlinedButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        onClick = { AudiobookController.openSystemTtsSettings(context) }
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("打开手机系统 TTS 设置")
                    }
                }
            }
        }
    }
}

@Composable
private fun TtsOptionChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(10.dp),
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}
