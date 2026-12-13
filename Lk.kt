package com.ibrahim.focus

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** Shared Android-side lock state used by MainActivity and LockService. */
object Lk {
    private const val PREFS = "ibrahim_focus_lock"
    private const val CONFIG = "config_json"
    private const val STOP_REQUESTED = "stop_requested"
    private const val COMMAND = "pending_command"

    fun p(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun cfg(context: Context): JSONObject {
        val raw = p(context).getString(CONFIG, null) ?: return JSONObject()
        return try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
    }

    /** Save the complete JSON payload sent by AndroidLock.sync(). */
    fun save(context: Context, json: String) {
        try {
            val parsed = JSONObject(json)
            p(context).edit().putString(CONFIG, parsed.toString()).apply()
        } catch (_: Exception) {
            // Ignore malformed or incomplete bridge payloads; keep the last valid state.
        }
    }

    fun hash(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** Returns true when the package is not locked or currently has a valid unlock. */
    fun allowed(context: Context, packageName: String): Boolean {
        if (packageName.isBlank() || packageName == context.packageName) return true
        val data = cfg(context)
        val apps = data.optJSONArray("apps") ?: JSONArray()
        var locked = false
        for (i in 0 until apps.length()) {
            if (apps.optString(i) == packageName) { locked = true; break }
        }
        if (!locked) return true

        val now = System.currentTimeMillis()
        if (p(context).getLong("pw_$packageName", 0L) > now) return true

        // A currently active reward can unlock all apps (*) or one selected package.
        val end = data.optLong("end", 0L)
        val target = data.optString("t", "")
        if (end > now && (target == "*" || target == packageName)) return true
        return false
    }

    fun requestStop(context: Context) {
        p(context).edit().putBoolean(STOP_REQUESTED, true).apply()
    }

    /** Consumed by the WebView bridge polling loop. */
    fun consumeStopped(context: Context): Boolean {
        val prefs = p(context)
        val value = prefs.getBoolean(STOP_REQUESTED, false)
        if (value) prefs.edit().putBoolean(STOP_REQUESTED, false).apply()
        return value
    }

    fun setCommand(context: Context, command: String) {
        p(context).edit().putString(COMMAND, command).apply()
    }

    /** Returns and clears the next one-shot command, such as "pz" (pause/resume). */
    fun consumeCommand(context: Context): String {
        val prefs = p(context)
        val value = prefs.getString(COMMAND, "") ?: ""
        if (value.isNotEmpty()) prefs.edit().remove(COMMAND).apply()
        return value
    }
}
