# On-device acceptance

Install the debug build (`adb install -r app\build\outputs\apk\debug\app-debug.apk`), walk every item on the
phone and fill in the Result column (pass / fail + a short note). Items 1–12 come from the plan's Task 14;
items 13–20 were added after the final branch review.

| Device | Android version | Build (commit) | Date | Tester |
|---|---|---|---|---|
| | | | | |

## Checklist

| # | Check | Done | Result |
|---|---|---|---|
| 1 | The permission flow grants precise location, and the status bar disappears once there is a fix. | [ ] | |
| 2 | Parked for 5 min: trips change by ≤ 0.02 km. | [ ] | |
| 3 | A known 1.00 km stretch reads 1.00 ± 0.02 km. | [ ] | |
| 4 | +/− taps change both trips by 0.01; holding accelerates. | [ ] | |
| 5 | Reverse counts down; pause freezes. | [ ] | |
| 6 | Edit sets the distance (with a comma), and the average speed field changes Avg. | [ ] | |
| 7 | Tap on the screen resets Trip 1, long-press resets Trip 2; volume-up resets Trip 1; the media volume is unchanged. | [ ] | |
| 8 | Rally clock set to +30 s shows correctly; Reset returns it to device time. | [ ] | |
| 9 | Liaison: Last TC 23:59:30 with 1 m allowed → Next TC 00:00:30, and the countdown is correct (test by setting the rally offset). | [ ] | |
| 10 | Calibrate by driving over 1 km, then Apply; the drawer shows the factor. | [ ] | |
| 11 | With background GPS on, the screen locked for 2 min while driving keeps counting the distance. | [ ] | |
| 12 | Swipe the app away mid-trip and reopen: the trips continue from their saved values, with reversed/paused preserved. | [ ] | |
| 13 | Background GPS starts after a cold launch (notification "Background GPS is active" appears with background GPS on). | [ ] | |
| 14 | Background GPS recovers after the process is killed with the screen off (e.g. `adb shell am kill io.github.jlieuw.tripmeter` while locked, or killed by the system): on unlocking/reopening, the service and distance counting resume. | [ ] | |
| 15 | Volume-down long-press runs its configured actions (delivered while the app is in front; media volume unchanged). | [ ] | |
| 16 | Landscape: a display cutout (notch / punch-hole) does not cover any digits, in both landscape orientations. | [ ] | |
| 17 | Tunnel / GPS gap: while fixes stop, the speed panel drops to 0 within ~3 s, the status shows the lost fix, and distance resumes sensibly once fixes return (no jump). | [ ] | |
| 18 | Rotation in every mode (Tripmeter, Average speed, Liaison) keeps trips, mode and open sheets; no flash of default settings. | [ ] | |
| 19 | Rotation mid-calibration (calibrate by driving) keeps the running measurement. | [ ] | |
| 20 | No white flash when launching the app at night (dark window background). | [ ] | |
