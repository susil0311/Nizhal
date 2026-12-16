package moe.susil.nizhal

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class JourneyTest {
    private val leg=Leg.between(11.0,78.0,11.1,78.0,600.0)
    private val path=Route("Road",22.0,listOf(leg,Leg.between(11.1,78.0,11.1,78.1,600.0)))
    @Test fun progressAndReroute() {
        val p=path.project(11.05,78.0)
        assertEquals(0,p.index)
        assertEquals(900.0,path.remaining(p).sumOf { it.seconds },.001)
        assertTrue(path.project(11.05,78.02).metres>150)
        assertTrue(path.remaining(path.project(11.1,78.1)).sumOf { it.seconds }<.01)
    }
    @Test fun sunriseAndSunset() {
        val north=leg.copy(seconds=7200.0)
        for(hour in listOf("2026-03-21T00:00:00Z","2026-03-21T12:00:00Z")) {
            val s=Solar(listOf(north),Instant.parse(hour).epochSecond)
            assertTrue(s.minutes(2) in 15.0..105.0)
            assertEquals(120,s.displayTimes.sum())
        }
    }
    @Test fun meaningfulTurn() {
        val start=Instant.parse("2026-03-21T02:30:00Z").epochSecond
        val s=Solar(listOf(leg,leg.copy(heading=Math.PI)),start)
        assertEquals(2,s.seat)
        assertEquals(600L to 0,s.switches().single())
    }
}
