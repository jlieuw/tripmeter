# On-device acceptance

Install the debug build (`adb install -r app\build\outputs\apk\debug\app-debug.apk`), walk every item on the
phone and fill in the Result column (pass / fail + a short note). Items 1–12 come from the original plan;
items 13–20 were added after the final branch review; items 21–31 cover changes made after device tests; items 32–43 cover the Constructie page; items 44–47 are small changes after the third run; items 48–53 cover saved constructions.

| Device | Android version | Build (commit) | Date | Tester |
|---|---|---|---|---|
| | | 0940d11 (first push) | 2026-11-25 | Joeri (first run) |
| | | e47ab58 | 2026-11-26 | Joeri (second run) |
| | | 95e8cc1 | 2026-11-28 | Joeri (third run) |
| | | 3873504 | 2026-11-28 | Joeri (fourth run) |
| | | | 2026-12-03 | Joeri (fifth run) |
| | | | 2026-12-03 | Joeri (sixth run, theme) |

## Still to test

| # | Check | Done | Result |
|---|---|---|---|
| 3 | A known 1.00 km stretch reads 1.00 ± 0.02 km. | [ ] | |
| 9 | Liaison: Last TC 23:59:30 with 1 m allowed → Next TC 00:00:30, and the countdown is correct (test by setting the rally offset). | [ ] | |
| 10 | Calibrate by driving over 1 km, then Apply; the drawer shows the factor. | [ ] | |
| 11 | With background GPS on, the screen locked for 2 min while driving keeps counting the distance. | [ ] | |
| 12 | Swipe the app away mid-trip and reopen: the trips continue from their saved values, with reversed/paused preserved. | [ ] | |
| 13 | Background GPS starts after a cold launch (notification "Background GPS is active" appears with background GPS on). | [ ] | |
| 14 | Background GPS recovers after the process is killed with the screen off (e.g. `adb shell am kill io.github.jlieuw.tripmeter` while locked, or killed by the system): on unlocking/reopening, the service and distance counting resume. | [ ] | |
| 17 | Tunnel / GPS gap: while fixes stop, the speed panel drops to 0 within ~3 s, the status shows the lost fix, and distance resumes sensibly once fixes return (no jump). | [ ] | |
| 19 | Rotation mid-calibration (calibrate by driving) keeps the running measurement. | [ ] | |
| 20 | No white flash when launching the app at night (dark window background). | [ ] | |
| 22 | Standing-still filter (Settings → "Ignore GPS drift when standing still", on): reset Trip 2 while parked; for 5 min the trip stays 0.00 and Avg stays 0.0, and Speed shows 0. | [ ] | First run (before the filter): Avg jumped to ~4 km/h after a reset while parked, then decayed to 0.2–0.3. |
| 23 | Standing-still filter, stop-and-go: drive, stop for 1–2 min, drive on; the trip neither jumps nor loses distance compared with a known distance. | [ ] | |
| 24 | Standing-still filter off: the setting switches back to the baseline behaviour (parked drift reappears in poor GPS). | [ ] | |
| 33 | Schaal: place start and end on a scale bar, enter e.g. 500 m (and once in km); the message shows "100 px = …"; a known distance on the map measures correctly (±2%). | [ ] | |
| 38 | Two scales (e.g. two maps in one image): a path switched to the second scale in its options shows "… wordt nu gemeten met …" and its length changes accordingly; a sixth scale is refused. | [ ] | |
| 44 | Settings › Locatie: "Android-locatiebeheer forceren" shows a small explanation underneath. | [ ] | |
| 48 | ⋮ › Opslaan…: the name is suggested and selected (typing replaces it); after OK the top bar shows the name and the message says changes are saved automatically. | [ ] | |
| 49 | Autosave: draw, edit, delete a path or add a scale in a saved constructie, close the app completely (swipe it away), reopen it from Opgeslagen constructies: everything is there, including the last change. | [ ] | |
| 53 | Opening a new image after working in a saved constructie starts empty and unsaved; the saved one is unchanged in the overview. A camera photo that was saved still opens after taking new photos. | [ ] | |
| 57 | Kompas (side menu): before driving the heading shows "–" with "Rijd om de koers te bepalen"; after driving above 10 km/h it shows a three-digit heading that matches the road direction on a map (within a few degrees). | [ ] | |
| 58 | Slowing down and stopping at a junction keeps the approach heading; the number does not wander while standing; it updates again after driving off. Works the same with the phone in the hand as in the mount. | [ ] | |
| 59 | Roos: N/O/Z/W turn with the heading, the accent mark is at the top; Straal A / B show rays 1–8 as in SRA-I, each with its heading; after turning into a ray the big number matches that ray's heading. The choice is remembered. | [ ] | |
| 60 | IJken on the Kernkampweg towards Kwattaweg: Start/Stop collects samples, shows mean and spread; Opslaan makes the heading read 16° there; "Geijkt +x.x°" shows under the dial; IJking wissen returns to "Niet geijkt". | [ ] | |
| 64 | Target Android 16 (SDK 36): on an Android 15/16 phone the app name is "SARK Tripmeter"; top bar and bottom toolbar are not under the status/navigation bars; back gesture leaves sheets and pages as before; rotation still works; Constructie export lands in Pictures/SARK Tripmeter. | [ ] | |
| 65 | Analytics (DebugView: `adb shell setprop debug.firebase.analytics.app io.github.jlieuw.tripmeter`): switching modes shows mode_* screen_views; opening Trips/Constructie/Instellingen shows their screens; a screen tap reset shows trip_action (reset_trip1, screen_tap). Turning off Instellingen › Privacy › Anoniem gebruik delen stops all events; it stays off after a restart. | [ ] | |
| 67 | Achtergrond-GPS off, a trip running: leave the app (home) for 30 min with the phone still; Settings › Battery shows (almost) no background use for SARK Tripmeter, and the location indicator in the status bar goes off when the app leaves the screen. | [ ] | |
| 71 | Rotating the phone with Achtergrond-GPS off does not interrupt the trip counting. | [ ] | |
| 75 | Quick double tap on back: open Constructie, tap ← and straight away ☰ (same spot); the main page shows with the side menu, never an empty black/white screen. Same for Trips and Instellingen, and for tapping a saved constructie twice quickly. | [ ] | |

