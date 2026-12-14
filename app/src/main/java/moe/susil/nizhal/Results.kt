package moe.susil.nizhal

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.*
import kotlin.math.*

private val colors = listOf(Color(0xffbc6114),Color(0xff3168ba),Color(0xff96a5b8))

private fun Language.duration(minutes: Double): String {
    if (minutes > 0.0 && minutes < 1.0) return this("<1m","<1நி")
    val n = minutes.roundToInt()
    return (if (n >= 60) "${n/60}" + this("h ","ம ") else "") + "${n%60}" + this("m","நி")
}

@Composable
fun Results(routes: List<Route>, from: Stop, to: Stop, time: LocalDateTime,
            change: (LocalDateTime) -> Unit, close: () -> Unit) {
    val t = LanguageMode.current
    val context = LocalContext.current
    var index by rememberSaveable { mutableIntStateOf(0) }
    var schedules by rememberSaveable { mutableStateOf(IntArray(routes.size)) }
    if (index !in routes.indices) index = 0
    if (schedules.size != routes.size) schedules = IntArray(routes.size)
    val start = time.atZone(ZoneId.systemDefault()).toEpochSecond()
    val route = routes[index]
    val suns by produceState<List<Solar>>(emptyList(),start,schedules,routes) {
        value = emptyList()
        value = withContext(Dispatchers.Default) {
            routes.mapIndexed { i, r -> Solar(r.legs,start,schedules[i]) }
        }
    }
    if (suns.size != routes.size) { Loading(); return }
    val s = suns[index]
    fun shortName(stop: Stop) = stop.name.replace(", Tamil Nadu, India","").removeSuffix(" · Town").removeSuffix(" · City")
    val trip = "${shortName(from)} → ${shortName(to)}"
    fun title(i: Int) = routes[i].summary.let {
        if (it.isBlank()) t("Route ","பாதை ") + (i+1) else t("Via ","வழி ") + it
    }
    fun seat(sun: Solar) = when (sun.seat) {
        0 -> t("Sit left","இடப்பக்கம்")
        1 -> t("Sit right","வலப்பக்கம்")
        else -> t("Either side","இரு பக்கமும்")
    }
    fun stats(i: Int) = "%.1f km".format(routes[i].km)+" · "+t.duration(suns[i].total/60)
    val reason = when {
        s.exposure[2] > 99.99 -> t("No direct side sun expected","பக்கவாட்டு வெயில் இல்லை")
        s.seat == 2 -> t("Similar exposure on both sides","இருபுறமும் ஒரே அளவு வெயில்")
        else -> t.duration(abs(s.minutes(0)-s.minutes(1))) + t(" less sun facing forward"," குறைவான வெயில்")
    }
    Heading(trip)
    Text(time.format(dateFormat))
    Text(title(index),fontSize=14.sp)
    Cabin(s,seat(s))
    Heading(seat(s))
    Text(reason)
    Column(Modifier.fillMaxWidth().background(Sky,RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(if (schedules[index] == 0) t("Driving estimate · no live traffic or bus stops","சாலை மதிப்பீடு · போக்குவரத்து, நிறுத்தங்கள் சேர்க்கப்படவில்லை")
             else t("Your bus schedule","நீங்கள் அளித்த பேருந்து நேரம்"),fontSize=13.sp)
        Heading(stats(index))
        repeat(2) { side ->
            Text((if (side==0) t("Left","இடது") else t("Right","வலது")) +
                " · "+t.duration(s.minutes(side))+" · ${s.exposure[side].roundToInt()}%")
            LinearProgressIndicator(progress={ (s.exposure[side]/100).toFloat() },
                modifier=Modifier.fillMaxWidth(), color=colors[side], trackColor=Color.White)
        }
        if (s.minutes(2) >= .5) Text(t("Little or no side sun · ","பக்கவாட்டு வெயில் குறைவு · ")+t.duration(s.minutes(2)),fontSize=14.sp)
        Text(t("Sunlight timeline","வெயில் நேரம்"))
        Row { s.timeline.forEach { Box(Modifier.weight(1f).height(16.dp).background(colors[it])) } }
        Text(time.format(clock)+" → "+time.plusMinutes(s.displayedMinutes()).format(dateFormat))
        Text(t("Orange · left sun   Blue · right sun   Grey · little","ஆரஞ்சு · இடது   நீலம் · வலது   சாம்பல் · குறைவு"),fontSize=13.sp)
    }
    var editing by remember { mutableStateOf(false) }
    Action(t("Adjust bus travel time","பேருந்து நேரத்தை மாற்று")+" · "+t.duration(s.total/60)) { editing=true }
    if (editing) {
        val initial = (s.total/60).roundToInt()
        var hours by rememberSaveable { mutableStateOf((initial/60).toString()) }
        var mins by rememberSaveable { mutableStateOf((initial%60).toString()) }
        val minutes = scheduleMinutes(hours,mins)
        fun applyTime(n: Int) {
            schedules = schedules.copyOf().also { it[index]=n }
            editing=false
        }
        AlertDialog(onDismissRequest={editing=false}, title={ Text(t("Bus travel time","பேருந்து பயண நேரம்")) },
            text={
                Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(t("Include stops in the total for this route.","நிறுத்த நேரத்தையும் சேர்க்கவும்."))
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(hours,{hours=it},Modifier.weight(1f),singleLine=true,
                            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
                            label={ Text(t("Hours","மணி")) })
                        OutlinedTextField(mins,{mins=it},Modifier.weight(1f),singleLine=true,
                            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
                            label={ Text(t("Minutes","நிமிடம்")) })
                    }
                    if (minutes != null) Text(t("Arrive ","வருகை ")+time.plusMinutes(minutes.toLong()).format(dateFormat))
                    else Text(t("Enter 1 minute to 48 hours, with minutes under 60.","1 நிமிடம் முதல் 48 மணி வரை உள்ளிடவும்."))
                }
            },
            confirmButton={ TextButton(enabled=minutes!=null,onClick={minutes?.let { applyTime(it) }}) { Text(t("Apply","மாற்று")) } },
            dismissButton={ TextButton(onClick={applyTime(0)}) { Text(t("Use road estimate","சாலை மதிப்பீடு")) } })
    }
    Trace(route,s,time)
    if (routes.size > 1) {
        Heading(t("Compare routes","பாதைகளை ஒப்பிடு"))
        val least = suns.minOf { it.best.roundToInt() }
        routes.forEachIndexed { i,_ ->
            val best = suns[i].best.roundToInt()==least && suns.any { it.best.roundToInt()>least }
            Action((if (best) t("Least sun · ","குறைந்த வெயில் · ") else "")+title(i)+" · "+seat(suns[i])+
                "\n"+stats(i)+" · "+t.duration(suns[i].best)+t(" sun"," வெயில்"),if(i==index) Gold else Sky) { index=i }
        }
    }
    Action(t("Share result","பகிர்"),Navy) {
        val report = listOf(trip,time.format(dateFormat),title(index),stats(index),seat(s),reason,
            t("Left ","இடது ")+t.duration(s.minutes(0)),t("Right ","வலது ")+t.duration(s.minutes(1)),"Nizhal").joinToString("\n")
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT,report),null))
    }
    Action(t("Edit trip","மாற்று"),click=close)
    Heading(t("When to leave","புறப்படும் நேரம்"))
    key(s) {
        val choices by produceState<List<Solar>>(emptyList()) {
            value = withContext(Dispatchers.Default) {
                listOf(s) + (1..6).map { ensureActive(); Solar(route.legs,start+1800L*it,schedules[index]) }
            }
        }
        if (choices.isEmpty()) CircularProgressIndicator()
        else {
            val best = choices.indices.minBy { choices[it].best.roundToInt() }
            val saved = s.best.roundToInt()-choices[best].best.roundToInt()
            Text(if(saved==0) t("Your departure is among the best.","தேர்ந்த நேரம் சிறந்தது.")
                else time.plusMinutes(best*30L).format(clock)+" · "+t.duration(saved.toDouble())+t(" less sun"," குறைவான வெயில்"))
            choices.forEachIndexed { i, alt ->
                val at = time.plusMinutes(i*30L)
                val day = if (at.toLocalDate()==time.toLocalDate()) "" else " +1"
                Action(at.format(clock)+day+" · "+seat(alt)+" · "+t.duration(alt.best),if (i==best) Gold else Sky) { change(at) }
            }
        }
    }
    Text(t("Clear skies and driving times assumed. Stops and clouds can change exposure.","பேருந்து நிறுத்தங்கள் மற்றும் மேகங்கள் கணிப்பை மாற்றலாம்."))
    TextButton(onClick={ context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/copyright"))) }) {
        Text("© OpenStreetMap contributors")
    }
}

