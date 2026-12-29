package com.logamee.app.ui

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object PipVideoController {
    @Volatile
    var isFullscreenVideoActive: Boolean = false
        private set

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private val _pipDismissedEvents = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val pipDismissedFlow: kotlinx.coroutines.flow.SharedFlow<Unit> = _pipDismissedEvents

    fun onPipDismissed() {
        _isInPipMode.value = false
        _pipDismissedEvents.tryEmit(Unit)
    }

    fun isPipSupported(activity: Activity?): Boolean {
        if (activity == null) return false
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    fun buildParams(autoEnter: Boolean = false): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    fun setFullscreenVideoActive(activity: Activity?, active: Boolean) {
        isFullscreenVideoActive = active
        if (activity != null && isPipSupported(activity) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                activity.setPictureInPictureParams(buildParams(autoEnter = active))
            }
        }
    }

    fun onPipModeChanged(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun enterPip(activity: Activity?): Boolean {
        if (activity == null || !isPipSupported(activity)) return false
        return runCatching {
            activity.enterPictureInPictureMode(buildParams(autoEnter = isFullscreenVideoActive))
        }.getOrDefault(false)
    }
}
