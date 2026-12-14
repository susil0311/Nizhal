package moe.susil.nizhal

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.*

data class Leg(val lat: Double, val lon: Double, val heading: Double, val seconds: Double) {
    companion object {
        fun between(y: Double, x: Double, endY: Double, endX: Double, duration: Double): Leg {
            val lat = (y + endY) / 2
            return Leg(lat, (x + endX) / 2,
                atan2((endX - x) * cos(Math.toRadians(lat)), endY - y), duration)
        }
    }
}

// Signed component of the sunlight direction along the vehicle's right axis.
private fun component(leg: Leg, epoch: Long): Double {
    val t = Instant.ofEpochSecond(epoch).atZone(ZoneOffset.UTC)
    val hour = t.toLocalTime().toSecondOfDay() / 3600.0
    val g = 2 * PI / t.toLocalDate().lengthOfYear() * (t.dayOfYear - 1 + (hour - 12) / 24)
    val eq = 229.18 * (.000075 + .001868*cos(g) - .032077*sin(g) -
        .014615*cos(2*g) - .040849*sin(2*g))
    val dec = .006918 - .399912*cos(g) + .070257*sin(g) - .006758*cos(2*g) +
        .000907*sin(2*g) - .002697*cos(3*g) + .00148*sin(3*g)
    val h = Math.toRadians(hour*15 + leg.lon + eq/4 - 180)
    val p = Math.toRadians(leg.lat)
    if (sin(p)*sin(dec) + cos(p)*cos(dec)*cos(h) <= 0) return 0.0
    val east = -cos(dec)*sin(h)
    val north = cos(p)*sin(dec) - sin(p)*cos(dec)*cos(h)
    return east*cos(leg.heading) - north*sin(leg.heading)
}

class Solar(legs: List<Leg>, start: Long, scheduled: Int = 0) {
    val exposure = DoubleArray(3)
    val timeline = IntArray(24)
    val sides = IntArray(legs.size)
    private val ends = DoubleArray(legs.size)
    val total: Double
    fun displayedMinutes(fraction: Double = 1.0) = (total * fraction / 60).roundToLong()
    val seat get() = when {
        abs(exposure[0] - exposure[1]) < 3 -> 2
        exposure[0] < exposure[1] -> 0
        else -> 1
    }
    fun minutes(side: Int) = total * exposure[side] / 6000
    val best get() = min(minutes(0), minutes(1))
    fun segmentAt(fraction: Double): Int {
        val i = ends.binarySearch(total * fraction)
        return (if (i < 0) -i-1 else i+1).coerceAtMost(ends.lastIndex)
    }

    init {
        val base = legs.sumOf { it.seconds }
        require(base > 0)
        total = if (scheduled > 0) scheduled * 60.0 else base
        val bins = Array(24) { DoubleArray(3) }
        var elapsed = 0.0
        legs.forEachIndexed { index, leg ->
            val seconds = leg.seconds * (total / base)
            val count = ceil(seconds / min(60.0, total / 96)).toInt().coerceAtLeast(1)
            val dt = seconds / count
            repeat(count) { i ->
                val mid = elapsed + dt/2
                val v = component(leg, start + mid.roundToLong())
                val side = when { abs(v) < .08 -> 2; v < 0 -> 0; else -> 1 }
                if (i == count/2) sides[index] = side
                exposure[side] += 100*dt/total
                bins[min(23, (24*mid/total).toInt())][side] += dt
                elapsed += dt
            }
            ends[index] = elapsed
        }
        bins.forEachIndexed { i, b ->
            timeline[i] = when {
                b[2] >= max(b[0], b[1]) -> 2
                b[0] > b[1] -> 0
                else -> 1
            }
        }
    }
}
