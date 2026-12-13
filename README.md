# Nizhal · நிழல்

An Android 8+ seat planner for road journeys. Select a date and time in the device time zone and enter two places or latitude,longitude pairs. For a quick check, try the offline example. Orange on the timeline indicates sun on the left, blue on the right. Each block represents 1/24 of the trip. Later departures display the lower exposure percentage.

## Build

Use JDK 17 and Android SDK 35. Run `bash test.sh` and `./gradlew assembleDebug` or open the root folder in Android Studio. Windows users can run `gradlew.bat assembleDebug`. GitHub Actions builds a debug APK on pushes. Keep signing credentials outside Git.

## Estimates and privacy

Choose an Android Geocoder suggestion or use approximate network location. Use coordinates to disambiguate. The public OSRM demo receives endpoints for new routes. This is a prototype. Use your own routing service before distributing at scale. Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). The last successful route is reused until cleared or replaced. No GPS permission or analytics.

Solar.java approximates declination and equation of time in UTC. At timed segment midpoints it projects the solar direction onto the vehicle's right axis. Below-horizon sun or a lateral component under 0.08 counts as negligible. Differences under three percentage points give a tie. A bus is approximated by the driving route. Actual stops, weather, window geometry, rail, terrain and buildings are outside this model.

Version 0.2.0 includes offline OSRM driving routes in both directions between Salem and Coimbatore, Tamil Nadu (city centres). These names default to Tamil Nadu. Enter coordinates for other locations. Route data © OpenStreetMap contributors under ODbL https://www.openstreetmap.org/copyright.
The bundled routes also include optional detours via Erode and Tiruppur. For other city pairs, available alternatives depend on OSRM. Later departure rows show exposure time on the less exposed side. Location is requested only on demand. Clear saved trip removes the last stored coordinates.

0.2.1 includes an Indian place index adapted from [GeoNames cities1000 and admin1CodesASCII](https://download.geonames.org/export/dump/) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Filtered by country, sorted by population and supplemented with local aliases.

## 0.3.0 • Exploring a trip

The cabin shows the overall choice when facing forward. The tick marks the preferred side. The route outline plots north up without a basemap. Drag the time slider to see the estimated position and local sunlight direction along the road. Orange means left sun, blue means right sun and grey means little lateral sun. The timeline summarizes 24 equal intervals, so brief changes may be visible only on the route.

Use Adjust bus travel time to enter 1–2880 minutes. This scales each road segment proportionally for the selected route. Other routes keep their own estimates. Use road estimate resets that adjustment. Departure comparison checks seven departures at half-hour intervals starting with the current selection. Gold marks the earliest option with the least rounded exposure on the cooler side. The projection assumes clear skies and a fixed route. The slider simulates progress and does not track the phone.
