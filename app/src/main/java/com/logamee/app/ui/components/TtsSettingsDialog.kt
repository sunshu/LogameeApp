package com.logamee.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.logamee.app.audio.AudiobookController
import com.logamee.app.audio.SherpaTtsEngine
import com.logamee.app.audio.SystemVoiceOption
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

    var systemVoices by remember { mutableStateOf<List<SystemVoiceOption>>(emptyList()) }
    var modelInstalled by remember { mutableStateOf(SherpaTtsEngine.isModelInstalled(context)) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AudiobookController.ensurePrefsLoaded(context)
        AudiobookController.loadSystemTtsCatalog(context) { _, loadedVoices ->
            systemVoices = loadedVoices
        }
    }

    DisposableEffect(Unit) {
        onDispose { downloadJob?.cancel() }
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
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Minimalist Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "听书语音设置",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = {
                            downloadJob?.cancel()
                            onDismiss()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "关闭",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 1. Voice Engine & Speaker
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "音色来源",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (modelInstalled) {
                            Text(
                                text = "删除语音包",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        scope.launch {
                                            SherpaTtsEngine.deleteModel(context)
                                            modelInstalled = false
                                            statusText = null
                                            isError = false
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (!modelInstalled) {
                        Button(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = if (isDownloading) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            onClick = {
                                if (isDownloading) {
                                    downloadJob?.cancel()
                                    downloadJob = null
                                    isDownloading = false
                                    statusText = null
                                    return@Button
                                }
                                isDownloading = true
                                isError = false
                                downloadProgress = 0f
                                downloadJob = scope.launch {
                                    runCatching {
                                        SherpaTtsEngine.downloadAndInstallModel(
                                            context = context,
                                            onStatus = { s -> statusText = s },
                                            onProgress = { p -> downloadProgress = p }
                                        )
                                    }.onSuccess {
                                        isDownloading = false
                                        modelInstalled = true
                                        AudiobookController.setPreferLocalNeural(context, true)
                                        statusText = null
                                    }.onFailure { e ->
                                        isDownloading = false
                                        if (e !is CancellationException) {
                                            isError = true
                                            statusText = "下载失败：${e.message ?: "请检查网络"}"
                                        }
                                    }
                                }
                            }
                        ) {
                            if (!isDownloading) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = if (isDownloading) {
                                    "取消下载 (${(downloadProgress * 100f).roundToInt()}%)"
                                } else {
                                    "下载离线拟人语音包 (${SherpaTtsEngine.MODEL_SIZE_LABEL})"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (isDownloading) {
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                        if (!statusText.isNullOrBlank()) {
                            Text(
                                text = statusText!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TtsOptionChip(
                                text = "离线拟人语音",
                                selected = state.preferLocalNeural,
                                onClick = { AudiobookController.setPreferLocalNeural(context, true) }
                            )
                            TtsOptionChip(
                                text = "系统语音",
                                selected = !state.preferLocalNeural,
                                onClick = { AudiobookController.setPreferLocalNeural(context, false) }
                            )
                        }
                    }

                    // Speaker selection row
                    if (modelInstalled && state.preferLocalNeural) {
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
                                    onClick = { AudiobookController.setNeuralSpeakerId(context, spk.id) }
                                )
                            }
                        }
                    } else if (systemVoices.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TtsOptionChip(
                                text = "系统默认",
                                selected = state.selectedSystemVoice.isNullOrBlank(),
                                onClick = { AudiobookController.setSystemVoice(context, null) }
                            )
                            systemVoices.take(8).forEachIndexed { idx, v ->
                                TtsOptionChip(
                                    text = "音色 ${idx + 1}",
                                    selected = state.selectedSystemVoice == v.name,
                                    onClick = { AudiobookController.setSystemVoice(context, v.name) }
                                )
                            }
                        }
                    }
                }

                // 2. Speed
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "朗读语速",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // 3. Footer actions: Preview + System TTS link
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { AudiobookController.openSystemTtsSettings(context) }
                    ) {
                        Text(
                            text = "系统语音设置",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { AudiobookController.previewCurrentTts(context) }
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("试听")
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
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
