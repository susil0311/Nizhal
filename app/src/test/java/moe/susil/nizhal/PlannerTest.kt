package moe.susil.nizhal

import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.time.Instant

class PlannerTest {
    private val assets = File("src/main/assets")
    private val morning = Instant.parse("2026-03-21T02:30:00Z").epochSecond
    private val north = Leg.between(12.0,80.0,13.0,80.0,3600.0)
    private val south = Leg.between(13.0,80.0,12.0,80.0,3600.0)

    @Test fun daylight() {
        assertEquals(0, Solar(listOf(north), morning).seat)
        assertEquals(1, Solar(listOf(south), morning).seat)
        assertEquals(1, Solar(listOf(north), morning+28800).seat)
        assertEquals(2, Solar(listOf(north), morning+50400).seat)
    }

    @Test fun turnAndSchedule() {
        val s = Solar(listOf(north,south), morning, 180)
        assertEquals(10800.0,s.total,.001)
        assertEquals(listOf(0,1,1), listOf(0.0,.5,1.0).map(s::segmentAt))
        assertEquals(2,s.seat)
        assertArrayEquals(intArrayOf(1,0),s.sides)
        assertEquals(1,s.timeline.first())
        assertEquals(0,s.timeline.last())
        assertEquals(100.0,s.exposure.sum(),.001)
    }

    @Test fun citySearch() {
        val p = Places(File(assets,"india.tsv").inputStream())
        for (q in listOf("ch","Chenn","chennai"," Chennai ","சென்னை","Madras","Chennai, Tamil Nadu"))
            assertEquals("13.08784,80.27847",p.find(q).first().point)
        for (city in listOf("Madurai","Salem","Coimbatore"))
            assertTrue(p.find(city).first().name.startsWith(city))
        assertEquals("80.0,13.0",p.find("13, 80").single().coordinates())
    }

    @Test fun bundledTrips() {
        for ((index,city) in listOf("salem","coimbatore").withIndex()) {
            val routes = Road.parse(File(assets,"$city.json").readText())
            assertEquals(3,routes.size)
            for (r in routes) {
                assertEquals(1-index,Solar(r.legs,Instant.parse("2026-12-15T08:50:00Z").epochSecond).seat)
                assertEquals(2,Solar(r.legs,Instant.parse("2026-12-13T13:46:00Z").epochSecond).seat)
            }
        }
    }

    @Test fun completeRoadTimeAndBusOverride() {
        val route = Road.parse(File(assets,"salem.json").readText()).first()
        assertEquals(7996.0, Solar(route.legs,morning).total,.001)
        assertEquals(185, scheduleMinutes("3","05"))
        assertEquals(11100.0, Solar(route.legs,morning,185).total,.001)
        assertNull(scheduleMinutes("1","60"))
        assertNull(scheduleMinutes("48","1"))
        assertNull(scheduleMinutes("","0"))
        assertEquals(45,scheduleMinutes("","45"))
    }

    @Test fun onlineLandmarksAndCoordinateOrder() {
        val response = """{"features":[
            {"properties":{"name":"Central","countrycode":"US"},"geometry":{"coordinates":[-75,42]}},
            {"properties":{"name":"Chennai Central","locality":"Periamet","countrycode":"IN"},
             "geometry":{"coordinates":[80.274102,13.0845528]}},
            {"properties":{},"geometry":{"coordinates":[23,200]}}
        ]}"""
        val stops = OnlinePlaces.parse(response)
        assertEquals(2,stops.size)
        assertEquals("Chennai Central, Periamet", stops.first().name)
        assertEquals("13.0845528,80.274102", stops.first().point)
        assertEquals("80.274102,13.0845528", stops.first().coordinates())
    }

    @Test fun townsOutrankDistrictsWithIdenticalNames() {
        for ((name,type) in listOf("Namakkal" to "town", "Salem" to "city")) {
            val raw = """{"features":[
                {"properties":{"type":"county","name":"$name","countrycode":"IN","extra":{"admin_level":"5"}},
                 "geometry":{"coordinates":[78.118604,11.3033889]}},
                {"properties":{"type":"city","osm_value":"$type","name":"$name","countrycode":"IN"},
                 "geometry":{"coordinates":[78.16787,11.2191692]}}
            ]}"""
            val stops = OnlinePlaces.parse(raw,name.lowercase())
            assertEquals("11.2191692,78.16787",stops.first().point)
            assertTrue(stops.first().name.endsWith(type, ignoreCase = true))
            assertTrue(stops.last().name.endsWith("District"))
        }
    }

    @Test fun arrivalMatchesDisplayedTripDuration() {
        val sun = Solar(listOf(north.copy(seconds=2994.5)), morning)
        assertEquals(50L, sun.displayedMinutes())
        assertEquals(50L, sun.displayedMinutes(1.0))
        assertEquals(0L, sun.displayedMinutes(0.0))
    }
}
