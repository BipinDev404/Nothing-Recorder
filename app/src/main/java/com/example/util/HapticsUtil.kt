package com.example.util

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object HapticsUtil {

    private fun getVibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    fun tick(context: Context, enabled: Boolean, playSound: Boolean = false) {
        if (enabled) {
            val v = getVibrator(context)
            if (v?.hasVibrator() == true) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            }
        }
        if (playSound) {
            try {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.35f)
            } catch (_: Exception) {}
        }
    }

    fun heavyClick(context: Context, enabled: Boolean, playSound: Boolean = false) {
        if (enabled) {
            val v = getVibrator(context)
            if (v?.hasVibrator() == true) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            }
        }
        if (playSound) {
            try {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_UP, 0.45f)
            } catch (_: Exception) {}
        }
    }

    fun doubleClick(context: Context, enabled: Boolean) {
        if (!enabled) return
        val v = getVibrator(context)
        if (v?.hasVibrator() == true) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
        }
    }
}
