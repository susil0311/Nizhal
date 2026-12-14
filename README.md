# Nizhal · நிழல்

Nizhal estimates which side of a bus or car gets less sun. Built with Kotlin and Jetpack Compose for Android 8 and later, with English and Tamil controls.

## Plan a journey

Choose where you are leaving from and where you are going. Select a date and time in your device time zone, or leave now. Tap **Find my shade**. Left and right assume that you face forward.

The selected road appears below the trip name. Nizhal asks OSRM for up to three alternatives and shows the distinct paths returned. Tap a route to update the seat, distance, duration and estimated sunlight on each side. If there is only one route, use **Compare via a stop** to specify an intermediate town or landmark. A via route may share roads with the direct route.

**Edit duration** adjusts the selected route to your bus timetable. Travel time is spread across its road segments. Estimates assume clear skies and driving speeds without live traffic. Buildings, window shades and actual stops can change exposure.

## Connectivity and privacy

An internet connection is required. Place searches use [Photon](https://photon.komoot.io/) with Android Geocoder as a fallback. Optional current location uses approximate network location in the foreground. OSRM receives the selected coordinates. Data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Use dedicated services for production traffic.

Version 0.5.0 removes the bundled city list, sample routes, saved searches and route cache. On upgrade, the app clears earlier saved trip data and keeps the language setting. The active form is retained across Android configuration changes.

## Build

Use JDK 17 and Android SDK 35. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` or open the repository in Android Studio. On Windows use `gradlew.bat`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Updates require the same signing key as the installed app.