@Composable
private fun Trace(route: Route, s: Solar, time: LocalDateTime) {
    val t = LanguageMode.current
    var progress by remember(s) { mutableFloatStateOf(0f) }
    val cursor = s.segmentAt(progress.toDouble())
    val points = remember(route) {
        val scale = cos(Math.toRadians(route.legs.first().lat))
        val x = route.legs.map { it.lon*scale }
        val y = route.legs.map { -it.lat }
        val midX = (x.max()+x.min())/2
        val midY = (y.max()+y.min())/2
        val span = max(x.max()-x.min(),y.max()-y.min()).coerceAtLeast(.000001)
        x.indices.map { Offset(((x[it]-midX)/span).toFloat(),((y[it]-midY)/span).toFloat()) }
    }
    Heading(t("Sun along the route","பாதையில் வெயில்"))
    Text(t("Drag the slider to follow your trip · ↑ North","நேரத்தை நகர்த்திப் பாருங்கள் · ↑ வடக்கு"))
    Canvas(Modifier.fillMaxWidth().height(228.dp).background(Sky,RoundedCornerShape(20.dp))) {
        fun at(i:Int) = center + points[i]*(size.minDimension-40.dp.toPx())
        for(i in 1..points.lastIndex) drawLine(colors[s.sides[i]],at(i-1),at(i),4.dp.toPx(),StrokeCap.Round)
        drawCircle(Color(0xff008265),7.dp.toPx(),at(0))
        drawCircle(Navy,7.dp.toPx(),at(points.lastIndex))
        drawCircle(Color.White,11.dp.toPx(),at(cursor))
        drawCircle(Gold,8.dp.toPx(),at(cursor))
    }
    val light = when(s.sides[cursor]) {
        0 -> t("Sun on left","இடப்புற வெயில்")
        1 -> t("Sun on right","வலப்புற வெயில்")
        else -> t("Little side sun","குறைந்த வெயில்")
    }
    Text(time.plusMinutes(s.displayedMinutes(progress.toDouble())).format(clock)+" · "+light)
    Slider(progress,{progress=it},Modifier.semantics { contentDescription=t("Journey progress","பயண முன்னேற்றம்") })
    Text(t("Green start · Navy finish · Yellow marker","பச்சை தொடக்கம் · நீலம் முடிவு · மஞ்சள் இடம்"),fontSize=13.sp)
}

