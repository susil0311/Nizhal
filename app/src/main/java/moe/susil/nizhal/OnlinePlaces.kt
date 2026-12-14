package moe.susil.nizhal

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/** Photon supplies streets, transit stops and landmarks independently of Android Geocoder. */
object OnlinePlaces {
    fun find(query: String): List<Stop> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val url = URL("https://photon.komoot.io/api/?q=$q&limit=8&lang=en")
        val http = url.openConnection() as HttpURLConnection
        return try {
            http.useCaches = false
            http.connectTimeout = 5000
            http.readTimeout = 6500
            http.setRequestProperty("User-Agent","Nizhal/0.4.2 (https://github.com/susil0311/Nizhal)")
            http.inputStream.bufferedReader().use { parse(it.readText(), query) }
        } finally {
            http.disconnect()
        }
    }

    fun parse(raw: String, query: String = ""): List<Stop> {
        val term = query.substringBefore(',').trim()
        val features = JSONObject(raw).getJSONArray("features")
        return (0 until features.length()).mapNotNull { i ->
            val feature = features.optJSONObject(i) ?: return@mapNotNull null
            val props = feature.optJSONObject("properties") ?: return@mapNotNull null
            val coords = feature.optJSONObject("geometry")?.optJSONArray("coordinates")
                ?: return@mapNotNull null
            val lat = coords.optDouble(1)
            val lon = coords.optDouble(0)
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
            val type = props.optString("type")
            val kind = props.optString("osm_value")
            val name = props.optString("name", "").trim()
            val country = props.optString("countrycode")
            val settlement = type == "city" || kind in setOf("city","town","village","hamlet")
            val area = !settlement && (type in setOf("county","state","country") || kind == "administrative")
            val suffix = when {
                settlement -> when (kind) {
                    "town" -> "Town"
                    "village", "hamlet" -> "Village"
                    else -> "City"
                }
                type == "county" && country == "IN" ->
                    when (props.optJSONObject("extra")?.optString("admin_level")) {
                        "5" -> "District"
                        "6" -> "Subdistrict"
                        else -> "Administrative area"
                    }
                area -> "Administrative area"
                kind == "station" && props.optString("osm_key") == "railway" -> "Railway station"
                kind == "bus_station" -> "Bus station"
                kind == "bus_stop" -> "Bus stop"
                else -> ""
            }
            val parts = listOf("name","street","locality","city","county","state","country")
                .map { props.optString(it, "").trim() }
                .filter { it.isNotEmpty() && it != "null" }.distinct()
            if (parts.isEmpty()) return@mapNotNull null
            val label = parts.joinToString(", ") + if (suffix.isBlank()) "" else " · $suffix"
            // Within each region, favour exact settlements without displacing a
            // named station or street when the query actually requests that POI.
            val priority = (if (country == "IN") 0 else 10) + when {
                settlement && name.equals(term, true) -> 0
                area -> 3
                else -> 1
            }
            priority to Stop(label,"$lat,$lon")
        }.sortedBy { it.first }.map { it.second }.distinctBy { it.point }
    }
}
