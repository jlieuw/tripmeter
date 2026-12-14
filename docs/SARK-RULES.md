# SARK rules that shape the app

The app is built for navigation rallies of the SARK (Surinaamse Auto Rally Klub). This page summarises,
in our own words, the parts of the SARK rulebook (Reglementenboek 2023) and the consolidated rulings
(uitspraken, August 2026) that the app's features depend on. The official documents are not part of
this repository; they take precedence over this summary. The rulings take precedence over the
rulebook, and each event's own regulations (bijzonder reglement, BR) may deviate from both.

## Structure of an event

- Route → traject (from one time control to the next) → rit → opdracht (instruction).
- A rit begins and ends at a HP (herkenningspunt); the routebook gives each HP's ideal passing time
  for equipe 0 (IPT0).
- Each equipe's own ideal time is derived from equipe 0's: 1 minute per equipe number (equipe 5 =
  IPT0 + 5 minutes).

## Time controls and penalties (SRA-A 12.2 and rulings)

- Penalties are **not** measured against the ideal schedule but against the previous result:
  penalty = |deviation now − deviation at the previous non-missed time control|. A deviation carries
  over, also across a time control with rest time. This is why the app's rally clock carries the
  crew's deviation ("+1" = recorded one minute late).
- Only the full clock minute counts; a start counts as the last second of the start minute.
- Windows, relative to the crew's own ideal time:
  - GTC (secret time control) and VTC: −15 to +30 minutes, scored per minute. A control is missed only
    when the crew is 16–30 minutes early or more than 30 minutes late; more than 30 minutes early at a
    GTC is ignored. An organiser may extend a VTC window (e.g. to +60).
  - FC (final control): −15 to +60 minutes.
  - A missed GTC costs 60, a missed VTC 90; a missed FC means not classified.
- At a VTC and the FC the crew may ask for a desired passing time, never earlier than its actual
  arrival.
- A GTC must lie between two HPs whose exact distance or average speed is given in the routebook.
  This supports the app's even-pace schedule model, with the average speed as a valid input.
- Stopping or turning at a HP is always allowed, even within sight of a GTC.

## Distances

- Calibration: an odometer counts as calibrated on the Ds. Martin Luther Kingweg, km 7 to km 17
  (10 km).
- Distance-based instructions (stripkaart, bol-pijl internationaal, kompas, klokken, straaldiagram)
  measure from the previous instruction, or cumulatively from the start of the rit when stated.
- Roundabouts: the outer lane is assumed.
- An instruction such as "(na 1050 m) Cassaveweg L" (SRA-C, at least 500 m) means: drive at least that
  distance first. If a distance instruction cannot be carried out, abandon the rit and resume at the
  next HP.

## Compass and ray diagrams

- Compass rides (SRA-G) give a distance and a magnetic course; ray-diagram rides (SRA-I) give a
  distance and a ray (A/B diagrams, see DESIGN.md › Kompas).
- Compass calibration (SRA-A 11.1): the Prof. W.J.A. Kernkampweg towards the Kwattaweg is 16°.
- The 2026 rulings allow a ray to differ up to 12° from the actual road.

## Map construction (SRA-E)

- Default system: "totaal kortste route" (shortest total route). Distances are measured axis to axis.
- Routes of nearly equal length must be judged equal.
- In a lijnstukkenrit, segments may use different scales (hence up to 5 scales in Constructie).

## Other

- Outside assistance, including radio or other communication, leads to exclusion (rule 16.2). The app
  needs no internet connection to work. Anonymous usage analytics only sends events and can be turned
  off.

## Routebook format (as in real events)

Each rit header gives: Beginpunt (HP + IPT0), Eindpunt (HP + IPT0), Afstand (km, or "N.V.T." for free
routes), Rijtijd, and an optional Intekentijd (plot time before driving: end = begin + intekentijd +
rijtijd), plus intermediate HPs with their IPT0. Rits chain: the end HP of one is the begin HP of the
next. Averages in town are typically 11–17 km/h. Stripkaart system g prints a distance per instruction
(from the previous instruction), mixed with system d instructions.

## How the crew uses the app

- Always 1 equipe per minute. The Rallytijd sheet takes the official time (HH:MM), the equipe number
  and the carried deviation (−/+). Rally clock = official time − equipe minutes − deviation minutes,
  so the clock shows IPT0 time and routebook times are typed exactly as printed.
- Beginpunt and Rijtijd are entered in minutes; with plot time, enter Beginpunt + intekentijd.
