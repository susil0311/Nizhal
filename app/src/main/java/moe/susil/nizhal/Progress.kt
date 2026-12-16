package moe.susil.nizhal

import kotlin.math.*

data class Progress(val index:Int,val fraction:Double,val metres:Double)

fun Route.project(lat:Double,lon:Double,first:Int=0):Progress {
    val scale=cos(Math.toRadians(lat))
    var best=Progress(first,0.0,Double.MAX_VALUE)
    for(i in first..legs.lastIndex) {
        val e=legs[i]
        val x=(lon-e.lon+e.dx/2)*scale
        val y=lat-e.lat+e.dy/2
        val u=e.dx*scale
        val v=e.dy
        val f=((x*u+y*v)/max(1e-18,u*u+v*v)).coerceIn(0.0,1.0)
        val distance=hypot(x-f*u,y-f*v)*111195
        if(distance<best.metres) best=Progress(i,f,distance)
    }
    return best
}

fun Route.remaining(p:Progress):List<Leg> = buildList {
    val e=legs[p.index]
    val k=1-p.fraction
    if(k>0) add(e.copy(lat=e.lat+e.dy*p.fraction/2,lon=e.lon+e.dx*p.fraction/2,
        seconds=e.seconds*k,dy=e.dy*k,dx=e.dx*k))
    addAll(legs.subList(p.index+1,legs.size))
}

// Ignore momentary changes at bends. Times represent approximate timeline intervals.
fun Solar.switches():List<Pair<Long,Int>> = buildList {
    var previous=-1
    var i=0
    while(i<timeline.size) {
        val side=timeline[i]
        val start=i
        while(i<timeline.size && timeline[i]==side) i++
        if(side!=2 && (i-start)*total/timeline.size>=120) {
            if(previous>=0 && previous!=side) add((start*total/timeline.size).roundToLong() to side)
            previous=side
        }
    }
}
