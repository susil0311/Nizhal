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
}
