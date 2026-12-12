package com.hossamalshazly.smartkeyboard

import android.content.Context

/** Every user setting lives here, on the device only. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("smart_keyboard", Context.MODE_PRIVATE)

    var geminiKey: String
        get() = sp.getString("gemini_key", "").orEmpty()
        set(value) = sp.edit().putString("gemini_key", value).apply()

    /** Model id chosen by the user, e.g. "gemini-2.0-flash". Empty means auto-pick. */
    var model: String
        get() = sp.getString("model", "").orEmpty()
        set(value) = sp.edit().putString("model", value).apply()

    /** Model ids returned by the API last time, one per line. */
    var modelCache: String
        get() = sp.getString("model_cache", "").orEmpty()
        set(value) = sp.edit().putString("model_cache", value).apply()

    var haptics: Boolean
        get() = sp.getBoolean("haptics", true)
        set(value) = sp.edit().putBoolean("haptics", value).apply()

    var soundOnKey: Boolean
        get() = sp.getBoolean("sound", false)
        set(value) = sp.edit().putBoolean("sound", value).apply()

    var showNumberRow: Boolean
        get() = sp.getBoolean("number_row", true)
        set(value) = sp.edit().putBoolean("number_row", value).apply()

    /** Clipboard entries are dropped after this many hours unless pinned. */
    var clipboardRetentionHours: Int
        get() = sp.getInt("clipboard_hours", 24)
        set(value) = sp.edit().putInt("clipboard_hours", value).apply()

    var clipboardEnabled: Boolean
        get() = sp.getBoolean("clipboard_enabled", true)
        set(value) = sp.edit().putBoolean("clipboard_enabled", value).apply()

    /** Last used keyboard language: "ar" or "en". */
    var language: String
        get() = sp.getString("language", "ar").orEmpty()
        set(value) = sp.edit().putString("language", value).apply()

    var lastBackupAt: Long
        get() = sp.getLong("last_backup", 0L)
        set(value) = sp.edit().putLong("last_backup", value).apply()
}
