package io.github.jlieuw.tripmeter.app.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.LiaisonState
import io.github.jlieuw.tripmeter.engine.SpeedUnit

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    // A corrupt settings file is replaced by defaults instead of failing every read.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    produceMigrations = { listOf(GestureDefaultsMigration) },
)

internal object SettingsKeys {
    val distanceUnit = stringPreferencesKey("distanceUnit")
    val trip1Unit = stringPreferencesKey("trip1Unit")
    val trip2Unit = stringPreferencesKey("trip2Unit")
    val speedUnit = stringPreferencesKey("speedUnit")
    val extraSpeedDecimal = booleanPreferencesKey("extraSpeedDecimal")
    val calibrationFactor = doublePreferencesKey("calibrationFactor")
    val backgroundGps = booleanPreferencesKey("backgroundGps")
    val forceLocationManager = booleanPreferencesKey("forceLocationManager")
    val stationaryFilter = booleanPreferencesKey("stationaryFilter")
    val showTripToolbar = booleanPreferencesKey("showTripToolbar")
    val rallyOffsetMs = longPreferencesKey("rallyOffsetMs")
    val equipe = intPreferencesKey("equipe")
    val deviationMinutes = intPreferencesKey("deviationMinutes")
    val compassOverlay = stringPreferencesKey("compassOverlay")
    val compassOffsetDeg = doublePreferencesKey("compassOffsetDeg")
    val analyticsEnabled = booleanPreferencesKey("analyticsEnabled")
    val themeMode = stringPreferencesKey("themeMode")
    val lastMode = stringPreferencesKey("lastMode")
    val tapActions = stringPreferencesKey("tapActions")
    val longPressActions = stringPreferencesKey("longPressActions")
    val volUpTapActions = stringPreferencesKey("volUpTapActions")
    val volDownLongPressActions = stringPreferencesKey("volDownLongPressActions")
    val liaison = stringPreferencesKey("liaison")
    val gestureDefaultsVersion = intPreferencesKey("gestureDefaultsVersion")
}

private val json = Json { ignoreUnknownKeys = true }

private inline fun <reified T : Enum<T>> parseEnum(name: String?): T? =
    name?.let { n -> enumValues<T>().firstOrNull { it.name == n } }

private fun parseActions(raw: String?, default: Set<InputAction>): Set<InputAction> =
    if (raw == null) default
    else raw.split(',').mapNotNull { parseEnum<InputAction>(it.trim()) }.toSet()

private fun encodeActions(s: Set<InputAction>) = s.joinToString(",") { it.name }

/** Maps stored [Preferences] to [Settings]; missing or unknown values fall back to defaults. */
internal fun Preferences.toSettings(): Settings {
    val d = Settings()
    return Settings(
        distanceUnit = parseEnum<DistanceUnit>(this[SettingsKeys.distanceUnit]) ?: d.distanceUnit,
        trip1Unit = parseEnum<DistanceUnit>(this[SettingsKeys.trip1Unit]),
        trip2Unit = parseEnum<DistanceUnit>(this[SettingsKeys.trip2Unit]),
        speedUnit = parseEnum<SpeedUnit>(this[SettingsKeys.speedUnit]) ?: d.speedUnit,
        extraSpeedDecimal = this[SettingsKeys.extraSpeedDecimal] ?: d.extraSpeedDecimal,
        calibrationFactor = this[SettingsKeys.calibrationFactor] ?: d.calibrationFactor,
        backgroundGps = this[SettingsKeys.backgroundGps] ?: d.backgroundGps,
        forceLocationManager = this[SettingsKeys.forceLocationManager] ?: d.forceLocationManager,
        stationaryFilter = this[SettingsKeys.stationaryFilter] ?: d.stationaryFilter,
        showTripToolbar = this[SettingsKeys.showTripToolbar] ?: d.showTripToolbar,
        rallyOffsetMs = this[SettingsKeys.rallyOffsetMs] ?: d.rallyOffsetMs,
        equipe = this[SettingsKeys.equipe] ?: d.equipe,
        deviationMinutes = this[SettingsKeys.deviationMinutes] ?: d.deviationMinutes,
        compassOverlay = parseEnum<CompassOverlay>(this[SettingsKeys.compassOverlay]) ?: d.compassOverlay,
        compassOffsetDeg = this[SettingsKeys.compassOffsetDeg],
        analyticsEnabled = this[SettingsKeys.analyticsEnabled] ?: d.analyticsEnabled,
        themeMode = parseEnum<ThemeMode>(this[SettingsKeys.themeMode]) ?: d.themeMode,
        lastMode = parseEnum<Mode>(this[SettingsKeys.lastMode]) ?: d.lastMode,
        tapActions = parseActions(this[SettingsKeys.tapActions], d.tapActions),
        longPressActions = parseActions(this[SettingsKeys.longPressActions], d.longPressActions),
        volUpTapActions = parseActions(this[SettingsKeys.volUpTapActions], d.volUpTapActions),
        volDownLongPressActions = parseActions(this[SettingsKeys.volDownLongPressActions], d.volDownLongPressActions),
        liaison = this[SettingsKeys.liaison]
            ?.let { runCatching { json.decodeFromString(LiaisonState.serializer(), it) }.getOrNull() }
            ?: d.liaison,
    )
}

