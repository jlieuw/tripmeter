# Google Play – store listing and forms

Assets in this folder: `icon-512.png` (app icon, 512×512), `feature-graphic-1024x500.png`.
Still needed: 2–8 phone screenshots (portrait, from the phone: power + volume-down).

## App details

- **App name:** SARK Tripmeter
- **Default language:** Nederlands (nl-NL); translation: English (en-US)
- **App or game:** App · **Free**
- **Category:** Maps & Navigation (Kaarten en navigatie)
- **Contact email:** lieuwj@gmail.com
- **Privacy policy:** https://jlieuw.github.io/tripmeter/privacy/

## Nederlands (nl-NL)

**Korte beschrijving** (max. 80):

> Tripmeter, rallytijd en kompas voor oriëntatieritten van de SARK.

**Volledige beschrijving** (max. 4000):

> SARK Tripmeter is een tripmeter voor oriëntatieritten volgens het reglement van de Surinaamse Auto Rally Klub. Grote, goed leesbare cijfers op een donker scherm, gemaakt om in de auto in één oogopslag af te lezen.
>
> AFSTAND EN SNELHEID
> • Twee trips (Trip 1 en Trip 2) in km of mijl, met twee decimalen
> • Huidige en gemiddelde snelheid
> • Nauwkeurige GPS-meting die niet oploopt bij stilstand en geen bochten afsnijdt
> • IJken op een bekende afstand, bijvoorbeeld de ijkafstand van 10 km op de Ds. Martin Luther Kingweg
> • Trip terugtellen (Reverse), pauzeren, ±0,01 corrigeren, exacte afstand invoeren
> • Trip resetten met een tik op het scherm of de volumeknoppen
>
> RALLYTIJD EN TIJDCONTROLES
> • Rallyklok op de officiële tijd, met equipenummer en afwijking: de klok toont de IPT0-tijd, zodat u de tijden uit het routeboek direct kunt overnemen
> • Liaison: beginpunt, rijtijd en eindpunt, met aftellen naar het eindpunt
> • Advies: de gemiddelde snelheid die u nog moet rijden om op tijd te zijn
> • Schema voor geheime tijdcontroles: OP TIJD, VROEG of LAAT per minuut
>
> KOMPAS EN STRAALDIAGRAM
> • De rijrichting van de auto uit de GPS, ook als u de telefoon in de hand houdt
> • De koers blijft staan als u stopt bij een kruising
> • Kompasroos of straaldiagram A/B, met de koers per straal
> • IJken op de Prof. W.J.A. Kernkampweg
>
> CONSTRUCTIE
> • Foto van de kaart maken, schaal instellen en mogelijke routes intekenen
> • Direct zien welke route de kortste is, met het verschil in meters en procent
> • Constructies opslaan, delen of in de galerij bewaren
>
> PRIVACY
> Uw locatie, routes, tijden en afstanden blijven op uw telefoon. De app stuurt alleen anonieme gebruiksstatistieken (welke schermen en functies worden gebruikt); dat kunt u uitzetten in de instellingen. Geen advertenties, geen account.

## English (en-US)

**Short description** (max 80):

> Tripmeter, rally clock and compass for SARK navigation rallies.

**Full description** (max 4000):

> SARK Tripmeter is a tripmeter for navigation rallies run under the rules of the Surinaamse Auto Rally Klub. Large, clear numbers on a dark screen, made to be read at a glance in the car. The app is in Dutch.
>
> DISTANCE AND SPEED
> • Two trips (Trip 1 and Trip 2) in km or miles, two decimals
> • Current and average speed
> • Accurate GPS measurement that doesn't creep while standing still or cut corners
> • Calibrate on a known distance, such as the official 10 km stretch on the Ds. Martin Luther Kingweg
> • Count a trip down (Reverse), pause it, correct by ±0.01, set an exact distance
> • Reset a trip by tapping the screen or with the volume keys
>
> RALLY TIME AND TIME CONTROLS
> • Rally clock on official time, with crew number and carried deviation: the clock shows IPT0 time, so routebook times can be entered as printed
> • Liaison: start point, driving time and end point, with a countdown to the end point
> • Advice: the average speed still needed to arrive on time
> • Schedule for secret time controls: on time, early or late, per minute
>
> COMPASS AND RAY DIAGRAM
> • The car's direction of travel from GPS, also with the phone in your hand
> • The heading holds when you stop at a junction
> • Compass rose or ray diagram A/B, with the heading of each ray
> • Calibrate on the Prof. W.J.A. Kernkampweg
>
> CONSTRUCTION
> • Photograph the map, set its scale and draw the possible routes
> • See at once which route is shortest, with the difference in metres and percent
> • Save, share or store constructions in the gallery
>
> PRIVACY
> Your location, routes, times and distances stay on your phone. The app only sends anonymous usage statistics (which screens and features are used); you can turn this off in the settings. No ads, no account.

## Play Console forms (answers)

- **Ads:** No ads.
- **Advertising ID:** the app does **not** use an advertising ID (AD_ID permission removed); answer "No" to the advertising ID question.
- **App access:** All functionality available without special access (no login).
- **Content rating (IARC questionnaire):** category "Utility, Productivity, Communication or Other"; answer No to all content questions → expected rating: everyone / 3+.
- **Target audience:** 18+ (drivers). Not designed for children.
- **News app:** No. **Government app:** No. **Financial features:** none. **Health:** No.
- **Data safety:**
  - Does your app collect or share any of the required user data types? **Yes** (collected, not shared).
  - Is all of the user data collected by your app encrypted in transit? **Yes** (Firebase uses HTTPS).
  - Do you provide a way for users to request that their data is deleted? **No** (no account; users can turn analytics off in the app; Analytics data expires after at most 14 months).
  - Data types collected:
    - **App activity → App interactions** — Collected, not shared; processed ephemerally: no; required: **no** (users can turn it off); purpose: **Analytics**.
    - **Device or other IDs** (Firebase app instance ID) — Collected, not shared; required: **no**; purpose: **Analytics**.
    - **Location → Approximate location** — Collected, not shared (Firebase derives country/region from the IP address); required: **no**; purpose: **Analytics**.
    - **Not collected:** precise location (GPS stays on the device), personal info, financial info, messages, photos (Constructie images stay on the device unless the user shares them), contacts, advertising ID.
  - Firebase is a service provider for Google Analytics, so this is "collected", not "shared".
- **Foreground service permissions** (required for `FOREGROUND_SERVICE_LOCATION`):
  - Type: **Location**.
  - Description: "When the user turns on 'Achtergrond-GPS' in the settings, a foreground service keeps receiving GPS fixes while the screen is off, so the tripmeter keeps measuring the driven distance during a rally. It runs only while that setting is on and a trip is counting, always shows a notification with a Stop button, and stops by itself after 10 minutes without movement. It is started only while the app is on screen. Off by default."
  - Video: a short screen recording: Settings → turn on Achtergrond-GPS → the notification appears (a trip must be running) → screen off → after driving/walking, the trip distance has increased → optionally tap Stop in the notification and it disappears. Upload unlisted to YouTube and paste the link.
- **Location permission:** the app only asks for location while in use (no `ACCESS_BACKGROUND_LOCATION`), so no background-location declaration is needed.
