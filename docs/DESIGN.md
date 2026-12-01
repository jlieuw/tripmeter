# Design

## Purpose

A personal tripmeter for navigation rally driving, where accurate distance and speed matter most.
Phone GPS only, Dutch UI (texts in `app/src/main/res/values/strings.xml`; "Reverse" stays English),
dark theme, large tabular numbers readable at a glance. No panel boxes: values are separated by thin
lines only, like the original.

## Screens (modes)

- **Tripmeter:** Trip 1 and Trip 2 (stacked when tall, side by side when wide) above current speed (5:3).
- **Average speed:** as Tripmeter, with the bottom row [Average speed (Trip 2) | Speed].
- **Liaison:** [Beginpunt (Last TC) | Rijtijd (allowed) | Eindpunt (Next TC)], [Tijd tot eindpunt | Ideaal (km) | Schema],
  [Trip 1 | Trip 2],
  [Gemiddeld (Trip 2) | Advies (recommended average) | Snelheid]. Portrait: time controls above trips (3:4); landscape: side by side.

The app bar shows the rally clock, centred and as large as the bar allows (tap to set). The drawer switches modes, opens Settings, and
shows the calibration factor when it is not 1.0. The last mode is remembered. A status bar
explains GPS problems (searching, location off, permission denied, precise location needed,
poor signal, unavailable) with a button to fix them.

## Distance measurement (`engine/`)

- Timestamps are `SystemClock.elapsedRealtime()` at the moment a fix is processed.
- Fixes with reported accuracy worse than **50 m** are ignored.
- Distances use the haversine formula with Earth radius **6,371,000 m**.
- **Anchor/chord commit:** distance from the last anchor is committed once the straight chord is
  at least `max(accuracy, 15 m × min(Δt since anchor, 1 s))`. Between commits, a trail of
  intermediate points (≥ 1 m apart, halved above 5000 points) is kept. On commit, the chord plus
  the extra length of the curved path beyond the chord is added: only points that progress
  monotonically forward along the chord count, and only hops longer than a jitter tolerance of
  `max(1.5 × worst accuracy, 5 m)` (15 m without accuracy). This keeps distance from creeping up
  while stationary and from cutting corners.
- **Odometer:** session odometer starting at 0; never decreases (`max(committed + live chord,
  previous)`). Speed is the minimum of chord speed, step speed and GPS speed (× calibration
  factor), and reads 0 when no fix arrived for 3 s. Between fixes the reading is dead-reckoned at
  the current speed for at most 3 s.
- **Standing-still filter** (setting "Ignore GPS drift when standing still", default on): a fix
  whose Doppler speed is below **1 m/s** (3.6 km/h) adds no distance and sets speed to 0, so GPS
  position wander while parked cannot inflate trips or the average speed. This matters most when
  the wander exceeds the reported accuracy (e.g. under a roof), where the chord logic alone would
  commit phantom distance. Nothing real is lost: the next moving fix measures from the last
  anchor. Fixes without a speed are never filtered. Off = exact baseline behaviour.
- **Calibration factor** (default 1.0) multiplies all new distance.
- Golden test data in `engine/src/test/resources/golden/` pins the engine's numeric behaviour
  (filter off).

## Trips

Each trip has `reversed`/`paused` flags and data: start reading, accumulated distance and time,
stopped flag, max speed. Distance = accumulated ± (odometer − start), frozen while paused or
stopped. Every operation first rebases (folds the current value into the accumulated value).

| Operation | Effect |
|---|---|
| reset | distance and time to 0, max speed cleared |
| add(±m) | adds m to the shown value (also when reversed) |
| set(m, elapsed?) | sets distance (and optionally elapsed time) |
| reverse / pause | toggles the flag |
| start / stop | resumes / freezes the trip |

Trips are saved after every operation and every second while running (atomic write, fsync), so
they survive a crash, swipe-away or reboot; distance driven while the app was not running is not
recovered. Display: 2 decimals, truncated; km or mi (per-trip override possible).

## Controls

- **Toolbar** (acts on both trips): Reverse · − · Pauze · +.
  − / + tap = ±0.01 (unit), hold = ±0.1 repeating with acceleration.
- **Trips page** (side menu): per trip the unit override (Standaard / km / mi), start/stop, and set an
  exact distance, optionally with an average speed (sets the elapsed time).
- **Screen / volume keys** (configurable): tap screen resets Trip 1, long-press screen resets Trip 2, volume-up resets
  Trip 1, volume-down long-press resets both trips. A screen long-press gives a short vibration. Volume keys never change media volume while the
  app is in front.

## Rally clock and liaison

