package com.logamee.app.telemetry

import android.content.Context
import android.os.Build
import android.webkit.WebView
import com.logamee.app.BuildConfig
import com.tencent.bugly.crashreport.BuglyLog
import com.tencent.bugly.crashreport.CrashReport

object BuglyReporter {
    private const val BUGLY_APP_ID = "a37470baaa"

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val appCtx = context.applicationContext
        runCatching {
            val strategy = CrashReport.UserStrategy(appCtx).apply {
                appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                appChannel = "github_release"
                appPackageName = appCtx.packageName
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
                isUploadProcess = true
            }
            CrashReport.initCrashReport(appCtx, BUGLY_APP_ID, BuildConfig.DEBUG, strategy)
            CrashReport.putUserData(appCtx, "flavor", "native_compose")
            CrashReport.putUserData(appCtx, "android_sdk", Build.VERSION.SDK_INT.toString())
            val webViewPkg = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WebView.getCurrentWebViewPackage()?.let { "${it.packageName}:${it.versionName}" }
                } else {
                    null
                }
            }.getOrNull()
            if (!webViewPkg.isNullOrBlank()) {
                CrashReport.putUserData(appCtx, "webview_pkg", webViewPkg)
            }
            initialized = true
        }
    }

    fun setCurrentRoute(context: Context, route: String) {
        if (!initialized) return
        runCatching {
            CrashReport.putUserData(context.applicationContext, "current_route", route.take(80))
            BuglyLog.i("Nav", "route=$route")
        }
    }

    fun putUserData(context: Context, key: String, value: String) {
        if (!initialized) return
        runCatching {
            CrashReport.putUserData(context.applicationContext, key.take(40), value.take(160))
        }
    }

    fun logInfo(tag: String, message: String) {
        if (!initialized) return
        runCatching {
            BuglyLog.i(tag, message.take(300))
        }
    }

    fun reportNonFatal(tag: String, message: String, throwable: Throwable? = null) {
        if (!initialized) return
        runCatching {
            BuglyLog.e(tag, message.take(300))
            val err = throwable ?: RuntimeException("[$tag] $message")
            CrashReport.postCatchedException(err)
        }
    }
}
