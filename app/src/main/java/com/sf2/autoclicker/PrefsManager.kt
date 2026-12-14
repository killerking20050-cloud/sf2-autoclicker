package com.sf2.autoclicker

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("sf2_autoclicker_prefs", Context.MODE_PRIVATE)

    var startX: Int
        get() = prefs.getInt("start_x", 1800)
        set(value) = prefs.edit().putInt("start_x", value).apply()

    var startY: Int
        get() = prefs.getInt("start_y", 900)
        set(value) = prefs.edit().putInt("start_y", value).apply()

    var finishX: Int
        get() = prefs.getInt("finish_x", 1750)
        set(value) = prefs.edit().putInt("finish_x", value).apply()

    var finishY: Int
        get() = prefs.getInt("finish_y", 950)
        set(value) = prefs.edit().putInt("finish_y", value).apply()

    var enableAttack: Boolean
        get() = prefs.getBoolean("enable_attack", false)
        set(value) = prefs.edit().putBoolean("enable_attack", value).apply()

    var attackX: Int
        get() = prefs.getInt("attack_x", 1900)
        set(value) = prefs.edit().putInt("attack_x", value).apply()

    var attackY: Int
        get() = prefs.getInt("attack_y", 700)
        set(value) = prefs.edit().putInt("attack_y", value).apply()

    var cycleDelayMs: Long
        get() = prefs.getLong("cycle_delay_ms", 1200L)
        set(value) = prefs.edit().putLong("cycle_delay_ms", value.coerceAtLeast(200L)).apply()

    var randomJitterMs: Long
        get() = prefs.getLong("random_jitter_ms", 150L)
        set(value) = prefs.edit().putLong("random_jitter_ms", value.coerceAtLeast(0L)).apply()
}
