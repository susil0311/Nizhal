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
            http.connectTimeout = 5000
            http.readTimeout = 6500
            http.setRequestProperty("User-Agent","Nizhal/0.4.1 (https://github.com/susil0311/Nizhal)")
            http.inputStream.bufferedReader().use { parse(it.readText()) }
        } finally {
            http.disconnect()
        }
    }

    fun parse(raw: String): List<Stop> {
        val features = JSONObject(raw).getJSONArray("features")
        return (0 until features.length()).mapNotNull { i ->
            val feature = features.optJSONObject(i) ?: return@mapNotNull null
            val props = feature.optJSONObject("properties") ?: return@mapNotNull null
            val coords = feature.optJSONObject("geometry")?.optJSONArray("coordinates")
                ?: return@mapNotNull null
            val lat = coords.optDouble(1)
            val lon = coords.optDouble(0)
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
            val label = listOf("name","street","locality","city","county","state","country")
                .map { props.optString(it, "").trim() }
                .filter { it.isNotEmpty() && it != "null" }.distinct().joinToString(", ")
            if (label.isBlank()) return@mapNotNull null
            (props.optString("countrycode") != "IN") to Stop(label,"$lat,$lon")
        }.sortedBy { it.first }.map { it.second }.distinctBy { it.point }
    }
}
