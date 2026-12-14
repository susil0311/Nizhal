package moe.susil.nizhal

import org.junit.Test
import org.junit.Assert.*
import java.time.Instant

class PlannerTest {
    private val morning = Instant.parse("2026-03-21T02:30:00Z").epochSecond
    private val north = Leg.between(12.0,80.0,13.0,80.0,3600.0)
    private val south = Leg.between(13.0,80.0,12.0,80.0,3600.0)

    @Test fun timelineTracksBothDirectionsAndSchedule() {
        for (duration in listOf(0, 90)) {
            val solar = Solar(listOf(north, south), morning, duration)
            assertEquals(1, solar.timeline.first())
            assertEquals(0, solar.timeline.last())
            assertTrue(solar.timeline.all { it in 0..2 })
        }
        assertTrue(Solar(listOf(north), morning+50400).timeline.all { it == 2 })
    }

    @Test fun daylight() {
        assertEquals(0, Solar(listOf(north), morning).seat)
        assertEquals(1, Solar(listOf(south), morning).seat)
        assertEquals(1, Solar(listOf(north), morning+28800).seat)
        assertEquals(2, Solar(listOf(north), morning+50400).seat)
    }

    @Test fun turnAndSchedule() {
        val s = Solar(listOf(north,south), morning, 180)
        assertEquals(10800.0,s.total,.001)
        assertEquals(2,s.seat)
        assertEquals(100.0,s.exposure.sum(),.001)
    }

    @Test fun coordinatesAndSchedule() {
        assertEquals("80.0,13.0",Stop.coordinateInput("13, 80")!!.coordinates())
        assertNull(Stop.coordinateInput("91,0"))
        assertEquals(185, scheduleMinutes("3","05"))
        assertEquals(11100.0, Solar(listOf(north),morning,185).total,.001)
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
    }

    @Test fun viaRouteUsesBothLegsAndFullDuration() {
        val raw = """{"routes":[{"distance":12000,"duration":600,
            "geometry":{"coordinates":[[78,11],[78,11.1],[78.1,11.1]]},"legs":[
            {"steps":[{"name":"Old Road","distance":2000}],"annotation":{"duration":[80]},"duration":100},
            {"steps":[{"name":"Main Road","ref":"NH44","distance":10000}],"annotation":{"duration":[450]},"duration":500}]}]}"""
        val route = Road.parse(raw).single()
        assertEquals("Main Road (NH44)",route.summary)
        assertEquals(listOf(100.0,500.0),route.legs.map { it.seconds })
    }

    @Test fun alternativesShowDifferentRoads() {
        fun path(ref:String,y:Double) = """{"distance":50000,"duration":2900,
            "geometry":{"coordinates":[[78,11],[78,$y],[78,11.6]]},"legs":[
            {"steps":[{"ref":"NH38","distance":30000},{"ref":"$ref","distance":20000}],
            "annotation":{"duration":[1300,1600]}}]}"""
        val a=path("NH32",11.2)
        val b=path("NH785",11.3)
        val routes=Road.parse("""{"routes":[$a,$b,$a]}""")
        assertEquals(listOf("NH38 · NH32","NH38 · NH785"),routes.map { it.summary })
        assertEquals(1,Road.parse("""{"routes":[$a]}""").size)
    }

    @Test fun combineViaAndRejectDistantSnaps() {
        val r = Route("NH44", 20.0, listOf(north))
        val combined = Road.via(r,r,Stop("Rasipuram, India","11.46,78.18"))
        assertEquals("Rasipuram",combined.via)
        assertEquals("NH44",combined.summary)
        assertEquals(40.0,combined.km,.01)
        assertEquals(2,combined.legs.size)
        assertThrows(IllegalArgumentException::class.java) {
            Road.parse("""{"waypoints":[{"distance":13.4},{"distance":20348.6}]}""")
        }
    }

    @Test fun roundedExposureAccountsForTheWholeTrip() {
        for (seconds in listOf(91.0, 2994.5, 7181.0)) {
            val legs = listOf(north.copy(seconds=seconds/2),south.copy(seconds=seconds/2))
            for (start in listOf(morning, morning+50400)) {
                val sun = Solar(legs,start)
                assertEquals(sun.displayedMinutes(),sun.displayTimes.sum().toLong())
                assertTrue(sun.displayTimes.all { it >= 0 })
            }
        }
    }

    @Test fun maneuverTimesAndRoadDistanceArePreserved() {
        val raw = """{"routes":[{"distance":1725,"duration":180,
          "geometry":{"coordinates":[[78,11],[78,11.01],[78.01,11.01]]},
          "legs":[{"duration":180,"annotation":{"duration":[60,60]},"steps":[
              {"duration":110,"geometry":{"coordinates":[[78,11],[78,11.01]]}},
              {"duration":70,"geometry":{"coordinates":[[78,11.01],[78.01,11.01]]}}
          ]}]}]}"""
        val r = Road.parse(raw).single()
        assertEquals(1.725,r.km,.0001)
        assertEquals(110.0,r.legs.first().seconds,.001)
        assertEquals(70.0,r.legs.last().seconds,.001)
    }

    @Test fun salemCityPrecedesForeignAndDuplicateMatches() {
        fun city(code:String,lat:Double) = """{"properties":{"type":"city","name":"Salem","countrycode":"$code"},
            "geometry":{"coordinates":[78.15,$lat]}}"""
        val hits = OnlinePlaces.parse("""{"features":[${city("US",42.0)},${city("IN",11.65)},${city("IN",11.65001)}]}""","Salem")
        assertEquals(2,hits.size)
        assertEquals("11.65,78.15",hits.first().point)
    }

    @Test fun cityLabelOmitsSubdivisionWithoutMovingTheStop() {
        val raw = """{"features":[{"properties":{"type":"city","osm_value":"city",
            "name":"Coimbatore","county":"Coimbatore North","locality":"Gandhipuram",
            "state":"Tamil Nadu","country":"India","countrycode":"IN"},
            "geometry":{"coordinates":[76.95,11.01]}}]}"""
        val city = OnlinePlaces.parse(raw,"Coimbatore").single()
        assertEquals("Coimbatore", city.title)
        assertEquals("Coimbatore, Tamil Nadu, India", city.subtitle)
        assertEquals("76.95,11.01", city.coordinates())
        val station = Stop("Coimbatore North, Tatabad, Coimbatore · Railway station")
        assertEquals("Railway station · Tatabad, Coimbatore",station.subtitle)
        assertEquals("11.01,76.95",Stop("11.01,76.95").title)
    }
}
