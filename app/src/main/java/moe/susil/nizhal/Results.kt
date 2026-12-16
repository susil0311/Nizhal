package moe.susil.nizhal

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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

private fun Route.distanceLabel() = if (km < 1) "${(km*1000).roundToInt()} m" else "%.1f km".format(km)

private fun Language.exposureTime(s: Solar, side: Int) =
    if (s.total < 60) "${(s.minutes(side)*60).roundToInt()}" + this("s","வி")
    else duration(s.displayTimes[side].toDouble())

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
    val trip = if (from.title == to.title) "${from.name} → ${to.name}" else "${from.title} → ${to.title}"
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
    fun stats(i: Int) = routes[i].distanceLabel()+" · "+t.duration(suns[i].total/60)
    val reason = when {
        s.exposure[2] > 99.99 -> t("No direct side sun expected","பக்கவாட்டு வெயில் இல்லை")
        s.seat == 2 -> t("Similar exposure on both sides","இருபுறமும் ஒரே அளவு வெயில்")
        else -> t.duration(abs(s.minutes(0)-s.minutes(1))) + t(" less sun facing forward"," குறைவான வெயில்")
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        if (googleEnabled) Text("Google Maps",color=Muted,fontSize=14.sp)
        Heading(trip)
        Text(time.format(dateFormat),color=Muted)
        Text(title(index),fontWeight=FontWeight.Medium)
    }
    if(via.point.isNotBlank() && routes.none { it.via.isNotBlank() }) {
        Text(t("Could not route via ","வழியாகப் பாதை கிடைக்கவில்லை · ")+via.name+
            t(". Showing direct options.",". நேரடி வழிகள் மட்டும்."),color=MaterialTheme.colorScheme.error)
    }
    CabinBanner(s.seat)
    Text(seat(s),fontSize=32.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
    Text(reason,color=Muted,textAlign=TextAlign.Center)
    SeatComparison(s,time)
    val changes=remember(s) { s.switches() }
    if(changes.isNotEmpty()) {
        var expanded by remember(s) { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().background(Paper,RoundedCornerShape(22.dp)).padding(16.dp)) {
            Text(t("Sun changes sides · approximate","வெயில் பக்கம் மாறும் நேரம்"),fontWeight=FontWeight.Bold)
            changes.take(if(expanded) changes.size else 3).forEach { (offset,side) ->
                Text(time.plusSeconds(offset).format(if(s.total>=86400) dateFormat else clock)+"  ·  "+
                    if(side==0) t("Sun on left","இடப்புற வெயில்") else t("Sun on right","வலப்புற வெயில்"))
            }
            if(changes.size>3) TextButton(onClick={ expanded=!expanded }) {
                Text(if(expanded) t("Less","சுருக்கு") else t("Show all","அனைத்தும்"))
            }
        }
    }
    key(index) { Journey(route,to,schedules[index]) }
    var editing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(Paper,RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(15.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
            verticalAlignment=Alignment.CenterVertically) {
            Text(t("Trip details","பயண விவரங்கள்"),fontWeight=FontWeight.Bold)
            TextButton(onClick={editing=true}) { Text(t("Edit duration","நேரம் மாற்று")) }
        }
        Row {
            Metric(Modifier.weight(1f),t("Distance","தூரம்"),route.distanceLabel())
            Metric(Modifier.weight(1f),if (schedules[index]==0) t("Driving time","ஓட்ட நேரம்") else t("Scheduled time","பயண நேரம்"),t.duration(s.total/60))
        }
        Row {
            Metric(Modifier.weight(1f),t("Left exposure","இடப்புற வெயில்"),t.exposureTime(s,0))
            Metric(Modifier.weight(1f),t("Right exposure","வலப்புற வெயில்"),t.exposureTime(s,1))
        }
        Metric(Modifier.fillMaxWidth(),t("No direct side sun","இருபுறமும் வெயில் இல்லை"),t.exposureTime(s,2))
        HorizontalDivider(color=Line)
        Text(if(route.google) "Google Maps · Routes API" else "OSRM · OpenStreetMap",fontWeight=FontWeight.Medium)
        Text((if(route.traffic) t("With traffic","போக்குவரத்துடன்") else t("Road estimate","சாலை மதிப்பீடு"))+
            " · "+t.duration(route.legs.sumOf { it.seconds }/60))
        if(route.traffic) route.baseline?.let { Text(t("Without traffic · ","போக்குவரத்து இன்றி · ")+t.duration(it/60)) }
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
    key(index) {
        MapPreview(route)
        val duration=schedules[index]
        val choices by produceState<List<Pair<Int,Solar>>>(emptyList(),route,start,duration) {
            value=withContext(Dispatchers.Default) {
                (0..120 step 30).map { delay ->
                    ensureActive()
                    delay to Solar(route.legs,start+delay*60L,duration)
                }.sortedBy { it.second.best }
            }
        }
        if(choices.isNotEmpty()) {
            var all by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxWidth().background(Paper,RoundedCornerShape(22.dp)).padding(16.dp),
                verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(t("Least sun in the next 2 hours","அடுத்த 2 மணியில் குறைந்த வெயில்"),fontWeight=FontWeight.Bold)
                choices.take(if(all) 5 else 1).forEach { (delay,sun) ->
                    val depart=time.plusMinutes(delay.toLong())
                    Text(depart.format(if(depart.toLocalDate()==time.toLocalDate()) clock else dateFormat)+
                        " · "+seat(sun)+" · "+t.duration(sun.best)+t(" in sun"," வெயில்"))
                }
                Text(t("Compared every 30 minutes with the same route and duration.","ஒரே பாதை, பயண நேரத்தில் 30 நிமிட இடைவெளியில் கணிப்பு."),color=Muted,fontSize=13.sp)
                TextButton(onClick={ all=!all }) { Text(if(all) t("Less","சுருக்கு") else t("Compare times","நேரங்களை ஒப்பிடு")) }
            }
        }
    }
    if(routes.size>1) {
        Text(t("Routes","பாதைகள்"),Modifier.fillMaxWidth(),fontSize=20.sp,fontWeight=FontWeight.Bold)
        LazyRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
          itemsIndexed(routes) { i,_ ->
            val active=i==index
            val shape=RoundedCornerShape(16.dp)
            Row(Modifier.width(284.dp).clip(shape).background(if(active) Sky else Paper)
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
        }
    } else Text(t("One route found","ஒரு பாதை கிடைத்தது"),color=Muted)
    TextButton(onClick=chooseVia) { Text(t("Compare via another stop","வேறு வழியிடம் தேர்வு செய்க")) }
    val sharing=rememberCoroutineScope()
    Action(t("Share as image","படமாகப் பகிர்")) {
        val lines=listOf("Nizhal",trip,seat(s),time.format(dateFormat),title(index),stats(index),
            t("Left · ","இடது · ")+t.exposureTime(s,0)+"     "+t("Right · ","வலது · ")+t.exposureTime(s,1),
            reason,if(route.google) "Google Maps" else "© OpenStreetMap contributors")
        sharing.launch {
            try { shareCard(context,lines,s.seat) }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) { android.widget.Toast.makeText(context,t("Could not share image","பகிர முடியவில்லை"),android.widget.Toast.LENGTH_SHORT).show() }
        }
    }
    Action(t("Share result","பகிர்"),Navy) {
        val report = listOf(trip,time.format(dateFormat),title(index),stats(index),seat(s),reason,
            t("Left ","இடது ")+t.exposureTime(s,0),t("Right ","வலது ")+t.exposureTime(s,1),
            t("Neither side ","இருபுறமும் வெயில் இல்லை ")+t.exposureTime(s,2),if (googleEnabled) "Nizhal · Google Maps" else "Nizhal").joinToString("\n")
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT,report),null))
    }
    Action(t("Plan another trip","மற்றொரு பயணம்"),Paper,click=close)
    if (googleEnabled) Text(t("Google Maps driving estimates may include traffic. Past departures use typical speeds. Sunlight assumes clear skies.",
        "Google Maps பயண நேரத்தில் போக்குவரத்து சேர்க்கப்படலாம். கடந்த நேரங்களுக்கு வழக்கமான வேகம் பயன்படுத்தப்படுகிறது."),color=Muted,fontSize=13.sp)
    else Text(t("Driving estimate without live traffic. Weather and stops can change exposure.",
        "போக்குவரத்து சேர்க்கப்படவில்லை. வானிலையும் நிறுத்தங்களும் வெயில் நேரத்தை மாற்றலாம்."),color=Muted,fontSize=13.sp)
    if (!googleEnabled) TextButton(onClick={ context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/copyright"))) }) {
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
private fun SeatComparison(s: Solar, time: LocalDateTime) {
    val t = LanguageMode.current
    var side by remember(s) { mutableIntStateOf(if (s.seat == 2) 0 else s.seat) }
    val labels = listOf(t("Left","இடது"), t("Right","வலது"))
    val mint = Color(0xff83e3d0)
    val ink = Color(0xff102338)
    val shade = (100 - s.exposure[side]).roundToInt().coerceIn(0,100)
    val light by androidx.compose.animation.core.animateFloatAsState(
        if (s.seat == 0) .96f else .04f, label="Sun position")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .background(Brush.verticalGradient(listOf(Color(0xff203e59),ink))).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("Facing forward","முன்னோக்கி அமரும்போது"),fontSize=14.sp)
                    Text("$shade%",fontSize=42.sp,lineHeight=52.sp,fontWeight=FontWeight.Bold,color=mint)
                    Text(t("of the trip without direct side sun","பக்கவாட்டு வெயில் இல்லாத பயண நேரம்"),fontSize=14.sp)
                }
                Canvas(Modifier.width(116.dp).height(152.dp).pointerInput(s) {
                    detectTapGestures { side = if (it.x < size.width / 2f) 0 else 1 }
                }) {
                    val u=size.height/152
                    fun block(x:Int,y:Int,w:Int,h:Int,c:Color,r:Int=4) {
                        drawRoundRect(c,Offset(x*u,y*u),Size(w*u,h*u),CornerRadius(r*u))
                    }
                    if(s.seat!=2) {
                        val pos=Offset(size.width*light,size.height*.44f)
                        drawCircle(Brush.radialGradient(listOf(Gold.copy(.68f),Color.Transparent),pos,58*u),58*u,pos)
                        drawCircle(Gold,5*u,pos)
                    }
                    block(17,2,82,148,Color(0xffdee9f1),18)
                    block(21,6,74,140,ink,15)
                    block(28,11,60,9,Color(0xff78b8ce))
                    for (i in 0..1) {
                        val selected = i==side
                        val x=25+i*38
                        if(selected) block(x-2,24,32,118,mint.copy(.22f),7)
                        repeat(5) { row ->
                            repeat(2) { col ->
                                val y=28+row*23
                                val seatX=x+col*15
                                block(seatX,y,13,16,if(selected) mint else Color(0xff718ba1))
                                block(seatX,y+11,13,5,ink.copy(.42f),2)
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i,label ->
                    val active=side==i
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if(active) mint else Color.White.copy(.11f))
                        .clickable { side=i }.semantics { selected=active }.padding(12.dp)) {
                        val color=if(active) ink else Color.White
                        Text(label,color=color,fontWeight=FontWeight.Bold)
                        Text(t.exposureTime(s,i)+t(" in sun"," வெயில்"),color=color,fontSize=14.sp)
                    }
                }
            }
            Text(if (side == 0) t("Sunlight on the left","இடப்புற வெயில் நேரம்")
                else t("Sunlight on the right","வலப்புற வெயில் நேரம்"),fontWeight=FontWeight.SemiBold)
            Canvas(Modifier.fillMaxWidth().height(24.dp)) {
                val step=size.width/s.timeline.size
                s.timeline.forEachIndexed { i, sun ->
                    drawRoundRect(if(sun==side) Gold else mint,Offset(i*step,0f),
                        Size(step*.77f,size.height),CornerRadius(step*.35f))
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(time.format(clock),fontSize=13.sp)
                Text(time.plusMinutes(s.displayedMinutes()).format(clock),fontSize=13.sp)
            }
            Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                Text(t("● Sun","● வெயில்"),color=Gold,fontSize=14.sp)
                Text(t("● Shade","● நிழல்"),color=mint,fontSize=14.sp)
            }
        }
    }
}