@Composable
private fun Cabin(s: Solar, description: String) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.88f).clip(RoundedCornerShape(22.dp))
        .semantics { contentDescription=description }) {
        val dim = s.exposure[2]>99.99
        val w = size.width/360
        val h = size.height/192
        fun p(x: Number,y: Number) = Offset(x.toFloat()*w,y.toFloat()*h)
        fun shape(color: Color,vararg xy: Int) {
            val path = Path()
            path.moveTo(xy[0]*w,xy[1]*h)
            for (i in 2 until xy.size step 2) path.lineTo(xy[i]*w,xy[i+1]*h)
            path.close()
            drawPath(path,color)
        }
        drawRect(Brush.verticalGradient(if(dim) listOf(Navy,Color(0xff586e98))
            else listOf(Color(0xff69b8df),Color(0xffffecca)),endY=110*h))
        shape(Color(0xff7693aa),0,80,36,69,86,94,118,82,180,102,238,83,294,95,360,70,360,136,0,136)
        shape(Color(0xff476481),0,96,47,89,88,104,137,98,215,110,290,84,360,100,360,145,0,145)
        drawRect(Navy,p(0,113),Size(360*w,79*h))
        shape(Color(0xff496482),141,113,219,113,261,192,99,192)
        shape(Navy,0,0,360,0,224,68,136,68)
        shape(Color(0xff658299),61,0,299,0,211,60,149,60)
        shape(Color(0xffb3c7d4),96,0,264,0,205,55,155,55)
        repeat(2) { side ->
            fun x(a:Int) = if(side==0) a else 360-a
            val sunny = s.seat!=2 && side!=s.seat
            drawLine(Navy,p(x(0),6),p(x(140),66),10*w)
            drawLine(Navy,p(x(0),137),p(x(140),116),16*w)
            for (a in listOf(8,69,109,140)) drawLine(Navy,p(x(a),a*.4+8),p(x(a),134-a*.14),6*w)
            if (sunny) {
                val sun = p(x(42),80)
                drawCircle(Brush.radialGradient(listOf(Color.White,Gold.copy(alpha=.65f),Color.Transparent),
                    sun,108*w),108*w,sun)
                drawCircle(Color.White,12*w,sun)
                shape(Gold.copy(alpha=.28f),x(20),93,x(64),90,x(252),192,x(161),192)
            }
            repeat(4) { i ->
                val k = .42f+i*i*.098f
                val pos = p(x(131-i*i*8),105+i*i*4)
                fun cushion(color:Color, half:Int, top:Int, height:Int) {
                    drawRoundRect(color,pos+p(-half*k,top*k),Size(half*2*k*w,height*k*h),CornerRadius(8*k*w))
                }
                cushion(Color(0xffcadbe2),41,-9,64)
                cushion(if(sunny) Color(0xffb16c3c) else Color(0xff315377),39,-7,64)
                cushion(if(sunny) Color(0xfff5be7b) else Color(0xff6c91b4),25,-7,13)
                cushion(Navy.copy(alpha=.3f),27,15,27)
            }
        }
        if (s.seat!=2) {
            val x = if(s.seat==0) 59 else 301
            drawCircle(Color.White,15*w,p(x,152))
            drawLine(Navy,p(x-6,152),p(x-1,157),3*w,StrokeCap.Round)
            drawLine(Navy,p(x-1,157),p(x+7,147),3*w,StrokeCap.Round)
        }
    }
}
