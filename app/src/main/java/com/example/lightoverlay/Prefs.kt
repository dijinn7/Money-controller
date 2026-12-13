package com.example.lightoverlay

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val NAME = "light_overlay_prefs"
    private const val KEY_TARGET_TEXT = "target_text"
    private const val KEY_TARGET_PKG = "target_pkg"
    private const val KEY_COOLDOWN_MS = "cooldown_ms"
    private const val KEY_OPACITY = "opacity"
    private const val KEY_MONITORING = "monitoring"
    private const val KEY_PASSTHROUGH = "passthrough"
    private const val KEY_X = "overlay_x"
    private const val KEY_Y = "overlay_y"
    private const val KEY_TAP_COUNT = "tap_count"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun getTargetText(ctx: Context): String =
        sp(ctx).getString(KEY_TARGET_TEXT, "Skip") ?: "Skip"

    fun setTargetText(ctx: Context, value: String) =
        sp(ctx).edit().putString(KEY_TARGET_TEXT, value.trim()).apply()

    fun getTargetPackage(ctx: Context): String =
        sp(ctx).getString(KEY_TARGET_PKG, "") ?: ""

    fun setTargetPackage(ctx: Context, value: String) =
        sp(ctx).edit().putString(KEY_TARGET_PKG, value.trim()).apply()

    fun getCooldownMs(ctx: Context): Long =
        sp(ctx).getLong(KEY_COOLDOWN_MS, 1500L).coerceAtLeast(300L)

    fun setCooldownMs(ctx: Context, value: Long) =
        sp(ctx).edit().putLong(KEY_COOLDOWN_MS, value.coerceAtLeast(300L)).apply()

    fun getOpacity(ctx: Context): Float =
        sp(ctx).getFloat(KEY_OPACITY, 0.90f).coerceIn(0.25f, 1.0f)

    fun setOpacity(ctx: Context, value: Float) =
        sp(ctx).edit().putFloat(KEY_OPACITY, value.coerceIn(0.25f, 1.0f)).apply()

    fun isMonitoring(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_MONITORING, false)

    fun setMonitoring(ctx: Context, enabled: Boolean) =
        sp(ctx).edit().putBoolean(KEY_MONITORING, enabled).apply()

    fun isPassThrough(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_PASSTHROUGH, false)

    fun setPassThrough(ctx: Context, enabled: Boolean) =
        sp(ctx).edit().putBoolean(KEY_PASSTHROUGH, enabled).apply()

    fun getOverlayPos(ctx: Context): Pair<Int, Int> =
        sp(ctx).getInt(KEY_X, 40) to sp(ctx).getInt(KEY_Y, 180)

    fun setOverlayPos(ctx: Context, x: Int, y: Int) =
        sp(ctx).edit().putInt(KEY_X, x).putInt(KEY_Y, y).apply()

    fun getTapCount(ctx: Context): Int =
        sp(ctx).getInt(KEY_TAP_COUNT, 0)

    fun incrementTapCount(ctx: Context): Int {
        val next = getTapCount(ctx) + 1
        sp(ctx).edit().putInt(KEY_TAP_COUNT, next).apply()
        return next
    }
}
