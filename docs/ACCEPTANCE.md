# On-device acceptance

Install the debug build (`adb install -r app\build\outputs\apk\debug\app-debug.apk`), walk every item on the
phone and fill in the Result column (pass / fail + a short note). Items 1–12 come from the original plan;
items 13–20 were added after the final branch review; items 21–26 cover changes made after the first
device test.

| Device | Android version | Build (commit) | Date | Tester |
|---|---|---|---|---|
| | | 0940d11 (first push) | 2026-11-25 | Joeri (first run) |

## Still to test

| # | Check | Done | Result |
|---|---|---|---|
| 3 | A known 1.00 km stretch reads 1.00 ± 0.02 km. | [ ] | |
| 5 | Reverse counts down; pause freezes. | [ ] | |
| 7 | **Retest (gestures changed):** tap on the screen resets Trip 1, long-press resets Trip 2; volume-up resets Trip 1; the media volume is unchanged. | [ ] | |
| 9 | Liaison: Last TC 23:59:30 with 1 m allowed → Next TC 00:00:30, and the countdown is correct (test by setting the rally offset). | [ ] | |
| 10 | Calibrate by driving over 1 km, then Apply; the drawer shows the factor. | [ ] | |
| 11 | With background GPS on, the screen locked for 2 min while driving keeps counting the distance. | [ ] | |
| 12 | Swipe the app away mid-trip and reopen: the trips continue from their saved values, with reversed/paused preserved. | [ ] | |
| 13 | Background GPS starts after a cold launch (notification "Background GPS is active" appears with background GPS on). | [ ] | |
| 14 | Background GPS recovers after the process is killed with the screen off (e.g. `adb shell am kill io.github.jlieuw.tripmeter` while locked, or killed by the system): on unlocking/reopening, the service and distance counting resume. | [ ] | |
| 15 | Volume-down long-press runs its configured actions (delivered while the app is in front; media volume unchanged). | [ ] | |
| 16 | **Retest (fixed after first run):** portrait — the trip toolbar (Reverse, −, Pause, +, Setup, Edit) sits fully above the system back/home/menu buttons. Landscape — a display cutout (notch / punch-hole) does not cover any digits, in both landscape orientations. | [ ] | First run: in portrait the back/menu buttons covered Reverse, − and +. |
| 17 | Tunnel / GPS gap: while fixes stop, the speed panel drops to 0 within ~3 s, the status shows the lost fix, and distance resumes sensibly once fixes return (no jump). | [ ] | |
| 18 | Rotation in every mode (Tripmeter, Average speed, Liaison) keeps trips, mode and open sheets; no flash of default settings. | [ ] | |
| 19 | Rotation mid-calibration (calibrate by driving) keeps the running measurement. | [ ] | |
| 20 | No white flash when launching the app at night (dark window background). | [ ] | |
| 21 | Edit sheet: the Distance field opens the numeric keypad (not the full keyboard), and a negative value can still be entered (check the keypad has a minus key). | [ ] | First run: full keyboard appeared. |
| 22 | Standing-still filter (Settings → "Ignore GPS drift when standing still", on): reset Trip 2 while parked; for 5 min the trip stays 0.00 and Avg stays 0.0, and Speed shows 0. | [ ] | First run (before the filter): Avg jumped to ~4 km/h after a reset while parked, then decayed to 0.2–0.3. |
| 23 | Standing-still filter, stop-and-go: drive, stop for 1–2 min, drive on; the trip neither jumps nor loses distance compared with a known distance. | [ ] | |
| 24 | Standing-still filter off: the setting switches back to the baseline behaviour (parked drift reappears in poor GPS). | [ ] | |
| 25 | Liaison recommended average ("Rec. avg"): set Last TC = now, Allowed 45 m, Ideal distance 30 (km) with Trip 2 at 0 → about 40 km/h, rising slowly while parked (time runs, distance doesn't); driving faster than needed lowers it; Clear removes it ('–'). The three bottom panels (Average, Rec. avg, Speed) show their labels and units on one line in portrait and landscape. | [ ] | |
| 26 | Schedule (secret TCs): with Last TC = now, Allowed 45 m, Ideal 30 km, parked with Trip 2 = 0: shows ON TIME ("on schedule" counting into "late"), then "1 LATE" (accent colour, at least as large as "ON TIME") once the rally clock reaches the next minute; driving faster than 40 km/h turns it EARLY; when driving exactly on pace EARLY/LATE may flash for about a second around minute boundaries (expected); the Ideal dist panel shows 30.00 km and opens Time Controls when tapped. | [ ] | |

## Passed (first run)

| # | Check | Done | Result |
|---|---|---|---|
| 1 | The permission flow grants precise location, and the status bar disappears once there is a fix. | [x] | Pass |
| 2 | Parked for 5 min: trips change by ≤ 0.02 km. | [x] | Pass |
| 4 | +/− taps change both trips by 0.01; holding accelerates. | [x] | Pass |
| 6 | Edit sets the distance (with a comma), and the average speed field changes Avg. | [x] | Pass (keyboard issue → item 21) |
| 7 | Long-press on the screen resets both trips; volume-up resets Trip 1; the media volume is unchanged. (Old gesture defaults — retest under "Still to test".) | [x] | Pass on the old defaults |
| 8 | Rally clock set to +30 s shows correctly; Reset returns it to device time. | [x] | Pass |