## Passed

| # | Check | Done | Result |
|---|---|---|---|
| 1 | The permission flow grants precise location, and the status bar disappears once there is a fix. | [x] | Pass (first run) |
| 2 | Parked for 5 min: trips change by ≤ 0.02 km. | [x] | Pass (first run) |
| 4 | +/− taps change both trips by 0.01; holding accelerates. | [x] | Pass (first run) |
| 5 | Reverse counts down; pause freezes. | [x] | Pass (second run) |
| 6 | Edit sets the distance (with a comma), and the average speed field changes Avg. | [x] | Pass (first run) |
| 7 | Tap on the screen resets Trip 1, long-press resets Trip 2; volume-up resets Trip 1; the media volume is unchanged. | [x] | Pass (second run, new gestures) |
| 8 | Rally clock set to +30 s shows correctly; Reset returns it to device time. | [x] | Pass (first run) |
| 15 | Volume-down long-press runs its configured actions (delivered while the app is in front; media volume unchanged). | [x] | Pass (third run) |
| 16 | Portrait: the trip toolbar sits fully above the system back/home/menu buttons. Landscape: a display cutout does not cover any digits. | [x] | Pass (second run; first run had the toolbar covered) |
| 18 | Rotation in every mode (Tripmeter, Average speed, Liaison) keeps trips, mode and open sheets; no flash of default settings. | [x] | Pass (second run) |
| 21 | Edit sheet: the Distance field opens the numeric keypad (not the full keyboard). | [x] | Pass (second run). The keypad has no minus key, so negative distances cannot be typed — accepted by the owner. |
| 25 | Liaison recommended average ("Rec. avg"): about 40 km/h for 30 km in 45 min at Trip 2 = 0; changes with progress; Clear removes it; bottom row labels/units on one line. | [x] | Pass (second run) |
| 26 | Schedule (secret TCs): ON TIME / N EARLY / N LATE by clock minute, exact deviation underneath; Ideal dist panel shows the value and opens Time Controls. | [x] | Pass (second run) |
| 27 | Time wheels wrap around: in the Rally Time, Last TC and Allowed Time pickers, scrolling past 59 continues at 00, 01 (and back from 00 to 59); hours wrap 23 → 0; the selected value is the one in the middle row. | [x] | Pass (third run) |
| 28 | Whole app is in Dutch: main screens, side menu, Trips page, Settings, calibration, Time Controls and Rally Time sheets, GPS status bar, background-GPS notification. Only "Reverse" is English. | [x] | Pass (third run) |
| 29 | Trips page (side menu → Trips): unit Standaard / km / mi, Start/Stop, and set distance (with a comma) plus optional average work for both trips; the toolbar shows only Reverse · − · Pauze · +. | [x] | Pass (third run) |
| 30 | No boxes: values readable at a glance with thin lines between them in Tripmeter, Gemiddelde snelheid and Liaison, portrait and landscape; "10 VROEG" is as large as "OP TIJD"; long labels (Tijd tot eindpunt, Ideale afstand) shorten with "…" while the unit stays visible. | [x] | Pass (third run) |
| 31 | Night use: the separator lines are visible but not distracting. | [x] | Pass (third run) |
| 32 | Constructie (side menu): open an image with Foto maken, Fotogalerij and Bestanden; a large photo opens without crashing; Passend maken fits it. | [x] | Pass (third run) |
| 34 | Tekenen › Punten: the magnifier shows where the point lands; releasing adds it; two fingers move/zoom without adding a point. | [x] | Pass (third run) |
| 35 | Tekenen › Vrije hand: tracing a winding road follows it closely; Ongedaan maken removes the whole stroke. | [x] | Pass (third run) |
| 36 | Bewerken: dragging a point moves it and updates the length; tap on a path selects it. | [x] | Pass (third run) |
| 37 | Three routes in different colours: the list ranks them, KORTSTE/LANGSTE badges and "+… m (+…%)" are right; hiding a path dims it and removes it from the map. | [x] | Pass (third run) |
| 39 | Delen: the shared PNG shows the routes, length labels and the legend; Opslaan in galerij puts it in Pictures/Rally Tripmeter. | [x] | Pass (third run) |
| 40 | Leaving the page and coming back, and rotating, keep the image and paths; volume keys do nothing on this page. | [x] | Pass (third run) |
| 41 | Alle paden wissen asks first and can be undone. | [x] | Pass (third run) |
| 42 | Undo button (↶, bottom-right of the map): while drawing, each tap removes the last point (Punten) or the last stroke (Vrije hand); tapping repeatedly keeps going back; it dims when there is nothing left to undo. | [x] | Pass (third run) |
| 43 | Swiping a path in the Paden list to either side deletes it; the snackbar's Ongedaan maken (or the ↶ button) brings it back in its place; scrolling the list does not delete paths. | [x] | Pass (third run) |
| 45 | Liaison: the ideal distance panel reads "Ideaal (km)" (or mi) in full, portrait and landscape; "Ideaal" when not set. | [x] | Pass (fourth run) |
| 46 | Long-pressing the screen (reset Trip 2) gives a short vibration; no vibration when no long-press action is set. | [x] | Pass (fourth run) |
| 47 | Rally clock is centred in the top bar, larger than before, the bar is not taller; the digits do not jitter as seconds change; tapping it still opens Rallytijd. | [x] | Pass (fourth run) |
| 50 | Opgeslagen constructies: newest first, each with a picture of the map and routes, name, date and time, number of paths and the shortest; reachable from ⋮ and from the empty Constructie page. | [x] | Pass (fifth run) |
| 51 | Opening a saved constructie shows it fitted, in Verplaatsen (tapping adds no points), with the right lengths and scales; switching to Tekenen and drawing continues it. | [x] | Pass (fifth run) |
| 52 | Swiping a saved constructie away deletes it; Ongedaan maken brings it back; deleting the open one keeps it on screen with the title back to "Constructie". | [x] | Pass (fifth run) |
| 54 | Rallytijd: set official time (hour/minute wheels) and equipe 10: the clock shows official time − 10 min, with the seconds equal to the phone's clock, even after waiting on the wheels. | [x] | Pass (fifth run) |
| 55 | Deviation: + twice → clock goes back 2 minutes and "+2" shows beside the clock; − back to 0 hides it. Opening the sheet across a minute change and only tapping +/− does not move the clock otherwise. Reset clears official offset, equipe and deviation. | [x] | Pass (fifth run) |
| 56 | Beginpunt picker has hour and minute only; Rijtijd has hours and minutes only; Eindpunt shows HH:MM. Equipe, deviation and the clock survive an app restart. | [x] | Pass (fifth run) |
| 61 | The side menu lists Gemiddelde snelheid, Liaison and Kompas (no Tripmeter); after updating from a version that was in Tripmeter, the app opens in Gemiddelde snelheid. The Trips page is still there. | [x] | Pass (fifth run) |
| 62 | The side menu shows "Versie …" at the bottom (e.g. "Versie 0.5.0 (abc1234)" on a tagged build); tapping it copies the text; a newer build installs over an older one without uninstalling. | [x] | Pass (fifth run) |
| 63 | The launcher and app list show the SARK logo on a dark background, not cut off, with round and square icon shapes; with themed icons on (Android 13+) it shows the white lettering in the theme colour. | [x] | Pass (fifth run) |
| 66 | Kompas Straal A/B: every ray shows its number with its heading underneath; the side rays (A3/A7, B2/B3/B6/B7) no longer run together with the heading. Constructie: two routes ending at the same point show both length labels, stacked, not on top of each other. | [x] | Pass (fifth run) |
| 68 | Achtergrond-GPS on: the notification "Achtergrond-GPS is actief" shows only while a trip is running; stopping or pausing both trips removes it; starting one brings it back. | [x] | Pass (fifth run) |
| 69 | Notification "Stop": tapping it removes the notification and GPS (location indicator off); opening the app starts background GPS again. | [x] | Pass (fifth run) |
| 70 | Standstill: Achtergrond-GPS on, a trip running, screen locked and the phone left on a table: after about 10 min the notification changes to "Achtergrond-GPS gestopt" and GPS is off; opening the app removes that notice and starts background GPS again. Driving with the screen locked for over 10 min keeps measuring. | [x] | Pass (fifth run) |
| 72 | Side menu › Thema shows Auto / Licht / Donker; a fresh install (and an update) starts on Auto. Auto follows the phone's dark mode (switch it in quick settings: the app changes with it); Licht and Donker stay put whatever the phone uses, also after a restart. | [x] | Pass (sixth run) |
| 73 | Licht: every page is readable with dark text on a light background: all three modes (Kompas dial included), Trips, Instellingen, Constructie (list, dialogs; the marks on the map look as in Donker), Kalibreren door rijden (GPS chip), the clock and time sheets, and the GPS message bar. Status and navigation bar icons are dark. | [x] | Pass (sixth run) |
| 74 | No flash at launch: Donker with the phone in light mode, and Auto with the phone in dark mode, both open on black (Android 12+: the splash screen too); Licht with the phone in dark mode opens on white. | [x] | Pass (sixth run) |

