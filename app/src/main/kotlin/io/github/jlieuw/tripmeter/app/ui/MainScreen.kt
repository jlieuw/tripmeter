package io.github.jlieuw.tripmeter.app.ui

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsScreen
import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.sp
import io.github.jlieuw.tripmeter.app.BuildConfig
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import io.github.jlieuw.tripmeter.app.input.InputActions
import io.github.jlieuw.tripmeter.app.ui.controls.TripToolbar
import android.hardware.GeomagneticField
import io.github.jlieuw.tripmeter.app.data.InputAction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.toKotlinLocalTime
import io.github.jlieuw.tripmeter.app.ui.time.RallyClockSheet
import io.github.jlieuw.tripmeter.app.ui.time.TimeControlsSheet
import io.github.jlieuw.tripmeter.app.ui.time.withAllowedSeconds
import io.github.jlieuw.tripmeter.app.ui.time.withIdealDistanceM
import io.github.jlieuw.tripmeter.app.ui.time.withLastTc
import io.github.jlieuw.tripmeter.engine.RallyClock
import kotlinx.coroutines.launch
import io.github.jlieuw.tripmeter.app.TripId
import io.github.jlieuw.tripmeter.app.TripmeterApp
import io.github.jlieuw.tripmeter.app.data.Mode
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.app.data.CompassOverlay
import io.github.jlieuw.tripmeter.app.ui.calibration.CompassCalibrationSheet
import io.github.jlieuw.tripmeter.app.ui.calibration.compassOffsetText
import io.github.jlieuw.tripmeter.app.ui.modes.AverageSpeedMode
import io.github.jlieuw.tripmeter.app.ui.modes.CompassMode
import io.github.jlieuw.tripmeter.engine.Compass
import io.github.jlieuw.tripmeter.app.ui.modes.LiaisonMode
import io.github.jlieuw.tripmeter.app.ui.modes.LiaisonUi
import io.github.jlieuw.tripmeter.app.ui.modes.TripUi
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.Liaison
import io.github.jlieuw.tripmeter.engine.LocationStatus
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import io.github.jlieuw.tripmeter.app.data.ThemeMode


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onOpenSettings: () -> Unit,
    onOpenTrips: () -> Unit,
    onOpenConstruction: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as TripmeterApp
    val settings by app.settingsState.collectAsState()
    val status by app.repo.locationStatus.collectAsState()
    val rallyNow by rememberRallyNow(RallyClock.ipt0Offset(settings.rallyOffsetMs.milliseconds, settings.equipe, settings.deviationMinutes))
    val actions = rememberLocationActions()
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val haptics = LocalHapticFeedback.current
    var showClock by rememberSaveable { mutableStateOf(false) }
    var showTimeControls by rememberSaveable { mutableStateOf(false) }
    var showCompassCalibration by rememberSaveable { mutableStateOf(false) }
    // Each mode counts as a screen; re-reported when coming back from another page.
    LaunchedEffect(settings.lastMode) {
        Analytics.screen(
            when (settings.lastMode) {
                Mode.AVERAGE_SPEED -> AnalyticsScreen.MODE_AVERAGE_SPEED
                Mode.LIAISON -> AnalyticsScreen.MODE_LIAISON
                Mode.COMPASS -> AnalyticsScreen.MODE_COMPASS
            },
        )
    }

    // First launch: ask for location permission once automatically.
    var autoAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(status) {
        if (status == LocationStatus.NOT_ASKED && !autoAsked) {
            autoAsked = true
            actions.allow()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Text(stringResource(R.string.app_name), Modifier.padding(16.dp))
                HorizontalDivider()
                listOf(
                    Mode.AVERAGE_SPEED to stringResource(R.string.mode_average_speed),
                    Mode.LIAISON to stringResource(R.string.mode_liaison),
                    Mode.COMPASS to stringResource(R.string.mode_compass),
                ).forEach { (mode, title) ->
                    NavigationDrawerItem(
                        label = { Text(title) },
                        selected = settings.lastMode == mode,
                        onClick = {
                            scope.launch {
                                app.settings.update { it.copy(lastMode = mode) }
                                drawerState.close()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.trips)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenTrips()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.construction)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenConstruction()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.settings)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                if (settings.calibrationFactor != 1.0) {
                    Text(
                        stringResource(R.string.calibration_factor_value, Format.factor(settings.calibrationFactor)),
                        Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                        color = io.github.jlieuw.tripmeter.app.ui.theme.LabelColor,
                    )
                }
                Spacer(Modifier.weight(1f))
                ThemeChoice(settings.themeMode) { mode ->
                    Analytics.event(AnalyticsEvent.THEME_CHANGED, "mode" to mode.name.lowercase())
                    scope.launch { app.settings.update { it.copy(themeMode = mode) } }
                }
                VersionLine()
            }
        },
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        // As large as the bar allows. Sized in dp, not sp, so a large system font
                        // cannot make it taller than the bar; tabular digits keep it from jittering.
                        val size = with(LocalDensity.current) { CLOCK_HEIGHT.toSp() }
                        Row(Modifier.clickable { showClock = true }, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                Format.clock(rallyNow.time),
                                style = TextStyle(
                                    fontSize = size,
                                    lineHeight = size,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                            // Carried deviation beside the clock, e.g. "+1" = running 1 minute late.
                            if (settings.deviationMinutes != 0) {
                                Text(
                                    Format.deviationMinutes(settings.deviationMinutes),
                                    modifier = Modifier.padding(start = 8.dp),
                                    style = TextStyle(fontSize = size * 0.6f, lineHeight = size * 0.6f, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Text("☰") // trigram for heaven: hamburger glyph, avoids an icons dependency
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            bottomBar = {
                Column(
                    Modifier.windowInsetsPadding(
                        WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    ),
                ) {
                    if (settings.showTripToolbar) {
                        TripToolbar(app.repo, settings)
                    }
                    bottomBar()
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                StatusBar(status, actions.enable, actions.allow, actions.resolve)
                Box(
                    Modifier.weight(1f).fillMaxSize().pointerInput(settings) {
                        detectTapGestures(
                            onTap = { InputActions.execute(settings.tapActions, app.repo, settings, "screen_tap") },
                            onLongPress = {
                                // A short buzz confirms the long press did something (by default: reset Trip 2).
                                if (settings.longPressActions.isNotEmpty()) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                InputActions.execute(settings.longPressActions, app.repo, settings, "screen_long_press")
                            },
                        )
                    },
                ) {
                    ModeContent(
                        app, settings, rallyNow,
                        onOpenTimeControls = { showTimeControls = true },
                        onOpenCompassCalibration = { showCompassCalibration = true },
                        onCompassOverlay = { o -> Analytics.event(AnalyticsEvent.COMPASS_OVERLAY, "overlay" to o.name.lowercase()); scope.launch { app.settings.update { it.copy(compassOverlay = o) } } },
                    )
                }
            }
        }
        if (showClock) {
            RallyClockSheet(
                officialNow = LocalDateTime.now().plus(java.time.Duration.ofMillis(settings.rallyOffsetMs)),
                equipe = settings.equipe,
                deviationMinutes = settings.deviationMinutes,
                onApply = { official, equipe, deviation ->
                    if (official != null) Analytics.event(AnalyticsEvent.RALLY_CLOCK_SET)
                    if (equipe != settings.equipe) Analytics.event(AnalyticsEvent.EQUIPE_CHANGED)
                    if (deviation != settings.deviationMinutes) {
                        Analytics.event(AnalyticsEvent.DEVIATION_CHANGED, "direction" to if (deviation > settings.deviationMinutes) "plus" else "minus")
                    }
                    val offset = official?.let { RallyClock.minuteOffsetFor(it.toKotlinLocalTime(), deviceNow()).inWholeMilliseconds }
                    scope.launch {
                        app.settings.update {
                            it.copy(rallyOffsetMs = offset ?: it.rallyOffsetMs, equipe = equipe, deviationMinutes = deviation)
                        }
                    }
                },
                onReset = { scope.launch { app.settings.update { it.copy(rallyOffsetMs = 0, equipe = 0, deviationMinutes = 0) } } },
                onDismiss = { showClock = false },
            )
        }
        if (showCompassCalibration) {
            CompassCalibrationSheet(
                courseSamples = app.repo.courseSamples,
                currentOffsetDeg = settings.compassOffsetDeg,
                onSave = { off -> Analytics.event(AnalyticsEvent.COMPASS_CALIBRATION, "result" to "saved"); scope.launch { app.settings.update { it.copy(compassOffsetDeg = off) } } },
                onClear = { Analytics.event(AnalyticsEvent.COMPASS_CALIBRATION, "result" to "cleared"); scope.launch { app.settings.update { it.copy(compassOffsetDeg = null) } } },
                onDismiss = { showCompassCalibration = false },
            )
        }
        if (showTimeControls) {
            TimeControlsSheet(
                state = settings.liaison,
                rallyNow = rallyNow,
                idealUnit = settings.effectiveTrip2Unit,
                onSetLastTc = { picked -> Analytics.event(AnalyticsEvent.TIME_CONTROLS_SET, "field" to "begin"); scope.launch { app.settings.update { it.copy(liaison = it.liaison.withLastTc(picked, rallyNow)) } } },
                onSetAllowed = { d -> Analytics.event(AnalyticsEvent.TIME_CONTROLS_SET, "field" to "rijtijd"); scope.launch { app.settings.update { it.copy(liaison = it.liaison.withAllowedSeconds(d.inWholeSeconds)) } } },
                onSetIdealDistance = { m -> Analytics.event(AnalyticsEvent.TIME_CONTROLS_SET, "field" to if (m == null) "ideal_cleared" else "ideal"); scope.launch { app.settings.update { it.copy(liaison = it.liaison.withIdealDistanceM(m)) } } },
                onDismiss = { showTimeControls = false },
            )
        }
    }
}

/** Height of the rally clock digits in the 64 dp top bar. */
private val CLOCK_HEIGHT = 44.dp

/** Reads the repository on a 100 ms tick and renders the current mode. */
@Composable
private fun ModeContent(
    app: TripmeterApp,
    settings: Settings,
    rallyNow: kotlinx.datetime.LocalDateTime,
    onOpenTimeControls: () -> Unit,
    onOpenCompassCalibration: () -> Unit,
    onCompassOverlay: (CompassOverlay) -> Unit,
) {
    val repo = app.repo
    val tick by rememberTick(100)
    val trips by repo.trips.collectAsState()
    @Suppress("UNUSED_EXPRESSION") tick // recompose on every tick
    val reading = repo.reading()
    val notSet = stringResource(R.string.tap_to_set)
    val tripLabels = mapOf(TripId.TRIP1 to stringResource(R.string.trip_1), TripId.TRIP2 to stringResource(R.string.trip_2))
    val hintLong = stringResource(R.string.hint_long_press_reset)
    val hintTap = stringResource(R.string.hint_tap_reset)

    fun tripUi(id: TripId): TripUi {
        val t = trips.getValue(id)
        val unit = if (id == TripId.TRIP1) settings.effectiveTrip1Unit else settings.effectiveTrip2Unit
        return TripUi(
            label = tripLabels.getValue(id),
            value = Format.trip(t.distanceAt(reading), unit),
            unit = unit.label,
            paused = t.config.paused,
            reversed = t.config.reversed,
            hint = resetHint(id, settings, hintLong, hintTap),
            stopped = t.data?.stopped == true,
        )
    }

    val trip1 = tripUi(TripId.TRIP1)
    val trip2 = tripUi(TripId.TRIP2)
    val speed = Format.speed(repo.speedMps(), settings.speedUnit, settings.extraSpeedDecimal)
    val avg = Format.speed(trips.getValue(TripId.TRIP2).averageSpeedMpsAt(reading), settings.speedUnit, settings.extraSpeedDecimal)
    val speedUnit = settings.speedUnit.label

    when (settings.lastMode) {
        Mode.AVERAGE_SPEED -> AverageSpeedMode(trip1, trip2, avg, speed, speedUnit)
        Mode.LIAISON -> {
            val last = Liaison.lastTc(settings.liaison)
            val next = Liaison.nextTc(settings.liaison)
            val t2 = trips.getValue(TripId.TRIP2).distanceAt(reading)
            val sch = Liaison.schedule(settings.liaison, t2, rallyNow)
            val ui = LiaisonUi(
                lastTc = last?.let { Format.tcTime(it.time) } ?: notSet,
                allowed = settings.liaison.allowedSeconds?.let { Format.allowedTime(it.seconds) } ?: notSet,
                nextTc = next?.let { Format.tcTime(it.time) } ?: notSet,
                countdown = next?.let { Format.countdown(Liaison.secondsToTc(it, rallyNow)) } ?: notSet,
                countdownSet = next != null,
                recommended = Liaison.requiredSpeedMps(
                    settings.liaison.idealDistanceM,
                    t2,
                    next?.let { Liaison.secondsToTc(it, rallyNow) },
                )?.let { Format.speed(it, settings.speedUnit, settings.extraSpeedDecimal) } ?: "–",
                idealDistance = settings.liaison.idealDistanceM?.let { Format.trip(it, settings.effectiveTrip2Unit) } ?: "–",
                idealDistanceUnit = settings.liaison.idealDistanceM?.let { settings.effectiveTrip2Unit.label },
                schedule = sch?.let { Format.scheduleStatus(it.penaltyMinutes) } ?: "–",
                scheduleDetail = sch?.let { Format.scheduleDeviation(it.deviationSeconds) } ?: "",
                scheduleOff = (sch?.penaltyMinutes ?: 0L) != 0L,
            )
            LiaisonMode(ui, trip1, trip2, avg, speed, speedUnit, onOpenTimeControls)
        }
        Mode.COMPASS -> {
            val trueHeading by repo.heading.collectAsState()
            val fix by repo.lastFix.collectAsState()
            val magnetic = trueHeading?.let { h ->
                val declination = fix?.let {
                    GeomagneticField(it.latitude.toFloat(), it.longitude.toFloat(), it.altitude.toFloat(), System.currentTimeMillis()).declination.toDouble()
                } ?: 0.0
                Compass.magnetic(h, declination, settings.compassOffsetDeg)
            }
            val calibrationText = settings.compassOffsetDeg?.let { stringResource(R.string.compass_calibrated_short, compassOffsetText(it)) }
                ?: stringResource(R.string.compass_not_calibrated_short)
            CompassMode(trip1, trip2, magnetic, settings.compassOverlay, calibrationText, onCompassOverlay, onOpenCompassCalibration)
        }
    }
}

private fun resetHint(id: TripId, s: Settings, longText: String, tapText: String): String? {
    val reset = if (id == TripId.TRIP1) InputAction.RESET_TRIP1 else InputAction.RESET_TRIP2
    return when {
        reset in s.longPressActions -> longText
        reset in s.tapActions -> tapText
        else -> null
    }
}

/** "Versie 0.5.0 (3078bce)" from the git-derived build version; tap to copy it. */
internal fun versionText(versionName: String, commit: String): String =
    if ("(" in versionName || commit == "unknown") versionName else "$versionName ($commit)"

@Composable
private fun VersionLine() {
    val context = LocalContext.current
    val text = stringResource(R.string.version, versionText(BuildConfig.VERSION_NAME, BuildConfig.GIT_COMMIT))
    val copied = stringResource(R.string.version_copied)
    Text(
        text,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(text, text))
                // Android 13+ shows its own confirmation when something is copied.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
            }
            .padding(horizontal = 28.dp, vertical = 16.dp),
        color = io.github.jlieuw.tripmeter.app.ui.theme.LabelColor,
        fontSize = 13.sp,
    )
}

/** Thema [ Auto | Licht | Donker ] in the drawer; Auto follows the system dark-mode setting. */
@Composable
private fun ThemeChoice(current: ThemeMode, onChoose: (ThemeMode) -> Unit) {
    val options = listOf(
        ThemeMode.AUTO to stringResource(R.string.theme_auto),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark),
    )
    Column(Modifier.padding(horizontal = 28.dp, vertical = 8.dp)) {
        Text(
            stringResource(R.string.theme),
            color = io.github.jlieuw.tripmeter.app.ui.theme.LabelColor,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (mode, label) ->
                SegmentedButton(
                    selected = current == mode,
                    onClick = { if (mode != current) onChoose(mode) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(label, maxLines = 1) }
            }
        }
    }
}
