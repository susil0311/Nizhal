# Nizhal · நிழல்

A Kotlin and Jetpack Compose seat planner for Android 8+ road journeys. Select a date and time in the device time zone and enter two places or latitude,longitude pairs. For a quick check, try the offline example. Orange on the timeline indicates sun on the left, blue on the right. Each block represents 1/24 of the trip. Later departures display the shorter exposure duration.

## Build

Use JDK 17 and Android SDK 35. Run `bash test.sh` and `./gradlew assembleDebug` or open the root folder in Android Studio. Windows users can run `gradlew.bat assembleDebug`. GitHub Actions builds a debug APK on pushes. Keep signing credentials outside Git.

## Estimates and privacy

Choose a place suggestion or use approximate network location. Use coordinates to disambiguate. The public OSRM demo receives endpoints for new routes. This is a prototype. Use your own routing service before distributing at scale. Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). The last successful route is reused until cleared or replaced. The optional current-location feature uses approximate network location. No analytics are collected.

Solar.kt approximates declination and equation of time in UTC. At timed segment midpoints it projects the solar direction onto the vehicle's right axis. Below-horizon sun or a lateral component under 0.08 counts as negligible. Differences under three percentage points give a tie. A bus is approximated by the driving route. Actual stops, weather, window geometry, rail, terrain and buildings are outside this model.

Version 0.2.0 includes offline OSRM driving routes in both directions between Salem and Coimbatore, Tamil Nadu (city centres). These names default to Tamil Nadu. Enter coordinates for other locations. Route data © OpenStreetMap contributors under ODbL https://www.openstreetmap.org/copyright.
The bundled routes also include optional detours via Erode and Tiruppur. For other city pairs, available alternatives depend on OSRM. Later departure rows show exposure time on the less exposed side. Location is requested only on demand. Clear saved trip removes the last stored coordinates.

0.2.1 includes an Indian place index adapted from [GeoNames cities1000 and admin1CodesASCII](https://download.geonames.org/export/dump/) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Filtered by country, sorted by population and supplemented with local aliases.

## 0.3.0 • Exploring a trip

The cabin shows the overall choice when facing forward. The tick marks the preferred side. The route outline plots north up without a basemap. Drag the time slider to see the estimated position and local sunlight direction along the road. Orange means left sun, blue means right sun and grey means little lateral sun. The timeline summarizes 24 equal intervals, so brief changes may be visible only on the route.

Use Adjust bus travel time to enter hours and minutes (up to 48 hours). This scales each road segment proportionally for the selected route. Other routes keep their own estimates. Use road estimate resets that adjustment. Departure comparison checks seven departures at half-hour intervals starting with the current selection. Gold marks the earliest option with the least rounded exposure on the cooler side. The projection assumes clear skies and a fixed route. The slider simulates progress and does not track the phone.

## Kotlin migration · 0.4.0

The app uses Kotlin 2.0.21, Jetpack Compose and Material 3. The application ID, offline assets and trip preferences are unchanged. The signing certificate must match the installed build to upgrade in place.

- MainActivity.kt handles place selection, trip planning, permissions and saved state.
- Results.kt draws the cabin, route preview and time slider and compares departures.
- Trip.kt parses OSRM responses and searches the Indian place index.
- Solar.kt computes exposure and trip timing without Android dependencies.
- PlannerTest.kt covers search aliases, direction, scheduled travel times and the bundled routes.

Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## 0.4.1 · Search and journey duration

After a short pause, searches of at least three characters go to [Photon](https://photon.komoot.io/) for streets, landmarks and transit stops. Android Geocoder provides fallback results. The app lists offline cities separately. Completed coordinate pairs are handled locally. Search data © OpenStreetMap contributors. Public geocoding and routing services are intended for light prototype use.

The default time uses OSRM's full driving duration. Segment annotations are normalized to that duration. The estimate excludes live traffic and scheduled bus stops. Different route shapes, start points and speed assumptions can produce different estimates across apps. To use a timetable, select **Adjust bus travel time**, enter hours and minutes including stops, and check the arrival preview. The adjustment applies only to the selected route. **Use road estimate** restores the default.

## 0.4.2 · Place and route identification

Online search prioritizes exact town, city and village matches over administrative areas. Place type labels distinguish locations with the same name. Check the start and finish before comparing estimates. A district centre can be many kilometres from a bus terminal. Old selections without a place type remain in Recent but are no longer preselected.

New online routes request a road summary. Arrival and the slider use the same minute rounding as the trip duration. Exposure calculations still use fractional seconds. Positive exposures below one minute display as <1m.
