package moe.susil.nizhal

import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

data class Stop(val name: String = "", val point: String = "") {
    val city get() = when (point.lowercase()) {
        "salem", "சேலம்" -> "salem"
        "coimbatore", "kovai", "கோவை", "கோயம்புத்தூர்" -> "coimbatore"
        else -> ""
    }
    fun coordinates(): String = when (city) {
        "salem" -> "78.146,11.6643"
        "coimbatore" -> "76.9558,11.0168"
        else -> {
            val (lat, lon) = point.split(',')
            "${lon.toDouble()},${lat.toDouble()}"
        }
    }
}

class Places(stream: InputStream) {
    private val rows = stream.bufferedReader().useLines { lines ->
        lines.map { it.split('\t') }.toList()
    }

    fun find(input: String): List<Stop> {
        val q = input.trim().lowercase().replace(", ", ",")
        val pair = q.split(',')
        if (pair.size == 2) {
            val lat = pair[0].toDoubleOrNull()
            val lon = pair[1].toDoubleOrNull()
            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0)
                return listOf(Stop(q, "$lat,$lon"))
        }
        val exact = mutableListOf<Stop>()
        val prefix = mutableListOf<Stop>()
        for ((name, state, point, aliases) in rows) {
            val city = name.lowercase()
            val alias = "|${aliases.lowercase()}|"
            val output = when {
                city == q || "|$q|" in alias -> exact
                prefix.size < 8 && ("$city,${state.lowercase()},india".startsWith(q) || "|$q" in alias) -> prefix
                else -> continue
            }
            val bundled = state == "Tamil Nadu" && city in listOf("salem", "coimbatore")
            output += Stop("$name, $state, India", if (bundled) name else point)
        }
        return (exact + prefix).take(8)
    }
}

data class Route(val summary: String, val km: Double, val legs: List<Leg>)

object Road {
    fun fetch(a: Stop, b: Stop): String {
        val url = "https://router.project-osrm.org/route/v1/driving/${a.coordinates()};${b.coordinates()}" +
            "?alternatives=true&steps=true&overview=full&geometries=geojson&annotations=duration"
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 12000
            connection.readTimeout = 16000
            connection.setRequestProperty("User-Agent", "Nizhal/0.4 Android")
            val response = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val routes = response.getJSONArray("routes")
            // Retain the road summary, but discard duplicate turn geometry before caching.
            repeat(routes.length()) { i ->
                routes.getJSONObject(i).getJSONArray("legs").getJSONObject(0).remove("steps")
            }
            response.toString()
        } finally {
            connection.disconnect()
        }
    }

    fun parse(raw: String): List<Route> {
        val routes = JSONObject(raw).getJSONArray("routes")
        require(routes.length() > 0)
        return List(routes.length()) { index ->
            val r = routes.getJSONObject(index)
            val points = r.getJSONObject("geometry").getJSONArray("coordinates")
            val leg = r.getJSONArray("legs").getJSONObject(0)
            val times = leg.getJSONObject("annotation").getJSONArray("duration")
            require(points.length() == times.length() + 1)
            val legs = (0 until times.length()).mapNotNull { i ->
                val a = points.getJSONArray(i)
                val b = points.getJSONArray(i+1)
                val seconds = times.getDouble(i)
                if (seconds <= 0) null else Leg.between(a.getDouble(1), a.getDouble(0),
                    b.getDouble(1), b.getDouble(0), seconds)
            }
            require(legs.isNotEmpty())
            // OSRM's full duration includes time omitted by per-segment annotations.
            // Distribute the difference without changing the road geometry.
            val sum = legs.sumOf { it.seconds }
            val full = r.optDouble("duration").takeIf { it.isFinite() && it > 0 } ?: sum
            val timed = legs.map { it.copy(seconds = it.seconds * (full / sum)) }
            Route(leg.optString("summary", ""), r.getDouble("distance")/1000, timed)
        }
    }
}

// A blank field counts as zero, so entering just hours or just minutes works.
fun scheduleMinutes(hours: String, minutes: String): Int? {
    val h = hours.ifBlank { "0" }.toIntOrNull() ?: return null
    val m = minutes.ifBlank { "0" }.toIntOrNull() ?: return null
    if (h !in 0..48 || m !in 0..59) return null
    return (h*60+m).takeIf { it in 1..2880 }
}
