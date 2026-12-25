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

    private const val LATEST_RELEASE_API = "https://api.github.com/repos/sunshu/LogameeApp/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun checkLatestRelease(currentVersion: String = BuildConfig.VERSION_NAME): AppUpdateInfo =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "LogameeApp-Android/$currentVersion")
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("GitHub 接口返回 HTTP ${resp.code}")
                }
                val bodyStr = resp.body?.string().orEmpty()
                val release = NetworkModule.json.decodeFromString<GitHubReleaseDto>(bodyStr)
                val normalizedRemote = normalizeVersion(release.tagName)
                val apkAsset = release.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }
                val cleanNotes = cleanReleaseNotes(release.body.orEmpty())
                val hasUpdate = compareVersions(normalizedRemote, normalizeVersion(currentVersion)) > 0

                AppUpdateInfo(
                    tagName = release.tagName.ifBlank { "v$normalizedRemote" },
                    versionName = normalizedRemote,
                    title = release.name?.takeIf { it.isNotBlank() } ?: release.tagName,
                    releaseNotes = cleanNotes.ifBlank { "包含体验优化与问题修复。" },
                    releasePageUrl = release.htmlUrl.ifBlank { "https://github.com/sunshu/LogameeApp/releases/latest" },
                    apkName = apkAsset?.name,
                    apkDownloadUrl = apkAsset?.downloadUrl,
                    apkSizeBytes = apkAsset?.size ?: 0L,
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
        // Clean old APKs before downloading
        updatesDir.listFiles()?.forEach { it.delete() }

        val fileName = updateInfo.apkName?.takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "LogameeApp-${updateInfo.tagName}-release.apk"
        val outFile = File(updatesDir, fileName)

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "LogameeApp-Android/${BuildConfig.VERSION_NAME}")
            .build()

        client.newCall(request).execute().use { resp ->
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
        onProgress(1f)
        outFile
    }

    /**
     * Launches the system installer for the downloaded APK.
     * Returns true if install intent was launched, false if user was routed to grant install permission first.
     */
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
        return raw.lines()
            .filterNot { line ->
                val t = line.trim()
                t.startsWith("![") || t.contains("api.qrserver.com") || t.startsWith("直链下载")
            }
            .joinToString("\n")
            .trim()
    }
}
