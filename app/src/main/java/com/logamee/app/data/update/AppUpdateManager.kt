package com.logamee.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.logamee.app.BuildConfig
import com.logamee.app.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

enum class AppFlavor(
    val id: String,
    val label: String,
    val subtitle: String,
    val branch: String,
    val tagPrefix: String,
    val actionsUrl: String
) {
    NATIVE(
        id = "native",
        label = "原生版",
        subtitle = "Kotlin + Jetpack Compose",
        branch = "main",
        tagPrefix = "v",
        actionsUrl = "https://github.com/sunshu/LogameeApp/actions/workflows/android-build.yml"
    ),
    FLUTTER(
        id = "flutter",
        label = "Flutter 版",
        subtitle = "Flutter 3 + Dart（支持 iOS/Android）",
        branch = "flutter",
        tagPrefix = "flutter-v",
        actionsUrl = "https://github.com/sunshu/LogameeApp/actions/workflows/flutter-build.yml"
    ),
    RN_EXPO(
        id = "rn-expo",
        label = "RN Expo 版",
        subtitle = "React Native + Expo（支持 iOS/Android）",
        branch = "rn-expo",
        tagPrefix = "rn-v",
        actionsUrl = "https://github.com/sunshu/LogameeApp/actions/workflows/rn-build.yml"
    )
}

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = ""
)

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

data class AppUpdateInfo(
    val flavor: AppFlavor = AppFlavor.NATIVE,
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val hasUpdate: Boolean,
    val isPublishedRelease: Boolean = true
) {
    val formattedSize: String
        get() = when {
            apkSizeBytes <= 0L -> ""
            apkSizeBytes < 1024L * 1024L -> "${apkSizeBytes / 1024L} KB"
            else -> String.format("%.1f MB", apkSizeBytes / (1024.0 * 1024.0))
        }
}

object AppUpdateManager {

    private const val REPO = "sunshu/LogameeApp"
    private const val CF_CUSTOM_BASE = "https://logame-dl.danbaokid.com"
    private const val CF_WORKERS_BASE = "https://logame-dl.sunshuformate.workers.dev"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val RELEASES_LIST_API = "https://api.github.com/repos/$REPO/releases?per_page=20"
    private const val LATEST_RELEASE_WEB = "https://github.com/$REPO/releases/latest"
    const val ALL_RELEASES_WEB = "https://github.com/$REPO/releases"

    private val MIRROR_PREFIXES = listOf(
        "$CF_WORKERS_BASE/",
        "$CF_CUSTOM_BASE/"
    )

    fun buildDownloadCandidates(rawUrl: String, preferMirror: Boolean): List<String> {
        val mirrors = MIRROR_PREFIXES.map { prefix -> "$prefix$rawUrl" }
        return if (preferMirror) mirrors + rawUrl else listOf(rawUrl) + mirrors
    }

