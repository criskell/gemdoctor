package dev.gemdoctor.b

import android.content.Context
import android.content.Intent
import android.net.Uri

class WatchSettings(private val context: Context) {
    private val preferences = context.getSharedPreferences("watch", Context.MODE_PRIVATE)

    var folder: Uri?
        get() = preferences.getString("folder", null)?.let(Uri::parse)
        set(value) = preferences.edit().putString("folder", value?.toString()).apply()

    var enabled: Boolean
        get() = preferences.getBoolean("enabled", false)
        set(value) = preferences.edit().putBoolean("enabled", value).apply()

    val since: Long get() = preferences.getLong("since", System.currentTimeMillis())

    var done: Map<String, Long>
        get() = preferences.getStringSet("done", emptySet()).orEmpty().associate {
            it.substringAfter('|') to it.substringBefore('|').toLong()
        }
        set(value) = preferences.edit().putStringSet("done", value.map { "${it.value}|${it.key}" }.toSet()).apply()

    fun beginSession() {
        preferences.edit()
            .putBoolean("enabled", true)
            .putLong("since", System.currentTimeMillis())
            .remove("done")
            .apply()
    }

    fun hasAccess(): Boolean {
        val target = folder ?: return false
        return context.contentResolver.persistedUriPermissions.any { it.uri == target && it.isReadPermission }
    }

    fun grant(uri: Uri) {
        val resolver = context.contentResolver
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        folder?.takeIf { it != uri }?.let {
            runCatching { resolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        folder = uri
    }
}
