package com.portalpasazera.ui

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

internal data class TouchPulse(val durationMs: Long, val amplitude: Int)

internal fun touchPulse(level: String, enabled: Boolean): TouchPulse? {
    if (!enabled) return null
    return when (level) {
        "1" -> TouchPulse(24, 150)
        "2" -> TouchPulse(48, 255)
        else -> null
    }
}

@Suppress("DEPRECATION")
internal class PortalHaptics(
    private val context: Context,
    private val vision: Vision,
    private val fallback: HapticFeedback
) : HapticFeedback {
    private val motor by lazy {
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else context.getSystemService(Vibrator::class.java)
    }

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (vision.feedback == "0") return
        try {
            val enabled = Settings.System.getInt(context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
            val pulse = touchPulse(vision.feedback, enabled) ?: return
            val vibrator = motor
            if (vibrator == null || !vibrator.hasVibrator()) {
                fallback.performHapticFeedback(hapticFeedbackType)
                return
            }
            val effect = VibrationEffect.createOneShot(pulse.durationMs, pulse.amplitude)
            // Keep the system's touch intensity and Do Not Disturb policy in control.
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                vibrator.vibrate(effect, AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            }
        } catch (_: SecurityException) {
            fallback.performHapticFeedback(hapticFeedbackType)
        }
    }
}

@Composable
internal fun rememberTouch(): () -> Unit {
    val feedback = LocalHapticFeedback.current
    return { feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
}