## iOS (milestone 1: Average speed)

Build the app from `ios/Tripmeter.xcodeproj` onto an iPhone and an iPad, walk every item and fill in the Result column.
Items are numbered I1, I2, ... to keep them apart from the Android items.

| Device | iOS version | Build (commit) | Date | Tester |
|---|---|---|---|---|
| | | | | |

| # | Check | Done | Result |
|---|---|---|---|
| I1 | The app installs and asks for location: either the system prompt appears at launch (location updates start before permission is decided) or after tapping "Toestaan" in the app. Both orders pass; note which happened. | [ ] | |
| I2 | After tapping "Toestaan" and allowing location in the system prompt, the trips start counting without leaving the app. | [ ] | |
| I3 | Driving: Trip 1, Trip 2, speed and average speed move. | [ ] | |
| I4 | A known 1.00 km stretch reads 1.00 ± 0.02 km. | [ ] | |
| I5 | Toolbar Reverse / Pauze / − / +: reverse counts down, pause freezes; holding − or + repeats and accelerates; a tap never also fires a hold step; sliding the finger off the button, or leaving the app, stops the repeating. | [ ] | |
| I6 | A quick −/+ tap changes the trip by exactly 0.01. | [ ] | |
| I7 | Tap on the screen resets Trip 1; long-press resets Trip 2 with a short buzz. Trip 1 stays unchanged after a long press. | [ ] | |
| I8 | Swipe the app away mid-trip and reopen: the trips continue from their saved values, with reversed/paused preserved. | [ ] | |
| I9 | Lock the phone for 2 min mid-trip: elapsed time and average speed include the locked time; on unlock the trips add the straight-line distance between where it was locked and where it was unlocked (no background GPS yet). | [ ] | |
| I10 | Deny location, reduce precision (Precise Location off) or turn Location Services off in Settings: the status bar shows the right message on return and its button leads to the relevant setting. | [ ] | |
| I11 | The screen stays on while the app is in front. | [ ] | |
| I12 | iPad: portrait and landscape layouts show all values without clipping. | [ ] | |
