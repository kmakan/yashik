package com.vault.yashik

import android.content.Context
import android.content.res.Configuration
import android.os.Build

// Цвета: разбор HEX, системный акцент Material You, поверхности темы.
object YashikColors {
    const val FALLBACK_ACCENT_NIGHT = 0xFFA6C8FF.toInt()
    const val FALLBACK_ACCENT_DAY = 0xFF2F6FD0.toInt()
    const val FALLBACK_SURFACE_NIGHT = 0xFF273141.toInt()
    const val FALLBACK_SURFACE_DAY = 0xFFDDE3EA.toInt()

    /// "#RRGGBB", "#RGB", без решётки; при ошибке — fallback.
    fun parseHex(input: String?, fallback: Int): Int {
        val raw = input?.trim() ?: return fallback
        var s = if (raw.startsWith("#")) raw.substring(1) else raw
        s = s.trim()
        if (s.length == 3) {
            val sb = StringBuilder()
            for (ch in s) sb.append(ch).append(ch)
            s = sb.toString()
        }
        if (s.length != 6) return fallback
        return try {
            (0xFF shl 24) or s.toInt(16)
        } catch (e: Throwable) {
            fallback
        }
    }

    fun toHex(color: Int): String = String.format("#%06X", color and 0x00FFFFFF)

    fun withAlpha(color: Int, opacity: Float): Int {
        val a = (opacity.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    fun isNight(ctx: Context): Boolean {
        val mode = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    private fun systemColor(ctx: Context, name: String, fallback: Int): Int {
        return try {
            val id = ctx.resources.getIdentifier(name, "color", "android")
            if (id != 0) ctx.getColor(id) else fallback
        } catch (e: Throwable) {
            fallback
        }
    }

    /// Акцент системной темы (Material You, Android 12+). На старых — запасной цвет.
    fun themeAccent(ctx: Context): Int {
        if (Build.VERSION.SDK_INT < 31) {
            return if (isNight(ctx)) FALLBACK_ACCENT_NIGHT else FALLBACK_ACCENT_DAY
        }
        return if (isNight(ctx)) {
            systemColor(ctx, "system_accent1_200", FALLBACK_ACCENT_NIGHT)
        } else {
            systemColor(ctx, "system_accent1_600", FALLBACK_ACCENT_DAY)
        }
    }

    /// Поверхность под тонированной иконкой (как в системном лаунчере).
    fun themeSurface(ctx: Context): Int {
        if (Build.VERSION.SDK_INT < 31) {
            return if (isNight(ctx)) FALLBACK_SURFACE_NIGHT else FALLBACK_SURFACE_DAY
        }
        return if (isNight(ctx)) {
            systemColor(ctx, "system_neutral1_800", FALLBACK_SURFACE_NIGHT)
        } else {
            systemColor(ctx, "system_neutral1_200", FALLBACK_SURFACE_DAY)
        }
    }
}
