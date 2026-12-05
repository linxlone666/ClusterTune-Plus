package com.aure.clustertune.ui

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.text.TextUtils
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.aure.clustertune.R
import com.aure.clustertune.apps.ForegroundAppInfo
import com.aure.clustertune.model.AppSettings
import com.aure.clustertune.overlay.OverlayPermission
import com.aure.clustertune.ui.designsystem.theme.ClusterTuneColors
import com.aure.clustertune.ui.theme.resolveClusterTuneColorScheme
import kotlin.math.roundToInt

internal class ProfileSwitchBanner private constructor(
    private val windows: WindowManager,
    private val view: View,
    val durationMillis: Long,
) {
    fun remove() {
        view.animate().cancel()
        if (view.isAttachedToWindow) {
            try {
                windows.removeViewImmediate(view)
            } catch (_: IllegalArgumentException) {
                // The window manager already detached the banner.
            }
        }
    }

    companion object {
        private const val DISPLAY_MILLIS = 1900
        private const val TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        fun show(
            context: Context,
            profileName: String,
            settings: AppSettings,
            app: ForegroundAppInfo?,
        ): ProfileSwitchBanner? {
            if (!OverlayPermission.canDrawOverlays(context)) return null
            val display = context.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return null

            return try {
                val ui = context.createWindowContext(display, TYPE, null)
                val windows = ui.getSystemService(WindowManager::class.java) ?: return null
                val metrics = windows.currentWindowMetrics
                val insetTypes = WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
                val cutout = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout())
                val width = minOf(ui.dp(320), metrics.bounds.width() - cutout.left - cutout.right - ui.dp(24))
                if (width <= 0) return null
                val input = ui.getSystemService(InputManager::class.java) ?: return null
                val layout = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    TYPE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = ui.dp(10)
                    fitInsetsTypes = insetTypes
                    alpha = input.maximumObscuringOpacityForTouch
                    title = ui.getString(R.string.profile_banner_applied)
                }
                val darkTheme = (ui.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
                val colors = resolveClusterTuneColorScheme(ui, settings, darkTheme)
                val banner = createContent(ui, profileName, app, width, colors)
                val animate = ValueAnimator.areAnimatorsEnabled()
                if (animate) {
                    banner.alpha = .72f
                    banner.scaleX = .98f
                    banner.scaleY = .98f
                }
                windows.addView(banner, layout)
                if (animate) banner.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(120).start()
                val timeout = ui.getSystemService(AccessibilityManager::class.java)?.getRecommendedTimeoutMillis(
                    DISPLAY_MILLIS,
                    AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_ICONS,
                ) ?: DISPLAY_MILLIS
                ProfileSwitchBanner(windows, banner, timeout.toLong())
            } catch (_: SecurityException) {
                null
            } catch (_: WindowManager.BadTokenException) {
                null
            } catch (_: WindowManager.InvalidDisplayException) {
                null
            }
        }

        private fun createContent(
            ui: Context,
            profileName: String,
            app: ForegroundAppInfo?,
            maxWidth: Int,
            colors: ColorScheme,
        ): View {
            val theme = ClusterTuneColors.from(colors)
            val badgeSize = ui.dp(34)
            val padding = ui.dp(12)
            val gap = ui.dp(10)
            val textWidth = (maxWidth - padding * 2 - badgeSize - gap).coerceAtLeast(1)
            val appName = TextView(ui).apply {
                text = app?.label ?: ui.getString(R.string.app_name)
                setTextColor(colors.onSurface.toArgb())
                typeface = Typeface.DEFAULT_BOLD
                textSize = 15f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                this.maxWidth = textWidth
            }
            val profile = TextView(ui).apply {
                text = profileName
                textSize = 13f
                setTextColor(colors.primary.toArgb())
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                this.maxWidth = textWidth
            }
            val icon = ImageView(ui).apply {
                if (app?.icon != null) setImageDrawable(app.icon)
                else setImageResource(R.mipmap.ic_launcher)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            return LinearLayout(ui).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumWidth = minOf(ui.dp(190), maxWidth)
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                setPaddingRelative(padding, ui.dp(8), padding, ui.dp(8))
                background = GradientDrawable().apply {
                    setColor(theme.overlayPanel.toArgb())
                    setStroke(ui.dp(1), theme.subtleBorder.toArgb())
                    cornerRadius = ui.dp(16).toFloat()
                }
                addView(icon, LinearLayout.LayoutParams(badgeSize, badgeSize).apply { marginEnd = gap })
                addView(LinearLayout(ui).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(appName)
                    addView(profile)
                })
            }
        }

        private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    }
}