- The rally clock shows **IPT0 time** (the routebook's times for equipe 0) on the crew's corrected
  schedule: rally time = official time − equipe minutes (SARK: 1 minute per equipe) − deviation
  minutes. Times are then typed exactly as the routebook prints them.
- Rallytijd sheet: official time (HH:MM wheels, nearest ±12 h, DST-safe), equipe number (0–199) and
  deviation (−/+, −60..+60; + = recorded late at the last time control, so the clock goes back).
  Official time is applied only when its wheels were moved, so a minute ticking over while the sheet
  is open, or only changing equipe/deviation, never shifts the clock. Reset clears all three.
- Seconds are never set: the official offset is whole minutes and the phone's time is accurate, so
  the rally clock's seconds stay equal to the phone's. The display ticks on whole rally seconds; a
  non-zero deviation is shown beside it ("+1", "−2").
- Liaison: Last TC (Beginpunt, HH:MM) is stored as a full rally date-time (nearest occurrence within
  ±12 h of the picked time, so sections across midnight work), plus an allowed time (Rijtijd, hours
  and minutes). With plot time (intekentijd), enter Beginpunt + intekentijd.
  Next TC = Last TC + allowed time. Time to TC counts down in whole seconds and goes negative
  after the TC time.
- **Recommended average:** an optional ideal distance for the section (Time Controls sheet,
  entered in Trip 2's unit, Set/Clear). Recommended = (ideal distance − Trip 2) ÷ time left to
  Next TC, i.e. the average needed from now on to arrive on time; it rises when behind and drops
  when ahead. Shows "–" without an ideal distance or Next TC, when time is up, or once Trip 2 has
  covered the ideal distance.
- **Schedule (secret time controls):** with an even pace over the section, the ideal time at the
  current position = Last TC + Trip 2 × (allowed time ÷ ideal distance). A secret control scores
  per clock minute (only the minute counts), so the large line shows the clock-minute difference
  between rally time now and that ideal time ("OP TIJD", "1 VROEG", "2 LAAT" — minutes; early/late
  in the accent colour) and the small line the exact deviation ("0:38 te vroeg"; never "op schema"
  while a minute would be lost). "–" without Last TC, allowed time or ideal distance. Trip 2 is
  taken as the distance since Last TC, so reset (or set) it at the TC; a wrong Trip 2 (e.g. after a
  wrong turn) shifts the schedule equally.

## Calibration

Enter a factor directly, or calibrate by driving a known distance: START and STOP positions are
interpolated to the exact button press, measurement uses its own odometer at factor 1.0, and the
new factor = real distance / measured distance, rounded to 4 decimals, with a warning outside
0.8–1.2.

## Location and background

Fused location provider at high accuracy, 50 ms interval, no distance filter (optionally Android
LocationManager GPS: "Android-locatiebeheer forceren" uses only the phone's GPS chip instead of
Google Play services, for when measurements look off or Play services are missing). An optional "Background GPS" foreground service keeps full-rate GPS with
the screen off. The screen stays on while the app is visible.

## Constructie (measuring routes on a map)

A separate page (side menu → Constructie) for construction tasks: which of several possible
routes on a map is the shortest. Nothing here uses GPS.

- **Image:** a camera photo, a gallery image or a file (no storage permission needed). Images are
  scaled down to at most 4096 px on the longest side. Opening another image starts over.
- **Scale:** in the Schaal tool, place a point on the start (0) and the end of the map's scale bar,
  then enter the real distance in meters or kilometers. Up to 5 scales; the selected scale is used
  for new paths, and each path can be switched to another scale in its options. Without a scale,
  lengths are shown in image pixels.
- **Tools:** Verplaatsen (one finger pans, tap selects a path), Tekenen, Bewerken (drag a point of a
  path; points of the selected path win) and Schaal. Two fingers always pan and zoom.
- **Drawing:** Punten — touch, slide to the exact spot (a magnifier shows it) and release to add a
  point; Vrije hand — trace the road with one finger, simplified with Ramer–Douglas–Peucker at
  2 dp on screen. Each path gets the next free colour of a 10-colour palette and is named after it.
- **Comparison:** the path list ranks all paths with at least two points, shortest first: KORTSTE /
  LANGSTE badges and the difference with the shortest ("+120 m (+4.2%)"). Paths can be hidden,
  renamed, recoloured, cleared for redrawing or deleted (also by swiping its row away; the snackbar
  offers Ongedaan maken). Undo keeps the last 200 steps; its round ↶
  button floats in the bottom-right corner of the map so it is within reach while drawing. One tap
  removes one point (Punten), one whole stroke (Vrije hand) or one other edit.
- **Export:** "Delen" and "Opslaan in galerij" (Pictures/Rally Tripmeter) produce a PNG of the map
  with the visible paths, their lengths, and a legend below the map, shortest first.
- **Saving:** ⋮ › Opslaan… asks for a name (suggested: "Constructie 28 nov 14:05") and stores a copy
  of the map, the paths and the scales in the app's own storage. From then on every change is saved
  automatically, half a second after the last edit; the top bar shows the save's name. ⋮ › Naam
  wijzigen… renames it. Opening another image starts new, unsaved work. Unsaved work lives as long
  as the app process (leaving and reopening the page keeps it).
- **Opgeslagen constructies** (⋮ menu, or the empty page): newest first by the date of first save,
  each with a small picture of the map and routes, the name, date and time, the number of paths and
  the shortest one. Tap to open (in the Verplaatsen tool, so looking around adds no points; undo
  starts empty). Swipe away to delete, with Ongedaan maken; deleting the open one keeps it on screen
  as unsaved work.
- Logic and maths live in `engine/` (`Construction`, `ConstructionEditor`, `SavedConstruction`) with
  unit tests; files on disk in `ConstructionStore` (one folder per save: `construction.json`,
  `map.jpg`, `thumb.jpg`).
