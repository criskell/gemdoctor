package dev.gemdoctor.c

import android.content.Context

class QuietPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("quiet", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) {
            prefs.edit().putBoolean("enabled", value).commit()
        }

    var saved: Int?
        get() = if (prefs.contains("saved")) prefs.getInt("saved", 0) else null
        set(value) {
            val editor = prefs.edit()
            if (value == null) editor.remove("saved") else editor.putInt("saved", value)
            editor.commit()
        }
}
