package com.tapoff.app

import android.content.Context
import android.content.SharedPreferences

class TapOffPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isFloatingButtonEnabled(): Boolean =
        prefs.getBoolean(KEY_FLOATING_ENABLED, true)

    fun setFloatingButtonEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_ENABLED, enabled).apply()
    }

    fun hasSavedPosition(): Boolean =
        prefs.getBoolean(KEY_HAS_POSITION, false)

    fun getPositionFraction(): OverlayPositionHelper.Fraction =
        OverlayPositionHelper.Fraction(
            xFraction = prefs.getFloat(KEY_X_FRACTION, 1f),
            yFraction = prefs.getFloat(KEY_Y_FRACTION, 0f)
        )

    fun savePositionFraction(fraction: OverlayPositionHelper.Fraction) {
        prefs.edit()
            .putBoolean(KEY_HAS_POSITION, true)
            .putFloat(KEY_X_FRACTION, fraction.xFraction.coerceIn(0f, 1f))
            .putFloat(KEY_Y_FRACTION, fraction.yFraction.coerceIn(0f, 1f))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "tapoff_prefs"
        private const val KEY_FLOATING_ENABLED = "floating_button_enabled"
        private const val KEY_HAS_POSITION = "has_saved_position"
        private const val KEY_X_FRACTION = "floating_x_fraction"
        private const val KEY_Y_FRACTION = "floating_y_fraction"
    }
}
