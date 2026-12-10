package com.hansujin.hbooster.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hansujin.hbooster.domain.DefaultDisplay
import com.hansujin.hbooster.domain.TargetResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(context: Context) {

    private val store = context.applicationContext.dataStore

    private object Keys {
        val DEFAULT_W = intPreferencesKey("default_width")
        val DEFAULT_H = intPreferencesKey("default_height")
        val DEFAULT_DPI = intPreferencesKey("default_density")
        val PRESET = intPreferencesKey("preset_percent")
        val AUTO_MODE = booleanPreferencesKey("auto_mode")

        /** "Sedang diturunkan" flag and the applied values. Set BEFORE `wm` runs. */
        val LOWERED = booleanPreferencesKey("lowered")
        val LOWERED_W = intPreferencesKey("lowered_width")
        val LOWERED_H = intPreferencesKey("lowered_height")
        val LOWERED_DPI = intPreferencesKey("lowered_density")
        val LOWERED_PERCENT = intPreferencesKey("lowered_percent")

        /** Packages checked in the Boost screen. */
        val BOOST_SELECTED = stringSetPreferencesKey("boost_selected")
        val FOCUS_MODE = booleanPreferencesKey("focus_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")

        /** Set when H-Booster turned DND on; holds the interruption filter to go back to. */
        val DND_ACTIVE = booleanPreferencesKey("dnd_active")
        val DND_PREVIOUS = intPreferencesKey("dnd_previous_filter")
    }

    private val data: Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val defaults: Flow<DefaultDisplay?> = data.map { p ->
        val w = p[Keys.DEFAULT_W]
        val h = p[Keys.DEFAULT_H]
        val d = p[Keys.DEFAULT_DPI]
        if (w != null && h != null && d != null) DefaultDisplay(w, h, d) else null
    }.distinctUntilChanged()

    val presetPercent: Flow<Int> = data.map { it[Keys.PRESET] ?: 100 }.distinctUntilChanged()

    val autoMode: Flow<Boolean> = data.map { it[Keys.AUTO_MODE] ?: false }.distinctUntilChanged()

    val lowered: Flow<TargetResolution?> = data.map { p ->
        if (p[Keys.LOWERED] != true) {
            null
        } else {
            TargetResolution(
                width = p[Keys.LOWERED_W] ?: 0,
                height = p[Keys.LOWERED_H] ?: 0,
                densityDpi = p[Keys.LOWERED_DPI] ?: 0,
                percent = p[Keys.LOWERED_PERCENT] ?: 0,
            )
        }
    }.distinctUntilChanged()

    /** Saves the default display values only once (the first time the app runs). */
    suspend fun saveDefaultsIfMissing(d: DefaultDisplay): Boolean {
        var saved = false
        store.edit { p ->
            if (p[Keys.DEFAULT_W] == null) {
                p[Keys.DEFAULT_W] = d.width
                p[Keys.DEFAULT_H] = d.height
                p[Keys.DEFAULT_DPI] = d.densityDpi
                saved = true
            }
        }
        return saved
    }

    suspend fun setPreset(percent: Int) {
        store.edit { it[Keys.PRESET] = percent }
    }

    suspend fun setAutoMode(enabled: Boolean) {
        store.edit { it[Keys.AUTO_MODE] = enabled }
    }

    suspend fun setLowered(t: TargetResolution) {
        store.edit {
            it[Keys.LOWERED] = true
            it[Keys.LOWERED_W] = t.width
            it[Keys.LOWERED_H] = t.height
            it[Keys.LOWERED_DPI] = t.densityDpi
            it[Keys.LOWERED_PERCENT] = t.percent
        }
    }

    suspend fun clearLowered() {
        store.edit { it[Keys.LOWERED] = false }
    }

    val boostSelected: Flow<Set<String>> = data.map { it[Keys.BOOST_SELECTED] ?: emptySet() }.distinctUntilChanged()

    suspend fun setBoostSelected(packages: Set<String>) {
        store.edit { it[Keys.BOOST_SELECTED] = packages }
    }

    val focusMode: Flow<Boolean> = data.map { it[Keys.FOCUS_MODE] ?: false }.distinctUntilChanged()

    suspend fun setFocusMode(enabled: Boolean) {
        store.edit { it[Keys.FOCUS_MODE] = enabled }
    }

    /** The filter to restore when H-Booster turned DND on, otherwise null. */
    val dndPrevious: Flow<Int?> = data.map { p ->
        if (p[Keys.DND_ACTIVE] == true) p[Keys.DND_PREVIOUS] else null
    }.distinctUntilChanged()

    suspend fun setDndActive(previousFilter: Int) {
        store.edit {
            it[Keys.DND_ACTIVE] = true
            it[Keys.DND_PREVIOUS] = previousFilter
        }
    }

    suspend fun clearDnd() {
        store.edit { it[Keys.DND_ACTIVE] = false }
    }

    val onboardingDone: Flow<Boolean> = data.map { it[Keys.ONBOARDING_DONE] ?: false }.distinctUntilChanged()

    suspend fun setOnboardingDone() {
        store.edit { it[Keys.ONBOARDING_DONE] = true }
    }
}
