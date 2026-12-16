# Nizhal · நிழல்

Nizhal estimates which side of a bus or car gets less sun. Built with Kotlin and Jetpack Compose for Android 8 and later, with English and Tamil controls.

## Plan a journey

Choose where you are leaving from and where you are going. Select a date and time in your device time zone, or leave now. Tap **Find my shade**. Left and right assume that you face forward.

The selected road appears below the trip name. Nizhal requests alternative driving routes when available. Tap a route to update the seat, distance, duration and estimated sunlight on each side. If there is only one route, use **Compare via a stop** to specify an intermediate town or landmark. A via route may share roads with the direct route.

**Edit duration** adjusts the selected route to your bus timetable. Travel time is spread across its road segments. Sun estimates assume clear skies. Google driving times can include traffic for current and future trips. Past trips use traffic-unaware driving estimates. Buildings, window shades and actual stops can change exposure.

## Trip details and live journeys

Check the route provider under Trip details. Google traffic-aware results show the traffic estimate and the baseline when returned. OSRM has no live traffic. Tap Preview route for the interactive Google map, or the offline outline of an OSRM result. For a fair comparison with another app, match the exact endpoints, date, time zone, departure time, intermediate stops and road. Leave the duration override off.

The sunlight estimate samples the route at intervals of at most five seconds. It uses the geometric horizon and treats light nearly aligned with the vehicle as neither side. Either side means the estimated difference is within 10% of travel time, bounded between two and fifteen minutes. The side-change list summarizes sustained sections using 48 timeline intervals. The five departure options keep driving time fixed to compare the effect of sun position. They do not request five new traffic forecasts.

Start live journey requires precise GPS. Tracking pauses when the screen is hidden, and stops on leaving the results or choosing another route. While the screen is visible, three consecutive GPS readings more than 150 metres from the route can trigger a request to the current provider with your current coordinates and final destination. These live estimates skip via stops and use updated road times. The original plan and shared card are unchanged. Optional alerts follow a sustained change in the best side for the remaining journey. Only move seats when safe.

## Connectivity and privacy

An internet connection is required. Google-enabled builds send typed queries to Places API (New) and selected place IDs or coordinates to Routes API. Future departure times are included for scheduled trips. Current location is optional and uses approximate foreground location. See [Google Privacy Policy](https://policies.google.com/privacy) and [Google Maps terms](https://www.google.com/help/terms_maps/).

Without a configured key, search displays a notice and uses [Photon](https://photon.komoot.io/) with Android Geocoder as a fallback. OSRM receives the selected coordinates. Data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Google API failures do not silently switch providers.

## Google Maps setup

1. In a billing-enabled [Cloud project](https://console.cloud.google.com/google/maps-apis/overview), enable **Places API (New)**, **Routes API** and **Maps SDK for Android**. Set quotas for usage. Autocomplete requests are billed individually.
2. Create an Android client key restricted to those three services, package `moe.susil.nizhal` and the SHA-1 fingerprint of the certificate signing the installed APK. Obtain the fingerprint with `keytool -list -v -keystore your.jks -alias yourAlias` or from the signed workflow verification output. For Play App Signing use the Play app signing certificate.
3. For signed builds, add `GOOGLE_MAPS_API_KEY` to GitHub Actions repository secrets alongside `KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD` and `KEY_PASSWORD`. Rebuild after changing the key. A signed build generated without a Maps key still uses the fallback providers.
4. For local debug builds use `GOOGLE_MAPS_DEBUG_API_KEY` in untracked `local.properties` and the debug SHA-1 from `./gradlew :app:signingReport`. Hosted debug runners can generate a different certificate on every run. Prefer local debug or a stable signed build for live API tests. Never weaken restrictions to accommodate a rotating certificate.
5. Test a city, GPS origin and via stop. Confirm a request with a mismatched signing certificate is rejected by each API before distribution. Android client keys are extractable from APKs. If either endpoint does not enforce restrictions, put it behind an authenticated backend before distribution. Never embed an unrestricted or server key. See [Google security guidance](https://developers.google.com/maps/api-security-best-practices).

Version 0.5.0 removes the bundled city list, sample routes, saved searches and route cache. On upgrade, the app clears earlier saved trip data and keeps the language setting. The active form is retained across Android configuration changes.

## Build

Use JDK 17 and Android SDK 35. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` or open the repository in Android Studio. On Windows use `gradlew.bat`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Updates require the same signing key as the installed app.
