package com.antirc.android.data

import android.content.Context
import android.net.Uri
import com.antirc.android.model.AppSettings
import com.antirc.android.model.ConnectionRecord
import com.antirc.android.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

class AppRepository(context: Context) {
    private val prefs = context.getSharedPreferences("antirc_prefs", Context.MODE_PRIVATE)

    fun loadConnections(): List<ConnectionRecord> {
        val raw = prefs.getString(KEY_CONNECTIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ConnectionRecord(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            url = obj.getString("url"),
                            googleSessionIndex = obj.optString("googleSessionIndex").ifBlank { null },
                            lastConnectedAt = obj.optLong("lastConnectedAt", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.lastConnectedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveOrUpdateConnection(url: String, customName: String? = null): ConnectionRecord {
        val current = loadConnections().toMutableList()
        val existingIdx = current.indexOfFirst { it.url == url }
        val record = if (existingIdx >= 0) {
            val old = current.removeAt(existingIdx)
            old.copy(
                name = customName?.takeIf { it.isNotBlank() } ?: old.name,
                lastConnectedAt = System.currentTimeMillis()
            )
        } else {
            val defaultName = customName?.takeIf { it.isNotBlank() } ?: deriveDisplayName(url)
            ConnectionRecord(name = defaultName, url = url)
        }
        current.add(0, record)
        persistConnections(current.take(20))
        return record
    }

    fun updateSessionIndex(recordId: String, sessionIndex: String) {
        val current = loadConnections().map {
            if (it.id == recordId) it.copy(googleSessionIndex = sessionIndex) else it
        }
        persistConnections(current)
    }

    fun renameConnection(recordId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val current = loadConnections().map {
            if (it.id == recordId) it.copy(name = trimmed) else it
        }
        persistConnections(current)
    }

    fun deleteConnection(recordId: String) {
        val current = loadConnections().filterNot { it.id == recordId }
        persistConnections(current)
    }

    private fun persistConnections(list: List<ConnectionRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("url", r.url)
                put("googleSessionIndex", r.googleSessionIndex ?: "")
                put("lastConnectedAt", r.lastConnectedAt)
            })
        }
        prefs.edit().putString(KEY_CONNECTIONS, arr.toString()).apply()
    }

    fun loadSettings(): AppSettings {
        val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val themeMode = runCatching { ThemeMode.valueOf(modeName ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
        return AppSettings(
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
            desktopUserAgent = prefs.getBoolean(KEY_DESKTOP_UA, false),
            themeMode = themeMode
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            .putBoolean(KEY_DESKTOP_UA, settings.desktopUserAgent)
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .apply()
    }

    private fun deriveDisplayName(url: String): String {
        return try {
            val uri = Uri.parse(url)
            val host = uri.host ?: "Remote Device"
            if (host == "antigravity.google.com") {
                val instance = uri.pathSegments.firstOrNull { it != "r" && it != "u" && it.length > 3 }
                if (instance != null) "Antigravity (${instance.take(6)})" else "Antigravity Cloud"
            } else {
                host
            }
        } catch (_: Exception) {
            "Remote Device"
        }
    }

    companion object {
        private const val KEY_CONNECTIONS = "connections_v1"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_DESKTOP_UA = "desktop_ua"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
