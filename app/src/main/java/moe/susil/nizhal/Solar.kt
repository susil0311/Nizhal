package moe.susil.nizhal

import kotlin.math.*

data class Leg(val lat: Double, val lon: Double, val heading: Double, val seconds: Double, val dy: Double = 0.0, val dx: Double = 0.0) {
    companion object {
        fun between(y: Double, x: Double, endY: Double, endX: Double, duration: Double): Leg {
            val lat = (y + endY) / 2
            return Leg(lat, (x + endX) / 2,
                atan2((endX - x) * cos(Math.toRadians(lat)), endY - y), duration, endY-y, endX-x)
        }
    }
}

// Signed component of the sunlight direction along the vehicle's right axis.
private fun component(leg: Leg, epoch: Long, fraction: Double): Double {
    // Julian centuries from J2000, apparent solar longitude and equation of time.
    val t = (epoch / 86400.0 - 10957.5) / 36525.0
    val l = Math.toRadians((280.46646 + t*(36000.76983 + .0003032*t)) % 360)
    val m = Math.toRadians(357.52911 + t*(35999.05029 - .0001537*t))
    val e = .016708634 - t*(.000042037 + .0000001267*t)
    val c = sin(m)*(1.914602 - t*(.004817 + .000014*t)) +
        sin(2*m)*(.019993 - .000101*t) + sin(3*m)*.000289
    val omega = Math.toRadians(125.04 - 1934.136*t)
    val lambda = l + Math.toRadians(c - .00569 - .00478*sin(omega))
    val eps = Math.toRadians(23.43929111 - t*(46.815 + t*(.00059 - .001813*t))/3600 + .00256*cos(omega))
    val dec = asin(sin(eps)*sin(lambda))
    val y = tan(eps/2).pow(2)
    val eq = y*sin(2*l) - 2*e*sin(m) + 4*e*y*sin(m)*cos(2*l) -
        .5*y*y*sin(4*l) - 1.25*e*e*sin(2*m)
    val h = Math.toRadians(Math.floorMod(epoch,86400L)/240.0 + leg.lon + leg.dx*(fraction-.5) - 180) + eq
    val p = Math.toRadians(leg.lat + leg.dy*(fraction-.5))
    if (sin(p)*sin(dec) + cos(p)*cos(dec)*cos(h) <= 0) return 0.0
    val east = -cos(dec)*sin(h)
    val north = cos(p)*sin(dec) - sin(p)*cos(dec)*cos(h)
    return east*cos(leg.heading) - north*sin(leg.heading)
}

class Solar(legs: List<Leg>, start: Long, scheduled: Int = 0) {
    // Each interval represents its longest exposure category.
    val timeline = IntArray(48) { 2 }
    val exposure = DoubleArray(3)
    val total: Double
    fun displayedMinutes() = (total / 60).roundToLong()
    val seat get() = when {
        abs(minutes(0)-minutes(1)) <= min(15.0,max(2.0,total/600)) -> 2
        exposure[0] < exposure[1] -> 0
        else -> 1
    }
    fun minutes(side: Int) = total * exposure[side] / 6000
    // Largest remainders keep rounded left + right + neither equal to the displayed trip.
    val displayTimes by lazy {
        val exact = DoubleArray(3) { minutes(it) }
        val values = IntArray(3) { exact[it].toInt() }
        val remaining = (displayedMinutes().toInt() - values.sum()).coerceIn(0,3)
        exact.indices.sortedByDescending { exact[it] - values[it] }.take(remaining).forEach { values[it]++ }
        values
    }
    val best get() = min(minutes(0), minutes(1))

    init {
        val base = legs.sumOf { it.seconds }
        require(base > 0)
        total = if (scheduled > 0) scheduled * 60.0 else base
        val bins = Array(timeline.size) { DoubleArray(3) }
        val width = total / timeline.size
        var elapsed = 0.0
        legs.forEach { leg ->
            val seconds = leg.seconds * (total / base)
            val count = ceil(seconds / min(5.0, total / 288)).toInt().coerceAtLeast(1)
            val dt = seconds / count
            repeat(count) { sample ->
                val mid = elapsed + dt/2
                val v = component(leg, start + mid.roundToLong(),(sample+.5)/count)
                val side = when { abs(v) < .08 -> 2; v < 0 -> 0; else -> 1 }
                exposure[side] += 100*dt/total
                val end = elapsed + dt
                val first = (elapsed / width).toInt()
                val last = min(timeline.lastIndex, (end / width).toInt())
                for (bin in first..last) {
                    bins[bin][side] += min(end,(bin+1)*width) - max(elapsed,bin*width)
                }
                elapsed = end
            }
        }
        bins.forEachIndexed { i, times -> timeline[i] = times.indices.maxBy { times[it] } }
    }
}
