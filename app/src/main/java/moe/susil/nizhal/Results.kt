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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.*
import java.time.*
import kotlin.math.*

private fun Language.duration(minutes: Double): String {
    if (minutes > 0.0 && minutes < 1.0) return this("<1m","<1நி")
    val n = minutes.roundToInt()
    return (if (n >= 60) "${n/60}" + this("h ","ம ") else "") + "${n%60}" + this("m","நி")
}

@Composable
fun Results(routes: List<Route>, from: Stop, to: Stop, time: LocalDateTime,
            via: Stop, chooseVia: () -> Unit, close: () -> Unit, scrollUp: () -> Unit) {
    val t = LanguageMode.current
    val context = LocalContext.current
    var index by rememberSaveable { mutableIntStateOf(routes.indexOfFirst { it.via.isNotBlank() }.coerceAtLeast(0)) }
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
    fun title(i: Int): String {
        val r=routes[i]
        val road=listOf(r.via,r.summary).filter { it.isNotBlank() }.joinToString(" · ")
        return if(road.isBlank()) t("Route ","பாதை ")+(i+1) else t("Via ","வழி ")+road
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
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Heading(trip)
        Text(time.format(dateFormat),color=Muted)
        Text(title(index),fontWeight=FontWeight.Medium)
    }
    if(via.point.isNotBlank() && routes.none { it.via.isNotBlank() }) {
        Text(t("Could not route via ","வழியாகப் பாதை கிடைக்கவில்லை · ")+via.name+
            t(". Showing direct options.",". நேரடி வழிகள் மட்டும்."),color=MaterialTheme.colorScheme.error)
    }
    Cabin(s,seat(s))
    Text(seat(s),fontSize=32.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
    Text(reason,color=Muted,textAlign=TextAlign.Center)
    var editing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().border(1.dp,Line,RoundedCornerShape(20.dp)).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(15.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
            verticalAlignment=Alignment.CenterVertically) {
            Text(t("Trip details","பயண விவரங்கள்"),fontWeight=FontWeight.Bold)
            TextButton(onClick={editing=true}) { Text(t("Edit duration","நேரம் மாற்று")) }
        }
        Row {
            Metric(Modifier.weight(1f),t("Distance","தூரம்"),"%.1f km".format(route.km))
            Metric(Modifier.weight(1f),t("Duration","பயண நேரம்"),t.duration(s.total/60))
        }
        Row {
            Metric(Modifier.weight(1f),t("Left exposure","இடப்புற வெயில்"),t.duration(s.minutes(0)))
            Metric(Modifier.weight(1f),t("Right exposure","வலப்புற வெயில்"),t.duration(s.minutes(1)))
        }
        HorizontalDivider(color=Line)
        val arrival=time.plusMinutes(s.displayedMinutes())
        Text((if (schedules[index]==0) t("Estimated arrival","வருகை மதிப்பீடு") else t("Scheduled arrival","வருகை நேரம்"))+
            " · "+arrival.format(if(arrival.toLocalDate()==time.toLocalDate()) clock else dateFormat),color=Muted,fontSize=14.sp)
    }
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
    if(routes.size>1) {
        Text(t("Routes","பாதைகள்"),Modifier.fillMaxWidth(),fontSize=20.sp,fontWeight=FontWeight.Bold)
        routes.forEachIndexed { i,_ ->
            val active=i==index
            val shape=RoundedCornerShape(16.dp)
            Row(Modifier.fillMaxWidth().clip(shape).background(if(active) Color(0xfffff8e2) else Paper)
                .border(if(active) 2.dp else 1.dp,if(active) Color(0xffdfac24) else Line,shape)
                .clickable { index=i; scrollUp() }.semantics { selected=active }.padding(15.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(title(i),fontWeight=FontWeight.SemiBold)
                    Text(stats(i),color=Muted,fontSize=14.sp)
                }
                Text(seat(suns[i]),fontSize=14.sp,fontWeight=FontWeight.Medium,modifier=Modifier.widthIn(max=100.dp))
            }
        }
    } else Text(t("One route found","ஒரு பாதை கிடைத்தது"),color=Muted)
    TextButton(onClick=chooseVia) { Text(t("Compare via another stop","வேறு வழியிடம் தேர்வு செய்க")) }
    Action(t("Share result","பகிர்"),Navy) {
        val report = listOf(trip,time.format(dateFormat),title(index),stats(index),seat(s),reason,
            t("Left ","இடது ")+t.duration(s.minutes(0)),t("Right ","வலது ")+t.duration(s.minutes(1)),"Nizhal").joinToString("\n")
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT,report),null))
    }
    Action(t("Plan another trip","மற்றொரு பயணம்"),Color.White,click=close)
    Text(t("Driving estimate without live traffic. Weather and stops can change exposure.",
        "போக்குவரத்து சேர்க்கப்படவில்லை. வானிலையும் நிறுத்தங்களும் வெயில் நேரத்தை மாற்றலாம்."),color=Muted,fontSize=13.sp)
    TextButton(onClick={ context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/copyright"))) }) {
        Text("© OpenStreetMap contributors")
    }
}

@Composable
private fun Metric(modifier: Modifier,label: String,value: String) {
    Column(modifier) {
        Text(label,color=Muted,fontSize=14.sp)
        Text(value,fontWeight=FontWeight.SemiBold,fontSize=19.sp)
    }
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
