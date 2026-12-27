package com.logamee.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.logamee.app.BuildConfig
import com.logamee.app.data.update.AppFlavor
import com.logamee.app.data.update.AppUpdateInfo
import com.logamee.app.data.update.AppUpdateManager
import com.logamee.app.ui.theme.LogicBlue
import com.logamee.app.ui.theme.LogicBlueDeep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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

    var selectedFlavor by remember { mutableStateOf(updateInfo.flavor) }
    var cachedInfoByFlavor by remember {
        mutableStateOf(mapOf(updateInfo.flavor to updateInfo))
    }
    var isFetchingFlavor by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }

    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var preferMirror by remember { mutableStateOf(true) }
    var activeChannel by remember { mutableStateOf("") }

    val activeInfo = cachedInfoByFlavor[selectedFlavor]

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        isDownloading = false
        progress = 0f
    }

    LaunchedEffect(selectedFlavor) {
        if (cachedInfoByFlavor[selectedFlavor] == null) {
            isFetchingFlavor = true
            fetchError = null
            runCatching { AppUpdateManager.checkLatestRelease(selectedFlavor) }
                .onSuccess { info ->
                    cachedInfoByFlavor = cachedInfoByFlavor + (selectedFlavor to info)
                    isFetchingFlavor = false
                }
                .onFailure { e ->
                    fetchError = e.message ?: "拉取版本信息失败"
                    isFetchingFlavor = false
                }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            downloadJob?.cancel()
        }
    }

    Dialog(
        onDismissRequest = {
            cancelDownload()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Branded Royal Blue Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(LogicBlue, LogicBlueDeep)))
                        .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val headerTitle = when {
                                isFetchingFlavor -> "正在查询 ${selectedFlavor.label}…"
                                activeInfo == null -> "版本更新"
                                selectedFlavor == AppFlavor.NATIVE && !activeInfo.hasUpdate -> "当前已是最新版本"
                                selectedFlavor != AppFlavor.NATIVE && !activeInfo.isPublishedRelease -> "${selectedFlavor.label}（CI 构建）"
                                selectedFlavor != AppFlavor.NATIVE -> "切换至 ${selectedFlavor.label}"
                                else -> "发现新版本"
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (activeInfo != null) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        color = Color.White.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = activeInfo.tagName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            val subText = if (selectedFlavor == AppFlavor.NATIVE && activeInfo != null) {
                                "当前 v${BuildConfig.VERSION_NAME} → ${activeInfo.tagName}" +
                                    (activeInfo.formattedSize.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                            } else {
                                selectedFlavor.subtitle
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                cancelDownload()
                                onDismiss()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "关闭",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Body & Actions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    // Implementation Flavor Switcher
                    Text(
                        text = "选择客户端实现",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppFlavor.entries.forEach { flavor ->
                                val selected = flavor == selectedFlavor
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    shape = RoundedCornerShape(9.dp),
                                    shadowElevation = if (selected) 1.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable(enabled = !isDownloading) {
                                            if (selectedFlavor != flavor) {
                                                cancelDownload()
                                                downloadedApk = null
                                                statusMessage = null
                                                isError = false
                                                fetchError = null
                                                selectedFlavor = flavor
                                            }
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = flavor.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "版本说明",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp, max = 150.dp)
                    ) {
                        when {
                            isFetchingFlavor -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                            fetchError != null -> {
                                Text(
                                    text = "查询失败：$fetchError",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            activeInfo != null -> {
                                Column(
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = activeInfo.releaseNotes,
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (isDownloading) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (activeChannel.isNotBlank()) "正在下载（$activeChannel）…" else "正在下载安装包…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${(progress * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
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

                    Spacer(Modifier.height(12.dp))

                    val canDirectDownload = activeInfo != null && !activeInfo.apkDownloadUrl.isNullOrBlank()
                    val isNativeUpToDate = selectedFlavor == AppFlavor.NATIVE &&
                        activeInfo != null && !activeInfo.hasUpdate

                    if (canDirectDownload) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isDownloading) { preferMirror = !preferMirror }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (preferMirror) "下载通道：Cloudflare 专属加速（防 443/404）" else "下载通道：GitHub 直连优先（失败自动切加速）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "切换",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    Button(
                        enabled = !isFetchingFlavor && activeInfo != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = if (isDownloading) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        onClick = {
                            val targetInfo = activeInfo ?: return@Button
                            if (isDownloading) {
                                cancelDownload()
                                isError = false
                                statusMessage = "已取消下载，可切换下载通道或浏览器下载"
                                return@Button
                            }

                            val existing = downloadedApk
                            if (existing != null && existing.exists()) {
                                val launched = AppUpdateManager.installApk(context, existing)
                                if (!launched) {
                                    isError = false
                                    statusMessage = "请允许「逻辑帧」安装未知应用后，返回点击「立即安装」"
                                }
                                return@Button
                            }

                            if (!canDirectDownload) {
                                AppUpdateManager.openInBrowser(context, targetInfo.releasePageUrl)
                                return@Button
                            }

                            isDownloading = true
                            isError = false
                            statusMessage = null
                            activeChannel = if (preferMirror) "国内加速镜像" else "GitHub 直连"
                            progress = 0f
                            downloadJob = scope.launch {
                                runCatching {
                                    AppUpdateManager.downloadApk(
                                        context = context,
                                        updateInfo = targetInfo,
                                        preferMirror = preferMirror,
                                        onChannelChanged = { ch -> activeChannel = ch }
                                    ) { p ->
                                        progress = p
                                    }
                                }.onSuccess { file ->
                                    isDownloading = false
                                    downloadJob = null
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
                                    downloadJob = null
                                    if (e !is CancellationException) {
                                        isError = true
                                        statusMessage = "下载失败：${e.message ?: "网络异常，建议点击下方浏览器下载"}"
                                    }
                                }
                            }
                        }
                    ) {
                        Text(
                            text = when {
                                isDownloading -> "取消下载"
                                downloadedApk != null -> "立即安装"
                                !canDirectDownload -> "前往 GitHub Actions 下载"
                                isNativeUpToDate -> "重新下载当前版本"
                                selectedFlavor != AppFlavor.NATIVE -> "下载并体验 ${selectedFlavor.label}"
                                else -> "立即更新"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        enabled = !isFetchingFlavor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        onClick = {
                            cancelDownload()
                            val rawUrl = if (canDirectDownload) {
                                activeInfo?.apkDownloadUrl ?: activeInfo?.releasePageUrl
                            } else {
                                AppUpdateManager.ALL_RELEASES_WEB
                            } ?: AppUpdateManager.ALL_RELEASES_WEB
                            val targetUrl = if (canDirectDownload) {
                                AppUpdateManager.getPreferredBrowserUrl(rawUrl, preferMirror)
                            } else {
                                rawUrl
                            }
                            AppUpdateManager.openInBrowser(context, targetUrl)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (canDirectDownload) {
                                if (preferMirror) "浏览器镜像加速下载" else "浏览器直接下载"
                            } else {
                                "查看 GitHub 全部版本"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (onIgnoreVersion != null && selectedFlavor == AppFlavor.NATIVE) {
                            TextButton(
                                onClick = {
                                    cancelDownload()
                                    onIgnoreVersion()
                                }
                            ) {
                                Text(
                                    text = "忽略此版本",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        TextButton(
                            onClick = {
                                cancelDownload()
                                onDismiss()
                            }
                        ) {
                            Text(
                                text = "关闭",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
