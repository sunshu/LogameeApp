package com.logamee.logamee_app

import android.os.Build
import android.os.Bundle
import com.tencent.bugly.crashreport.CrashReport
import io.flutter.embedding.android.FlutterActivity

class MainActivity : FlutterActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            val strategy = CrashReport.UserStrategy(applicationContext).apply {
                appChannel = "github_release_flutter"
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
                isUploadProcess = true
            }
            CrashReport.initCrashReport(applicationContext, "a37470baaa", false, strategy)
            CrashReport.putUserData(applicationContext, "flavor", "flutter")
        }
    }
}
