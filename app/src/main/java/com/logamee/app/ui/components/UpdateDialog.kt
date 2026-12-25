package com.logamee.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.logamee.app.BuildConfig
import com.logamee.app.data.update.AppUpdateInfo
import com.logamee.app.data.update.AppUpdateManager
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun UpdateDialog(
    updateInfo: AppUpdateInfo,
    onDismiss: () -> Unit,
    onIgnoreVersion: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        shape = RoundedCornerShape(18.dp),
        title = {
            Column {
                Text(
                    text = "发现新版本 ${updateInfo.tagName}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "当前 v${BuildConfig.VERSION_NAME} → 最新 ${updateInfo.tagName}" +
                        (updateInfo.formattedSize.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = updateInfo.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (isDownloading) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "正在下载安装包…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(progress * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        dismissButton = {
            Row {
                if (onIgnoreVersion != null) {
                    TextButton(
                        onClick = onIgnoreVersion,
                        enabled = !isDownloading
                    ) {
                        Text("忽略此版本")
                    }
                } else {
                    TextButton(
                        onClick = { AppUpdateManager.openInBrowser(context, updateInfo.releasePageUrl) },
                        enabled = !isDownloading
                    ) {
                        Text("浏览器下载")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !isDownloading
                ) {
                    Text("稍后再说")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isDownloading,
                shape = RoundedCornerShape(10.dp),
                onClick = {
                    val existing = downloadedApk
                    if (existing != null && existing.exists()) {
                        val launched = AppUpdateManager.installApk(context, existing)
                        if (!launched) {
                            isError = false
                            statusMessage = "请允许「逻辑帧」安装未知应用后，返回再次点击「立即安装」"
                        }
                        return@Button
                    }

                    if (updateInfo.apkDownloadUrl.isNullOrBlank()) {
                        AppUpdateManager.openInBrowser(context, updateInfo.releasePageUrl)
                        return@Button
                    }

                    isDownloading = true
                    isError = false
                    statusMessage = null
                    progress = 0f
                    scope.launch {
                        runCatching {
                            AppUpdateManager.downloadApk(context, updateInfo) { p ->
                                progress = p
                            }
                        }.onSuccess { file ->
                            isDownloading = false
                            downloadedApk = file
                            val launched = AppUpdateManager.installApk(context, file)
                            if (!launched) {
                                isError = false
                                statusMessage = "下载完成！请开启安装权限后返回点击「立即安装」"
                            } else {
                                statusMessage = "安装包已就绪"
                            }
                        }.onFailure { e ->
                            isDownloading = false
                            isError = true
                            statusMessage = "下载失败：${e.message ?: "请尝试点击「浏览器下载」"}"
                        }
                    }
                }
            ) {
                Text(
                    when {
                        isDownloading -> "下载中…"
                        downloadedApk != null -> "立即安装"
                        else -> "立即更新"
                    }
                )
            }
        }
    )
}