/** Writes every field of [s] into the preferences. */
internal fun MutablePreferences.writeSettings(s: Settings) {
    this[SettingsKeys.distanceUnit] = s.distanceUnit.name
    this[SettingsKeys.trip1Unit] = s.trip1Unit?.name ?: ""
    this[SettingsKeys.trip2Unit] = s.trip2Unit?.name ?: ""
    this[SettingsKeys.speedUnit] = s.speedUnit.name
    this[SettingsKeys.extraSpeedDecimal] = s.extraSpeedDecimal
    this[SettingsKeys.calibrationFactor] = s.calibrationFactor
    this[SettingsKeys.backgroundGps] = s.backgroundGps
    this[SettingsKeys.forceLocationManager] = s.forceLocationManager
    this[SettingsKeys.stationaryFilter] = s.stationaryFilter
    this[SettingsKeys.showTripToolbar] = s.showTripToolbar
    this[SettingsKeys.rallyOffsetMs] = s.rallyOffsetMs
    this[SettingsKeys.equipe] = s.equipe
    this[SettingsKeys.deviationMinutes] = s.deviationMinutes
    this[SettingsKeys.compassOverlay] = s.compassOverlay.name
    if (s.compassOffsetDeg != null) this[SettingsKeys.compassOffsetDeg] = s.compassOffsetDeg else remove(SettingsKeys.compassOffsetDeg)
    this[SettingsKeys.analyticsEnabled] = s.analyticsEnabled
    this[SettingsKeys.themeMode] = s.themeMode.name
    this[SettingsKeys.lastMode] = s.lastMode.name
    this[SettingsKeys.tapActions] = encodeActions(s.tapActions)
    this[SettingsKeys.longPressActions] = encodeActions(s.longPressActions)
    this[SettingsKeys.volUpTapActions] = encodeActions(s.volUpTapActions)
    this[SettingsKeys.volDownLongPressActions] = encodeActions(s.volDownLongPressActions)
    this[SettingsKeys.liaison] = json.encodeToString(LiaisonState.serializer(), s.liaison)
}

private val OLD_TAP_DEFAULT = emptySet<InputAction>()
private val OLD_LONG_PRESS_DEFAULT = setOf(InputAction.RESET_TRIP1, InputAction.RESET_TRIP2)

internal fun Preferences.needsGestureDefaultsMigration(): Boolean =
    (this[SettingsKeys.gestureDefaultsVersion] ?: 0) < 1

/**
 * One-time switch to the v2 gesture defaults (tap = reset Trip 1, long press = reset Trip 2).
 * Only replaces the screen gestures when they still hold the old v1 defaults, so a user's own
 * choice is kept.
 */
internal fun MutablePreferences.migrateGestureDefaults() {
    if (!needsGestureDefaultsMigration()) return
    val tap = parseActions(this[SettingsKeys.tapActions], OLD_TAP_DEFAULT)
    val long = parseActions(this[SettingsKeys.longPressActions], OLD_LONG_PRESS_DEFAULT)
    if (tap == OLD_TAP_DEFAULT && long == OLD_LONG_PRESS_DEFAULT) {
        val defaults = Settings()
        this[SettingsKeys.tapActions] = encodeActions(defaults.tapActions)
        this[SettingsKeys.longPressActions] = encodeActions(defaults.longPressActions)
    }
    this[SettingsKeys.gestureDefaultsVersion] = 1
}

private object GestureDefaultsMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = currentData.needsGestureDefaultsMigration()
    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply { migrateGestureDefaults() }
    override suspend fun cleanUp() = Unit
}

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsDataStore

    /** Settings; an unreadable store (IOException) yields defaults instead of failing the collector. */
    val settings: Flow<Settings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toSettings() }

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs -> prefs.writeSettings(transform(prefs.toSettings())) }
    }
}
