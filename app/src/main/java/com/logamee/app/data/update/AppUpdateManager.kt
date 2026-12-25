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
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val hasUpdate: Boolean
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
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val LATEST_RELEASE_WEB = "https://github.com/$REPO/releases/latest"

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

    suspend fun checkLatestRelease(currentVersion: String = BuildConfig.VERSION_NAME): AppUpdateInfo =
        withContext(Dispatchers.IO) {
            // Try GitHub API first for rich release notes & exact APK size;
            // fall back to github.com/releases/latest 302 redirect if API is 403 rate-limited (e.g. shared VPN IP).
            runCatching { fetchViaGitHubApi(currentVersion) }
                .getOrElse { fetchViaWebRedirect(currentVersion) }
        }

    private fun fetchViaGitHubApi(currentVersion: String): AppUpdateInfo {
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
            val apkAsset = release.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true)
            }
            val cleanNotes = cleanReleaseNotes(release.body.orEmpty())
            val hasUpdate = compareVersions(normalizedRemote, normalizeVersion(currentVersion)) > 0

            return AppUpdateInfo(
                tagName = release.tagName.ifBlank { "v$normalizedRemote" },
                versionName = normalizedRemote,
                title = release.name?.takeIf { it.isNotBlank() } ?: release.tagName,
                releaseNotes = cleanNotes.ifBlank { "包含体验优化与问题修复。" },
                releasePageUrl = release.htmlUrl.ifBlank { LATEST_RELEASE_WEB },
                apkName = apkAsset?.name,
                apkDownloadUrl = apkAsset?.downloadUrl,
                apkSizeBytes = apkAsset?.size ?: 0L,
                hasUpdate = hasUpdate
            )
        }
    }

    private fun fetchViaWebRedirect(currentVersion: String): AppUpdateInfo {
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
                tagName = tag,
                versionName = normalizedRemote,
                title = tag,
                releaseNotes = "发现新版本 $tag，包含最新功能与问题修复。",
                releasePageUrl = location,
                apkName = apkName,
                apkDownloadUrl = downloadUrl,
                apkSizeBytes = 0L,
                hasUpdate = hasUpdate
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        updateInfo: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val url = updateInfo.apkDownloadUrl ?: error("该版本未附带 APK 下载文件")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val fileName = updateInfo.apkName?.takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "LogameeApp-${updateInfo.tagName}-release.apk"
        val outFile = File(updatesDir, fileName)

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "LogameeApp-Android/${BuildConfig.VERSION_NAME}")
            .build()

        val call = client.newCall(request)
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("下载失败 (HTTP ${resp.code})")
                }
                val body = resp.body ?: error("响应体为空")
                val total = body.contentLength().takeIf { it > 0L } ?: updateInfo.apkSizeBytes
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            if (!kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]!!.isActive) {
                                call.cancel()
                                outFile.delete()
                                throw kotlinx.coroutines.CancellationException("已取消下载")
                            }
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            call.cancel()
            outFile.delete()
            throw e
        }
        onProgress(1f)
        outFile
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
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
        context.startActivity(intent)
        return true
    }

    fun openInBrowser(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")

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
