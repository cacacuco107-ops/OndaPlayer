package com.onda.player.data

import android.content.Context
import android.content.SharedPreferences
import com.onda.player.ui.theme.AppLanguage
import com.onda.player.ui.theme.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

class PreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("onda_prefs", Context.MODE_PRIVATE)

    fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString("theme_mode", ThemeMode.SYSTEM.name)
        return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun loadLanguage(): AppLanguage {
        val raw = prefs.getString("app_language", AppLanguage.ES.name)
        return AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.ES
    }

    fun saveLanguage(language: AppLanguage) {
        prefs.edit().putString("app_language", language.name).apply()
    }

    fun loadLastBackupMs(): Long = prefs.getLong("last_backup_ms", 0L)

    fun saveLastBackupMs(ms: Long) {
        prefs.edit().putLong("last_backup_ms", ms).apply()
    }

    fun loadFavorites(): Set<String> {
        return prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()
    }

    fun saveFavorites(ids: Set<String>) {
        prefs.edit().putStringSet("favorites", ids).apply()
    }

    fun loadCustomFolders(): Set<String> {
        return prefs.getStringSet("custom_folders", emptySet())?.toSet() ?: emptySet()
    }

    fun saveCustomFolders(uris: Set<String>) {
        prefs.edit().putStringSet("custom_folders", uris).apply()
    }

    fun loadLinkedLyrics(): Map<String, String> {
        val raw = prefs.getString("linked_lyrics", "{}") ?: "{}"
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.getString(k)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveLinkedLyrics(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("linked_lyrics", obj.toString()).apply()
    }

    fun loadPlaylists(): List<Playlist> {
        val raw = prefs.getString("playlists", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val idsArr = o.optJSONArray("trackIds") ?: JSONArray()
                    val ids = buildList {
                        for (j in 0 until idsArr.length()) add(idsArr.getString(j))
                    }
                    add(
                        Playlist(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            trackIds = ids,
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePlaylists(playlists: List<Playlist>) {
        val arr = JSONArray()
        playlists.forEach { p ->
            val o = JSONObject()
            o.put("id", p.id)
            o.put("name", p.name)
            o.put("createdAtMs", p.createdAtMs)
            val ids = JSONArray()
            p.trackIds.forEach { ids.put(it) }
            o.put("trackIds", ids)
            arr.put(o)
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    fun loadEqEnabled(): Boolean = prefs.getBoolean("eq_enabled", true)

    fun loadEqPreset(): EqPreset {
        val raw = prefs.getString("eq_preset", EqPreset.STUDIO.name)
        return EqPreset.entries.firstOrNull { it.name == raw } ?: EqPreset.STUDIO
    }

    fun loadEqCustomLevels(): List<Int> {
        val raw = prefs.getString("eq_levels", "") ?: ""
        if (raw.isBlank()) return EqPreset.STUDIO.gainsDb.map { (it * 100).toInt() }
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
    }

    fun loadBassBoost(): Int = prefs.getInt("eq_bass", EqPreset.STUDIO.bassBoost)
    fun loadVirtualizer(): Int = prefs.getInt("eq_virt", EqPreset.STUDIO.virtualizer)

    fun saveEq(
        enabled: Boolean,
        preset: EqPreset,
        levelsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
    ) {
        prefs.edit()
            .putBoolean("eq_enabled", enabled)
            .putString("eq_preset", preset.name)
            .putString("eq_levels", levelsMb.joinToString(","))
            .putInt("eq_bass", bassBoost)
            .putInt("eq_virt", virtualizer)
            .apply()
    }
}
