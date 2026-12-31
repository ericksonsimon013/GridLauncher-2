package com.teelee.gridlaunch.os

import android.content.Context
import android.content.Intent
import android.provider.Settings
import java.util.Locale

data class QuickSettingShortcut(
    val id: String,
    val title: String,
    val keywords: List<String>,
    val action: String
)

object SearchUtils {

    private val QUICK_SETTINGS = listOf(
        QuickSettingShortcut("wifi", "Wi-Fi & Internet", listOf("wifi", "wi-fi", "internet", "network"), Settings.ACTION_WIFI_SETTINGS),
        QuickSettingShortcut("bluetooth", "Bluetooth Devices", listOf("bluetooth", "bt", "audio", "pair"), Settings.ACTION_BLUETOOTH_SETTINGS),
        QuickSettingShortcut("display", "Display & Brightness", listOf("display", "brightness", "screen", "wallpaper"), Settings.ACTION_DISPLAY_SETTINGS),
        QuickSettingShortcut("sound", "Sound & Vibration", listOf("sound", "volume", "ring", "vibrate"), Settings.ACTION_SOUND_SETTINGS),
        QuickSettingShortcut("battery", "Battery & Power", listOf("battery", "power", "saver", "charge"), Settings.ACTION_BATTERY_SAVER_SETTINGS),
        QuickSettingShortcut("apps", "Installed Apps", listOf("apps", "uninstall", "storage", "default"), Settings.ACTION_APPLICATION_SETTINGS),
        QuickSettingShortcut("accessibility", "Accessibility", listOf("accessibility", "lock", "double tap"), Settings.ACTION_ACCESSIBILITY_SETTINGS),
        QuickSettingShortcut("notifications", "Notification Access", listOf("notification", "listener", "alerts"), Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        QuickSettingShortcut("home", "Default Home App", listOf("default", "home", "launcher"), Settings.ACTION_HOME_SETTINGS)
    )

    fun matchQuickSettings(query: String): List<QuickSettingShortcut> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return QUICK_SETTINGS.filter { item ->
            item.title.lowercase().contains(q) || item.keywords.any { it.contains(q) }
        }.take(3)
    }

    fun openQuickSetting(context: Context, action: String): Boolean {
        return runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun evaluateMath(raw: String): String? {
        val expr = raw.replace(" ", "").replace("×", "*").replace("÷", "/")
        if (expr.length < 3 || !expr.any { it in "+-*/" } || !expr.any { it.isDigit() }) {
            return null
        }
        if (expr.any { !it.isDigit() && it !in "+-*/()." }) return null

        return runCatching {
            val value = MathParser(expr).parse()
            require(value.isFinite())
            if (value % 1.0 == 0.0 && value >= -1e12 && value <= 1e12) {
                value.toLong().toString()
            } else {
                String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
            }
        }.getOrNull()
    }

    private class MathParser(private val expr: String) {
        private var pos = 0

        fun parse(): Double {
            val result = parseExpr()
            require(pos == expr.length)
            return result
        }

        private fun peek(): Char? = expr.getOrNull(pos)

        private fun parseExpr(): Double {
            var x = parseTerm()
            while (true) {
                x = when (peek()) {
                    '+' -> { pos++; x + parseTerm() }
                    '-' -> { pos++; x - parseTerm() }
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when (peek()) {
                    '*' -> { pos++; x * parseFactor() }
                    '/' -> {
                        pos++
                        val d = parseFactor()
                        require(d != 0.0)
                        x / d
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            return when (peek()) {
                '+' -> { pos++; parseFactor() }
                '-' -> { pos++; -parseFactor() }
                '(' -> {
                    pos++
                    val inside = parseExpr()
                    require(peek() == ')')
                    pos++
                    inside
                }
                else -> {
                    val start = pos
                    while (peek()?.let { it.isDigit() || it == '.' } == true) pos++
                    require(pos > start)
                    expr.substring(start, pos).toDouble()
                }
            }
        }
    }
}
