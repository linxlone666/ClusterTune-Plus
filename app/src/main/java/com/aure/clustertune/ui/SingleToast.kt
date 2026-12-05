package com.aure.clustertune.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.aure.clustertune.apps.ForegroundAppInfo
import com.aure.clustertune.model.AppSettings

object SingleToast {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentToast: Toast? = null
    private var currentBanner: ProfileSwitchBanner? = null
    private val dismissBanner = Runnable { clearBanner() }

    fun show(
        context: Context,
        message: String,
        duration: Int = Toast.LENGTH_SHORT,
    ) {
        val appContext = context.applicationContext
        mainHandler.post {
            clearBanner()
            currentToast?.cancel()
            currentToast = Toast.makeText(appContext, message, duration).also { toast ->
                toast.show()
            }
        }
    }

    fun showProfileApplied(
        context: Context,
        profileName: String,
        settings: AppSettings,
        app: ForegroundAppInfo? = null,
    ) {
        val appContext = context.applicationContext
        mainHandler.post {
            clearBanner()
            currentToast?.cancel()
            currentToast = null
            val banner = ProfileSwitchBanner.show(appContext, profileName, settings, app)
            if (banner == null) {
                currentToast = Toast.makeText(appContext, profileName, Toast.LENGTH_SHORT).also { it.show() }
            } else {
                currentBanner = banner
                mainHandler.postDelayed(dismissBanner, banner.durationMillis)
            }
        }
    }

    fun cancel() {
        mainHandler.post {
            clearBanner()
            currentToast?.cancel()
            currentToast = null
        }
    }

    private fun clearBanner() {
        mainHandler.removeCallbacks(dismissBanner)
        currentBanner?.remove()
        currentBanner = null
    }
}
