package io.github.jlieuw.tripmeter.app

/** Background GPS stops after this long without movement while the app is not on screen. */
internal const val STANDSTILL_STOP_MS = 10 * 60 * 1000L

/**
 * Whether the background GPS service should run: the setting is on, precise location is granted, a
 * trip is counting, and it has not been stopped (notification "Stop" or standstill) since the app
 * was last on screen.
 */
internal fun backgroundServiceWanted(
    settingOn: Boolean,
    fineGranted: Boolean,
    anyTripRunning: Boolean,
    suspended: Boolean,
): Boolean = settingOn && fineGranted && anyTripRunning && !suspended

/** GPS is requested while the app is on screen, or in the background only while the service runs. */
internal fun locationWanted(fineGranted: Boolean, visible: Boolean, serviceWanted: Boolean): Boolean =
    fineGranted && (visible || serviceWanted)

/** Background GPS is stopped after [STANDSTILL_STOP_MS] without movement, only while off screen. */
internal fun standstillStop(visible: Boolean, serviceWanted: Boolean, stillForMs: Long): Boolean =
    !visible && serviceWanted && stillForMs >= STANDSTILL_STOP_MS
