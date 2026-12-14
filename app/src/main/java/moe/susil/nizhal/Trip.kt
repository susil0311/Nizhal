package moe.susil.nizhal

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

data class Stop(val name: String = "", val point: String = "") {
    fun coordinates(): String {
        val (lat, lon) = point.split(',')
        return "${lon.toDouble()},${lat.toDouble()}"
    }

    companion object {
        fun coordinateInput(text: String): Stop? {
            val parts = text.split(',')
            if (parts.size != 2) return null
            val lat = parts[0].trim().toDoubleOrNull() ?: return null
            val lon = parts[1].trim().toDoubleOrNull() ?: return null
            return if (lat in -90.0..90.0 && lon in -180.0..180.0) Stop(text,"$lat,$lon") else null
        }
    }
}

data class Route(val summary: String, val km: Double, val legs: List<Leg>, val via: String = "")

object Road {
    fun via(first: Route, second: Route, stop: Stop): Route {
        val road = listOf(first.summary, second.summary).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        return Route(road,first.km+second.km,first.legs+second.legs,stop.name.substringBefore(','))
    }

    fun fetch(a: Stop, b: Stop, alternatives: Boolean = true): List<Route> {
        val points = listOf(a,b).joinToString(";") { it.coordinates() }
        val url = "https://router.project-osrm.org/route/v1/driving/$points" +
            "?alternatives=${if (alternatives) "3" else "false"}&steps=true&overview=full&geometries=geojson&annotations=duration"
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.useCaches = false
            connection.connectTimeout = 12000
            connection.readTimeout = 16000
            connection.setRequestProperty("User-Agent", "Nizhal/0.5 Android")
            parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private data class Path(val route: Route, val roads: List<String>, val geometry: Int)

    fun parse(raw: String): List<Route> {
        val response = JSONObject(raw)
        response.optJSONArray("waypoints")?.let { stops ->
            for (i in 0 until stops.length()) {
                require(stops.getJSONObject(i).getDouble("distance") in 0.0..500.0) {
                    "Stop is too far from the routed road"
                }
            }
        }
        val routes = response.getJSONArray("routes")
        val paths = (0 until routes.length()).mapNotNull { i ->
            runCatching { readPath(routes.getJSONObject(i)) }.getOrNull()
        }.distinctBy { it.geometry }
        require(paths.isNotEmpty())
        return paths.map { path ->
            val main = path.roads.firstOrNull() ?: return@map path.route
            val others = paths.filter { it !== path && it.roads.firstOrNull() == main }
            val branch = if (others.isEmpty()) null else path.roads.drop(1).firstOrNull { road ->
                others.none { road in it.roads }
            } ?: path.roads.getOrNull(1)
            path.route.copy(summary=listOfNotNull(main,branch).joinToString(" · "))
        }
    }

    private fun readPath(r: JSONObject): Path {
        val points = r.getJSONObject("geometry").getJSONArray("coordinates")
        val legs = r.getJSONArray("legs")
        val segments = mutableListOf<Leg>()
        val distances = mutableMapOf<String, Double>()
        val summaries = linkedSetOf<String>()
        var cursor = 0
        for (j in 0 until legs.length()) {
            val leg = legs.getJSONObject(j)
            summaries.addAll(leg.optString("summary","").split(", ").filter { it.isNotBlank() })
            val steps = leg.optJSONArray("steps")
            if (steps != null) for (k in 0 until steps.length()) {
                val step = steps.getJSONObject(k)
                val name = step.optString("name","").trim()
                val ref = step.optString("ref","").substringBefore(';').trim()
                val road = when {
                    ref.isBlank() || name.contains(ref,ignoreCase=true) -> name
                    name.isBlank() -> ref
                    else -> "$name ($ref)"
                }
                if (road.isNotBlank()) distances[road] = (distances[road] ?: 0.0) + step.optDouble("distance",0.0)
            }
            val times = leg.getJSONObject("annotation").getJSONArray("duration")
            val part = mutableListOf<Leg>()
            for (i in 0 until times.length()) {
                val a = points.getJSONArray(cursor++)
                val b = points.getJSONArray(cursor)
                val seconds = times.getDouble(i)
                if (seconds > 0) part += Leg.between(a.getDouble(1), a.getDouble(0),
                    b.getDouble(1), b.getDouble(0), seconds)
            }
            val sum = part.sumOf { it.seconds }
            val full = leg.optDouble("duration").takeIf { it.isFinite() && it > 0 } ?: sum
            segments += part.map { it.copy(seconds = it.seconds * (full / sum)) }
        }
        require(cursor+1 == points.length() && segments.isNotEmpty())
        val base = segments.sumOf { it.seconds }
        val total = r.optDouble("duration").takeIf { it.isFinite() && it > 0 } ?: base
        val timed = segments.map { it.copy(seconds=it.seconds * (total / base)) }
        val roads = distances.entries.sortedByDescending { it.value }
            .filter { it.value >= minOf(500.0, r.getDouble("distance")*.05) }.map { it.key }
        val route = Route(summaries.take(2).joinToString(" · "),r.getDouble("distance")/1000,timed)
        return Path(route,roads,points.toString().hashCode())
    }
}
// A blank field counts as zero, so entering just hours or just minutes works.
fun scheduleMinutes(hours: String, minutes: String): Int? {
    val h = hours.ifBlank { "0" }.toIntOrNull() ?: return null
    val m = minutes.ifBlank { "0" }.toIntOrNull() ?: return null
    if (h !in 0..48 || m !in 0..59) return null
    return (h*60+m).takeIf { it in 1..2880 }
}