    fun getPreferredBrowserUrl(rawUrl: String, @Suppress("UNUSED_PARAMETER") preferMirror: Boolean): String =
        rawUrl

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val noRedirectClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }

    suspend fun checkLatestRelease(
        flavor: AppFlavor = AppFlavor.NATIVE,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): AppUpdateInfo = withContext(Dispatchers.IO) {
        // 1. Prefer dedicated Cloudflare custom domain, then workers.dev, then GitHub API
        runCatching { fetchFlavorFromReleasesEndpoint("$CF_CUSTOM_BASE/api/releases", flavor, currentVersion) }
            .recoverCatching { fetchFlavorFromReleasesEndpoint("$CF_WORKERS_BASE/api/releases", flavor, currentVersion) }
            .getOrElse {
                when (flavor) {
                    AppFlavor.NATIVE -> {
                        runCatching { fetchNativeViaGitHubApi(currentVersion) }
                            .getOrElse { fetchNativeViaWebRedirect(currentVersion) }
                    }
                    AppFlavor.FLUTTER, AppFlavor.RN_EXPO -> {
                        runCatching { fetchFlavorFromReleasesEndpoint(RELEASES_LIST_API, flavor, currentVersion) }
                            .getOrElse { buildCiFallbackInfo(flavor) }
                    }
                }
            }
    }

    private fun fetchFlavorFromReleasesEndpoint(
        endpointUrl: String,
        flavor: AppFlavor,
        currentVersion: String
    ): AppUpdateInfo {
        val request = Request.Builder()
            .url(endpointUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LogameeApp-Android/$currentVersion")
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("HTTP ${resp.code}")
            }
            val bodyStr = resp.body?.string().orEmpty()
            val releases = NetworkModule.json.decodeFromString<List<GitHubReleaseDto>>(bodyStr)

            val matched = when (flavor) {
                AppFlavor.NATIVE -> releases.firstOrNull { r ->
                    val tag = r.tagName.lowercase()
                    tag.startsWith("v") && !tag.contains("flutter") && !tag.contains("rn")
                }
                AppFlavor.FLUTTER, AppFlavor.RN_EXPO -> {
                    val keyword = if (flavor == AppFlavor.FLUTTER) "flutter" else "rn"
                    releases.firstOrNull { r ->
                        r.tagName.startsWith(flavor.tagPrefix, ignoreCase = true) ||
                            r.assets.any {
                                it.name.endsWith(".apk", ignoreCase = true) &&
                                    it.name.contains(keyword, ignoreCase = true)
                            }
                    }
                }
            } ?: return if (flavor == AppFlavor.NATIVE) {
                error("未找到原生版 Release")
            } else {
                buildCiFallbackInfo(flavor)
            }

            val keyword = when (flavor) {
                AppFlavor.FLUTTER -> "flutter"
                AppFlavor.RN_EXPO -> "rn"
                AppFlavor.NATIVE -> ""
            }
            val apkAsset = matched.assets.firstOrNull { asset ->
                val name = asset.name.lowercase()
                if (!name.endsWith(".apk")) return@firstOrNull false
                if (keyword.isEmpty()) !name.contains("flutter") && !name.contains("-rn-")
                else name.contains(keyword)
            } ?: matched.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }

            val normalizedRemote = normalizeVersion(matched.tagName)
            val cleanNotes = cleanReleaseNotes(matched.body.orEmpty())
            val hasUpdate = if (flavor == AppFlavor.NATIVE) {
                compareVersions(normalizedRemote, normalizeVersion(currentVersion)) > 0
            } else {
                true
            }

            return AppUpdateInfo(
                flavor = flavor,
                tagName = matched.tagName.ifBlank { "${flavor.tagPrefix}$normalizedRemote" },
                versionName = normalizedRemote,
                title = matched.name?.takeIf { it.isNotBlank() } ?: matched.tagName,
                releaseNotes = cleanNotes.ifBlank { "${flavor.label}（${flavor.subtitle}）最新版本。" },
                releasePageUrl = matched.htmlUrl.ifBlank { flavor.actionsUrl },
                apkName = apkAsset?.name,
                apkDownloadUrl = apkAsset?.downloadUrl,
                apkSizeBytes = apkAsset?.size ?: 0L,
                hasUpdate = hasUpdate,
                isPublishedRelease = true
            )
        }
    }

    private fun fetchNativeViaGitHubApi(currentVersion: String): AppUpdateInfo {
        val request = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LogameeApp-Android/$currentVersion")
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("GitHub API HTTP ${resp.code}")
            }
            val bodyStr = resp.body?.string().orEmpty()
            val release = NetworkModule.json.decodeFromString<GitHubReleaseDto>(bodyStr)
            val normalizedRemote = normalizeVersion(release.tagName)
            val apkAsset = release.assets.firstOrNull { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) &&
                    !asset.name.contains("flutter", ignoreCase = true) &&
                    !asset.name.contains("-rn-", ignoreCase = true)
            } ?: release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            val cleanNotes = cleanReleaseNotes(release.body.orEmpty())
            val hasUpdate = compareVersions(normalizedRemote, normalizeVersion(currentVersion)) > 0

            return AppUpdateInfo(
                flavor = AppFlavor.NATIVE,
                tagName = release.tagName.ifBlank { "v$normalizedRemote" },
                versionName = normalizedRemote,
                title = release.name?.takeIf { it.isNotBlank() } ?: release.tagName,
                releaseNotes = cleanNotes.ifBlank { "包含体验优化与问题修复。" },
                releasePageUrl = release.htmlUrl.ifBlank { LATEST_RELEASE_WEB },
                apkName = apkAsset?.name,
                apkDownloadUrl = apkAsset?.downloadUrl,
                apkSizeBytes = apkAsset?.size ?: 0L,
                hasUpdate = hasUpdate,
                isPublishedRelease = true
            )
        }
    }

    private fun buildCiFallbackInfo(flavor: AppFlavor): AppUpdateInfo {
        val defaultTag = when (flavor) {
            AppFlavor.FLUTTER -> "flutter-v0.1.0"
            AppFlavor.RN_EXPO -> "rn-v0.1.0"
            AppFlavor.NATIVE -> "v${BuildConfig.VERSION_NAME}"
        }
        val defaultApkName = when (flavor) {
            AppFlavor.FLUTTER -> "LogameeApp-flutter-v0.1.0.apk"
            AppFlavor.RN_EXPO -> "LogameeApp-rn-v0.1.0.apk"
            AppFlavor.NATIVE -> "LogameeApp-v${BuildConfig.VERSION_NAME}-release.apk"
        }
        val directUrl = "https://github.com/$REPO/releases/download/$defaultTag/$defaultApkName"
        return AppUpdateInfo(
            flavor = flavor,
            tagName = defaultTag,
            versionName = "0.1.0",
            title = "${flavor.label} $defaultTag",
            releaseNotes = "${flavor.label}（${flavor.subtitle}）独立包名版本，可与原生版共存安装。\n\n" +
                "点击下方按钮支持应用内镜像加速下载并安装；若最新构建刚触发尚未完成，也可前往 GitHub Actions 查看进度。",
            releasePageUrl = flavor.actionsUrl,
            apkName = defaultApkName,
            apkDownloadUrl = directUrl,
            apkSizeBytes = 0L,
            hasUpdate = true,
            isPublishedRelease = true
        )
    }

    private fun fetchNativeViaWebRedirect(currentVersion: String): AppUpdateInfo {
        val request = Request.Builder()
            .url(LATEST_RELEASE_WEB)
            .head()
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            .build()

        noRedirectClient.newCall(request).execute().use { resp ->
            val location = resp.header("Location")
                ?: error("无法获取最新版本信息 (HTTP ${resp.code})")
            val tag = location.substringAfterLast("/tag/", "").substringBefore("?").trim()
            if (tag.isBlank()) {
                error("解析最新版本号失败")
            }
            val normalizedRemote = normalizeVersion(tag)
            val apkName = "LogameeApp-$tag-release.apk"
            val downloadUrl = "https://github.com/$REPO/releases/download/$tag/$apkName"
            val hasUpdate = compareVersions(normalizedRemote, normalizeVersion(currentVersion)) > 0

            return AppUpdateInfo(
                flavor = AppFlavor.NATIVE,
                tagName = tag,
                versionName = normalizedRemote,
                title = tag,
                releaseNotes = "发现新版本 $tag，包含最新功能与问题修复。",
                releasePageUrl = location,
                apkName = apkName,
                apkDownloadUrl = downloadUrl,
                apkSizeBytes = 0L,
                hasUpdate = hasUpdate,
                isPublishedRelease = true
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        updateInfo: AppUpdateInfo,
        preferMirror: Boolean = false,
        onChannelChanged: (String) -> Unit = {},
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val rawUrl = updateInfo.apkDownloadUrl ?: error("该版本未附带 APK 下载文件")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val rawName = updateInfo.apkName?.takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "LogameeApp-${updateInfo.tagName}-release.apk"
        val fileName = File(rawName).name
        val outFile = File(updatesDir, fileName)

        val candidates = buildDownloadCandidates(rawUrl, preferMirror)
        var lastError: Throwable? = null

        for ((index, candidateUrl) in candidates.withIndex()) {
            val channelLabel = if (candidateUrl == rawUrl) {
                "GitHub 直连"
            } else {
                "国内加速镜像 ${index + 1}"
            }
            withContext(Dispatchers.Main) { onChannelChanged(channelLabel) }

            val request = Request.Builder()
                .url(candidateUrl)
                .header("User-Agent", "LogameeApp-Android/${BuildConfig.VERSION_NAME}")
                .build()

            val call = client.newCall(request)
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}")
                    }
                    val body = resp.body ?: error("响应体为空")
                    val total = body.contentLength().takeIf { it > 0L } ?: updateInfo.apkSizeBytes
                    var lastReported = -1f
                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                kotlinx.coroutines.currentCoroutineContext().let { ctx ->
                                    if (ctx[kotlinx.coroutines.Job]?.isActive == false) {
                                        call.cancel()
                                        outFile.delete()
                                        throw kotlinx.coroutines.CancellationException("已取消下载")
                                    }
                                }
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (total > 0L) {
                                    val p = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                    if (kotlin.math.abs(p - lastReported) >= 0.01f) {
                                        lastReported = p
                                        withContext(Dispatchers.Main) { onProgress(p) }
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                }
                // Verify downloaded file is a valid ZIP/APK archive (magic bytes 'PK')
                val isValidApk = outFile.exists() && outFile.length() > 1024L && runCatching {
                    outFile.inputStream().use { ins ->
                        ins.read() == 0x50 && ins.read() == 0x4B
                    }
                }.getOrDefault(false)
                if (!isValidApk) {
                    error("下载文件校验失败（非有效 APK 安装包）")
                }
                withContext(Dispatchers.Main) { onProgress(1f) }
                return@withContext outFile
            } catch (e: kotlinx.coroutines.CancellationException) {
                call.cancel()
                outFile.delete()
                throw e
            } catch (e: Throwable) {
                outFile.delete()
                lastError = e
            }
        }

        throw lastError ?: IllegalStateException("所有下载线路均失败，请尝试切换加速镜像或浏览器下载")
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settingsIntent) }
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openInBrowser(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    internal fun normalizeVersion(raw: String): String =
        raw.trim()
            .removePrefix("flutter-")
            .removePrefix("rn-")
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")

    internal fun compareVersions(remote: String, local: String): Int {
        val rParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    private fun cleanReleaseNotes(raw: String): String {
        val cleaned = raw.lines()
            .map { it.trim() }
            .filterNot { t ->
                t.isEmpty() ||
                    t.startsWith("![") ||
                    t.contains("api.qrserver.com") ||
                    t.startsWith("直链下载") ||
                    t.contains("手机扫码直接下载安装") ||
                    t.contains("Full Changelog") ||
                    t.startsWith("https://github.com/")
            }
            .map { line ->
                line.replace(Regex("^#+\\s*"), "")
                    .replace("**", "")
                    .replace("`", "")
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()
        return cleaned.ifBlank { "包含最新功能优化与问题修复，建议更新体验。" }
    }
}
