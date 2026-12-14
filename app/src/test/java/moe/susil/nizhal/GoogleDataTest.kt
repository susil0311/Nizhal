package moe.susil.nizhal

import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GoogleDataTest {
    @Test fun placeIdsAndGpsPreserveEndpoints() {
        val data=JSONObject("""{"suggestions":[{"placePrediction":{"placeId":"city",
            "structuredFormat":{"mainText":{"text":"Coimbatore"},"secondaryText":{"text":"Tamil Nadu, India"}}}}]}""")
        val city=GoogleData.places(data).single()
        assertEquals("Coimbatore",city.title)
        assertEquals("place:city",city.identity())
        val gps=Stop("Salem","11.65,78.15")
        val now=Instant.parse("2026-12-14T02:00:00Z")
        val trip=GoogleData.request(gps,city,null,now.plusSeconds(3600),now)
        assertEquals("city",trip.getJSONObject("destination").getString("placeId"))
        assertEquals(78.15,trip.getJSONObject("origin").getJSONObject("location").getJSONObject("latLng").getDouble("longitude"),.001)
        assertEquals("2026-12-14T03:00:00Z",trip.getString("departureTime"))
        assertTrue(trip.getBoolean("computeAlternativeRoutes"))
        val past=GoogleData.request(gps,city,Stop("Via","place:stop"),now.minusSeconds(500),now)
        assertFalse(past.has("departureTime"))
        assertFalse(past.getBoolean("computeAlternativeRoutes"))
        assertEquals("TRAFFIC_UNAWARE",past.getString("routingPreference"))
        assertEquals(1,past.getJSONArray("intermediates").length())
    }

    @Test fun routeTimingUsesTrafficAndGeometry() {
        val data=JSONObject("""{"routes":[{"description":"NH544","duration":"10440s","distanceMeters":178900,
            "legs":[{"duration":"10440s","steps":[{"staticDuration":"8000.5s","polyline":{"geoJsonLinestring":
            {"coordinates":[[78,11],[78,11.1],[78,11.1],[78,11.3]]}}}]}]}]}""")
        val route=GoogleData.routes(data).single()
        assertEquals(178.9,route.km,.001)
        assertEquals(2,route.legs.size)
        assertEquals(3480.0,route.legs.first().seconds,.001)
        assertEquals(174L,Solar(route.legs,0L).displayedMinutes())
    }
}
