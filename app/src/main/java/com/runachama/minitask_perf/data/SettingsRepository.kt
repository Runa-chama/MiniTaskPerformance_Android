package com.runachama.minitask_perf.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "minitask_perf_settings")

data class AppSettings(
    val targets: List<RemoteTarget> = emptyList(),
    val selectedTargetName: String = "",
    val intervalMs: Int = 1000,
    val graphSmoothing: Boolean = true,
    val tempUnit: String = "c", // "c" or "f"
    val themeMode: String = "system", // "light", "dark", or "system"
)

class SettingsRepository(private val context: Context) {

    private val targetsKey = stringPreferencesKey("targets")
    private val selectedTargetKey = stringPreferencesKey("selected_target")
    private val intervalKey = stringPreferencesKey("interval_ms")
    private val smoothingKey = stringPreferencesKey("graph_smoothing")
    private val tempUnitKey = stringPreferencesKey("temp_unit")
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            targets = parseTargets(prefs[targetsKey] ?: ""),
            selectedTargetName = prefs[selectedTargetKey] ?: "",
            intervalMs = prefs[intervalKey]?.toIntOrNull() ?: 1000,
            graphSmoothing = prefs[smoothingKey]?.toBoolean() ?: true,
            tempUnit = prefs[tempUnitKey] ?: "c",
            themeMode = prefs[themeModeKey]?.takeIf { it == "light" || it == "dark" || it == "system" } ?: "system",
        )
    }

    suspend fun saveTargets(targets: List<RemoteTarget>) {
        context.dataStore.edit { prefs ->
            prefs[targetsKey] = encodeTargets(targets)
        }
    }

    suspend fun saveSelectedTarget(name: String) {
        context.dataStore.edit { prefs ->
            prefs[selectedTargetKey] = name
        }
    }

    suspend fun saveInterval(intervalMs: Int) {
        context.dataStore.edit { prefs ->
            prefs[intervalKey] = intervalMs.toString()
        }
    }

    suspend fun saveGraphSmoothing(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[smoothingKey] = enabled.toString()
        }
    }

    suspend fun saveTempUnit(unit: String) {
        context.dataStore.edit { prefs ->
            prefs[tempUnitKey] = unit
        }
    }

    suspend fun saveThemeMode(mode: String) {
        context.dataStore.edit { prefs ->
            prefs[themeModeKey] = mode
        }
    }

    private fun encodeTargets(targets: List<RemoteTarget>): String {
        return targets.joinToString("\n") { target ->
            "${target.name}\t${target.host}\t${target.port}\t${target.token}"
        }
    }

    private fun parseTargets(raw: String): List<RemoteTarget> {
        if (raw.isBlank()) return emptyList()
        return raw.lines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size >= 4) {
                    val port = parts[2].toIntOrNull() ?: return@mapNotNull null
                    RemoteTarget(
                        name = parts[0],
                        host = parts[1],
                        port = port,
                        token = parts[3],
                    )
                } else null
            }
    }
}