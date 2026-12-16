package moe.susil.nizhal

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import kotlin.math.*

class MapsError(val status: Int) : Exception("Maps HTTP $status")

class GoogleMaps(private val context: Context) {
    @Suppress("DEPRECATION")
    private val fingerprint by lazy {
        val cert = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            .signatures!!.first().toByteArray()
        MessageDigest.getInstance("SHA-1").digest(cert).joinToString("") { "%02X".format(it) }
    }

    private fun post(url: String, body: JSONObject, fields: String): JSONObject {
        val http = URL(url).openConnection() as HttpURLConnection
        try {
            http.instanceFollowRedirects = false
            http.connectTimeout = 7000
            http.readTimeout = 18000
            http.useCaches = false
            http.requestMethod = "POST"
            http.doOutput = true
            http.setRequestProperty("Content-Type","application/json")
            http.setRequestProperty("X-Goog-Api-Key",BuildConfig.MAPS_KEY)
            http.setRequestProperty("X-Android-Package",context.packageName)
            http.setRequestProperty("X-Android-Cert",fingerprint)
            http.setRequestProperty("X-Goog-FieldMask",fields)
            http.outputStream.use { it.write(body.toString().toByteArray()) }
            if (http.responseCode !in 200..299) throw MapsError(http.responseCode)
            return http.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally {
            http.disconnect()
        }
    }

    fun find(query: String, language: String): List<Stop> = GoogleData.places(post(
        "https://places.googleapis.com/v1/places:autocomplete",
        JSONObject().put("input",query).put("languageCode",language).put("regionCode","in"),
        "suggestions.placePrediction.placeId,suggestions.placePrediction.structuredFormat"))

    fun routes(a: Stop,b: Stop,via: Stop?,departure: Instant,language: String): List<Route> {
        val body = GoogleData.request(a,b,via,departure,Instant.now()).put("languageCode",language)
        return GoogleData.routes(post("https://routes.googleapis.com/directions/v2:computeRoutes",
            body,
            "routes.description,routes.distanceMeters,routes.duration,routes.staticDuration,routes.legs.duration," +
                "routes.legs.steps.staticDuration,routes.legs.steps.polyline.geoJsonLinestring"),body.getString("routingPreference")=="TRAFFIC_AWARE")
    }
}

object GoogleData {
    fun places(json: JSONObject): List<Stop> {
        val hits = json.optJSONArray("suggestions") ?: return emptyList()
        return (0 until hits.length()).mapNotNull { i ->
            val prediction = hits.getJSONObject(i).optJSONObject("placePrediction") ?: return@mapNotNull null
            val id = prediction.optString("placeId")
            val format = prediction.optJSONObject("structuredFormat") ?: return@mapNotNull null
            val name = format.optJSONObject("mainText")?.optString("text").orEmpty()
            val area = format.optJSONObject("secondaryText")?.optString("text").orEmpty()
            if (name.isBlank() || id.isBlank()) return@mapNotNull null
            Stop(listOf(name,area).filter { it.isNotBlank() }.joinToString(", "), "place:$id")
        }.distinctBy { it.point }
    }

    private fun waypoint(stop: Stop): JSONObject {
        if (stop.point.startsWith("place:")) return JSONObject().put("placeId",stop.point.removePrefix("place:"))
        val (lat,lon) = stop.point.split(',').map { it.toDouble() }
        return JSONObject().put("location",JSONObject().put("latLng",
            JSONObject().put("latitude",lat).put("longitude",lon)))
    }

    fun request(a: Stop,b: Stop,via: Stop?,departure: Instant,now: Instant): JSONObject =
        JSONObject().put("origin",waypoint(a)).put("destination",waypoint(b))
            .put("travelMode","DRIVE").put("computeAlternativeRoutes",via==null)
            .put("polylineEncoding","GEO_JSON_LINESTRING").put("polylineQuality","HIGH_QUALITY")
            .apply {
                if (via!=null) put("intermediates",JSONArray().put(waypoint(via)))
                // Driving requests cannot send a departure in the past.
                val past = departure.isBefore(now.minusSeconds(60))
                put("routingPreference",if(past) "TRAFFIC_UNAWARE" else "TRAFFIC_AWARE")
                if (departure.isAfter(now.plusSeconds(10))) put("departureTime",departure.toString())
            }

    private fun seconds(obj: JSONObject,key: String) =
        obj.optString(key).removeSuffix("s").toDoubleOrNull()?.takeIf { it.isFinite() && it>0 } ?: 0.0

    private fun scale(edges: List<Leg>,target: Double): List<Leg> {
        val sum = edges.sumOf { it.seconds }
        if (target<=0 || sum<=0) return edges
        return edges.map { it.copy(seconds=it.seconds*target/sum) }
    }

    private fun stepEdges(step: JSONObject): List<Leg> {
        val line = step.optJSONObject("polyline")?.optJSONObject("geoJsonLinestring")
            ?.optJSONArray("coordinates") ?: return emptyList()
        val edges = mutableListOf<Leg>()
        for (i in 1 until line.length()) {
            val a = line.getJSONArray(i-1)
            val b = line.getJSONArray(i)
            val y=a.getDouble(1)
            val x=a.getDouble(0)
            val dy=b.getDouble(1)-y
            val dx=b.getDouble(0)-x
            val length=hypot(dy,dx*cos(Math.toRadians(y+dy/2))) * 111195.0
            if (length>0) edges += Leg.between(y,x,y+dy,x+dx,length)
        }
        // A zero-duration maneuver contributes no travel time.
        val duration = seconds(step,"staticDuration")
        return if(duration>0) scale(edges,duration) else emptyList()
    }

    fun routes(json: JSONObject,traffic: Boolean=false): List<Route> {
        val paths=json.getJSONArray("routes")
        return (0 until paths.length()).mapNotNull { i ->
            val path=paths.getJSONObject(i)
            val legs=path.getJSONArray("legs")
            val edges=(0 until legs.length()).flatMap { j ->
                val leg=legs.getJSONObject(j)
                val steps=leg.getJSONArray("steps")
                val parts=(0 until steps.length()).flatMap { stepEdges(steps.getJSONObject(it)) }
                scale(parts,seconds(leg,"duration"))
            }
            val total=seconds(path,"duration")
            val metres=path.optDouble("distanceMeters")
            if(edges.isEmpty() || total<=0 || !metres.isFinite() || metres<=0) return@mapNotNull null
            Route(path.optString("description"),metres/1000,scale(edges,total),google=true,traffic=traffic,
                baseline=seconds(path,"staticDuration").takeIf { it>0 })
        }.distinctBy { it.legs }.also { require(it.isNotEmpty()) }
    }
}
