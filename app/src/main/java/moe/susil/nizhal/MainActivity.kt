package moe.susil.nizhal

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.location.*
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlin.coroutines.resume

val Navy: Color @Composable get() = MaterialTheme.colorScheme.primary
val Sky: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
val Gold = Color(0xffffc358)
val Paper: Color @Composable get() = MaterialTheme.colorScheme.surface
val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM · h:mm a")
val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")
class Language(val tamil: Boolean) {
    operator fun invoke(en: String, ta: String) = if (tamil) ta else en
}
val LanguageMode = staticCompositionLocalOf { Language(false) }

@Composable
fun Action(text: String, color: Color = Sky, click: () -> Unit) {
    Button(onClick = click, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color,
            contentColor = if (color == Navy) MaterialTheme.colorScheme.onPrimary else Navy)) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Heading(text: String) = Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold)

@Composable
fun SkyIcon(night: Boolean) {
    val ink = Navy
    val paper = Paper
    val pulse = rememberInfiniteTransition(label = "Sky")
    val scale by pulse.animateFloat(.89f,1f,infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "Sun")
    Canvas(Modifier.size(110.dp)) {
        val radius = 34.dp.toPx() * scale
        drawCircle(if (night) ink else Gold, radius)
        if (night) drawCircle(paper, radius, center.copy(x = center.x + radius*.4f, y = center.y - radius*.3f))
        else repeat(12) {
            val angle = it * Math.PI / 6
            val delta = androidx.compose.ui.geometry.Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            drawLine(Gold, center + delta * (radius + 6.dp.toPx()), center + delta * (radius + 13.dp.toPx()), 3.dp.toPx())
        }
    }
}

class MainActivity : ComponentActivity() {
    private val maps by lazy { GoogleMaps(applicationContext) }
    private val prefs by lazy { getSharedPreferences("trip", MODE_PRIVATE) }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        // Remove legacy route data while retaining the language preference.
        if (prefs.contains("road") || prefs.contains("name0")) {
            val tamil = prefs.getBoolean("ta",false)
            prefs.edit().clear().putBoolean("ta",tamil).apply()
        }
        setContent {
            var tamil by remember { mutableStateOf(prefs.getBoolean("ta",false)) }
            val scheme = if (isSystemInDarkTheme()) darkColorScheme(
                primary=Gold, onPrimary=Color(0xff172339), primaryContainer=Color(0xff253247),
                background=Color.Black, surface=Color(0xff121c2b), onSurface=Color(0xffeff5ff),
                onSurfaceVariant=Color(0xffb4c1d4), outlineVariant=Color(0xff354359)
            ) else lightColorScheme(
                primary=Color(0xff132e4a), onPrimary=Color.White, primaryContainer=Color(0xffe0effb),
                background=Color(0xfff1f5fa), surface=Color.White, onSurface=Color(0xff112840),
                onSurfaceVariant=Color(0xff51657c), outlineVariant=Color(0xffdbe4ed)
            )
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LanguageMode provides Language(tamil)) {
                    Surface(Modifier.fillMaxSize(),color = scheme.background, contentColor = scheme.onSurface) {
                        Planner { tamil = !tamil; prefs.edit().putBoolean("ta",tamil).apply() }
                    }
                }
            }
        }
    }

    private suspend fun routes(a: Stop,b: Stop,via: Stop,time: LocalDateTime,t: Language): List<Route> = withContext(Dispatchers.IO) {
        val departure = time.atZone(ZoneId.systemDefault()).toInstant()
        val lang = if (t.tamil) "ta" else "en"
        val direct = if (googleEnabled) maps.routes(a,b,null,departure,lang) else Road.fetch(a,b)
        if (via.point.isEmpty()) return@withContext direct
        ensureActive()
        if (!googleEnabled) delay(1050)
        val extra = runCatching {
            val routed = if (googleEnabled) maps.routes(a,b,via,departure,lang).first() else Road.fetch(a,b,alternatives=false,via=via).first()
            listOf(routed.copy(via=via.name.substringBefore(',')))
        }.getOrDefault(emptyList())
        ensureActive()
        direct.filterNot { route -> extra.any { it.legs == route.legs } } + extra
    }

    @Composable
    private fun Planner(toggle: () -> Unit) {
        val t = LanguageMode.current
        val saver = remember { androidx.compose.runtime.saveable.listSaver<Stop,String>(
            save = { listOf(it.name,it.point) }, restore = { Stop(it[0],it[1]) }) }
        var from by rememberSaveable(stateSaver = saver) { mutableStateOf(Stop()) }
        var to by rememberSaveable(stateSaver = saver) { mutableStateOf(Stop()) }
        var via by rememberSaveable(stateSaver=saver) { mutableStateOf(Stop()) }
        var info by remember { mutableStateOf(false) }
        var time by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
        var departure by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
        var page by rememberSaveable { mutableIntStateOf(0) }
        var message by rememberSaveable { mutableStateOf(false) }
        fun back() { page = if (page == 5) 3 else 0 }
        BackHandler(page != 0) { back() }
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 18.dp), horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.widthIn(max=600.dp).fillMaxWidth().padding(top=6.dp),verticalAlignment = Alignment.CenterVertically) {
                if (page in listOf(1,2,4,5)) {
                    IconButton(onClick={ back() },modifier=Modifier.semantics { contentDescription=t("Back","பின்செல்") }) {
                        Text("‹",fontSize=34.sp)
                    }
                    Heading(when(page) {
                        1 -> t("Select departure","புறப்படும் இடம்")
                        2 -> t("Select destination","சேருமிடம்")
                        else -> t("Travel via","வழியிடம்")
                    })
                } else {
                    Canvas(Modifier.size(29.dp)) {
                        drawCircle(Gold)
                        drawArc(Color(0xff285174),0f,180f,true)
                    }
                    Spacer(Modifier.width(9.dp))
                    Heading("Nizhal")
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { if (page == 0) toggle() else back() }) {
                        Text(if (page == 0) t("தமிழ்","English") else t("Close ×","மூடு ×"))
                    }
            }
            }
            key(page) {
                val scroll = rememberScrollState()
                val scope = rememberCoroutineScope()
                Column(Modifier.widthIn(max=600.dp).fillMaxWidth().verticalScroll(scroll).padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (page) {
                        1,2,4,5 -> Search { stop ->
                            when(page) {
                                1 -> from=stop
                                2 -> to=stop
                                else -> via=stop
                            }
                            message = page == 5 && via.identity() in listOf(from.identity(),to.identity())
                            page = if (page==5 && !message) 3 else 0
                        }
                        3 -> {
                            val trips by produceState<Result<List<Route>>?>(null,from,to,via) {
                                value = runCatching { routes(from,to,via,requireNotNull(departure),t) }
                            }
                            val data = trips?.getOrNull()
                            when {
                                trips == null -> Loading()
                                data == null -> {
                                    Heading(t("Route unavailable","பாதை கிடைக்கவில்லை"))
                                    Text(t.mapsIssue(trips?.exceptionOrNull()) ?: t("Check your connection or choose different stops.","இணையம் அல்லது இடங்களைச் சரிபார்க்கவும்."))
                                    Action(t("Edit trip","மாற்று")) { page = 0 }
                                }
                                else -> Results(data,from,to,requireNotNull(departure),via,{ page=5 },{ page=0 },{ scope.launch { scroll.animateScrollTo(0) } })
                            }
                        }
                        else -> {
                            var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
                            LaunchedEffect(Unit) {
                                while (isActive) {
                                    delay(60000)
                                    hour = LocalTime.now().hour
                                }
                            }
                            Landscape(hour)
                            val card = RoundedCornerShape(26.dp)
                            Column(Modifier.fillMaxWidth().shadow(6.dp,card).background(Paper,card).padding(14.dp)) {
                                Row(Modifier.fillMaxWidth(),
                                    verticalAlignment=Alignment.CenterVertically) {
                                    Canvas(Modifier.width(24.dp).height(88.dp)) {
                                        val start = center.copy(y=9.dp.toPx())
                                        val end = center.copy(y=size.height-9.dp.toPx())
                                        drawLine(Color(0xff9aafc4),start,end,1.5.dp.toPx())
                                        drawCircle(Color(0xff398ec3),6.dp.toPx(),start)
                                        drawCircle(Gold,6.dp.toPx(),end)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        listOf(from,to).forEachIndexed { i,stop ->
                                            if(i==1) HorizontalDivider(color=Line)
                                            Column(Modifier.fillMaxWidth().clickable { page=i+1 }.padding(10.dp)) {
                                                Text(if(i==0) t("From","புறப்படும் இடம்") else t("To","சேருமிடம்"),color=Muted,fontSize=13.sp)
                                                Text(stop.title.ifBlank { t("Choose place","இடத்தைத் தேர்வு செய்") },
                                                    fontSize=17.sp,fontWeight=FontWeight.Medium)
                                            }
                                        }
                                    }
                                    var turns by remember { mutableIntStateOf(0) }
                                    val angle by animateFloatAsState(turns*180f,label="Swap")
                                    FilledTonalIconButton(onClick={ val old=from; from=to; to=old; turns++ },
                                        modifier=Modifier.semantics { contentDescription=t("Swap stops","இடங்களை மாற்று") }) {
                                        Text("⇅",Modifier.rotate(angle),fontSize=24.sp)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                    TextButton(onClick={page=4},modifier=Modifier.weight(1f)) {
                                        Text(if(via.point.isEmpty()) t("+ Compare via a stop","＋ வழியிடத்தைச் சேர்")
                                            else t("Via ","வழி ")+via.name)
                                    }
                                    if(via.point.isNotEmpty()) TextButton(onClick={via=Stop()}) { Text(t("Remove","நீக்கு")) }
                                }
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                    TextButton(modifier=Modifier.weight(1f),onClick={
                                        val d = time ?: LocalDateTime.now()
                                        DatePickerDialog(this@MainActivity,{ _,y,m,day ->
                                            TimePickerDialog(this@MainActivity,{ _,h,min -> time = LocalDateTime.of(y,m+1,day,h,min) },
                                                d.hour,d.minute,false).show()
                                        },d.year,d.monthValue-1,d.dayOfMonth).show()
                                    }) { Text(time?.format(dateFormat) ?: t("Leaving now   ›","இப்போது   ›"),fontSize=16.sp) }
                                    if(time!=null) TextButton(onClick={time=null}) { Text(t("Reset","மீட்டமை")) }
                                }
                            }
                            if(message) Text(t("Choose different stops","வேறு இடங்களைத் தேர்வு செய்க"))
                            Action(t("Find my shade  →","நிழல் பக்கம் காட்டு  →"),Navy) {
                                val stops=listOf(from,to,via).filter { it.point.isNotBlank() }
                                when {
                                    from.point.isEmpty() -> page=1
                                    to.point.isEmpty() -> page=2
                                    stops.distinctBy { it.identity() }.size != stops.size -> message=true
                                    else -> {
                                        departure = time ?: LocalDateTime.now().withSecond(0).withNano(0)
                                        page=3
                                    }
                                }
                            }
                            TextButton(onClick={info=true}) { Text(t("About these estimates","கணிப்பு விவரங்கள்"),color=Muted) }
                            if(info) AlertDialog(onDismissRequest={info=false},
                                title={Heading("Nizhal")},
                                text={Text(if (googleEnabled) t("Google Maps receives searches, selected places, route coordinates and departure time. Driving estimates may include traffic. Past trips use typical driving times. Only the language preference is saved.",
                                    "தேடல்கள், இடங்கள், பயண நேரம் ஆகியவை Google Maps சேவைக்கு அனுப்பப்படும். கடந்த பயணங்களுக்கு நேரடி போக்குவரத்து கணக்கிடப்படாது. மொழித் தேர்வு மட்டும் சேமிக்கப்படும்.") else t("Photon and Android search places. OSRM receives your stop coordinates. Estimates assume clear skies and driving speeds without live traffic. Only your language preference is stored.",
                                    "Photon மற்றும் Android இடங்களைத் தேடும். OSRM இடத்தின் ஆயங்களைப் பெறும். வானிலை மற்றும் போக்குவரத்து கணக்கில் இல்லை. மொழித் தேர்வு மட்டும் சேமிக்கப்படும்."))},
                                confirmButton={TextButton(onClick={info=false}) { Text(t("Close","மூடு")) }})
                        }
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION","MissingPermission")
    private suspend fun position(): Stop? = withTimeoutOrNull(12000) {
        suspendCancellableCoroutine { cont ->
            val manager = getSystemService(LocationManager::class.java)!!
            val listener = object : LocationListener {
                override fun onLocationChanged(loc: Location) {
                    if (cont.isActive) cont.resume(Stop("Current location","${loc.latitude},${loc.longitude}"))
                }
                override fun onProviderDisabled(provider: String) { if (cont.isActive) cont.resume(null) }
                override fun onProviderEnabled(provider: String) {}
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            }
            manager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER,listener,mainLooper)
            cont.invokeOnCancellation { manager.removeUpdates(listener) }
        }
    }

    @Suppress("DEPRECATION")
    @Composable
    private fun Search(select: (Stop) -> Unit) {
        val t = LanguageMode.current
        var query by rememberSaveable { mutableStateOf("") }

        var online by remember { mutableStateOf(emptyList<Stop>()) }
        var status by remember { mutableStateOf("") }
        var locating by remember { mutableStateOf(false) }
        var locationFailed by remember { mutableStateOf(false) }
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            locating = it; locationFailed = !it
        }
        LaunchedEffect(locating) {
            if (locating) {
                val stop = runCatching { position() }.getOrNull()
                ensureActive()
                locating = false
                if (stop == null) locationFailed = true else select(stop.copy(name=t("Current location","தற்போதைய இடம்")))
            }
        }
        var retry by remember { mutableIntStateOf(0) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(query, retry) {
            failed = false
            val q = query.trim()
            online = emptyList()
            status = ""
            Stop.coordinateInput(q)?.let {
                online = listOf(it)
                return@LaunchedEffect
            }
            if (q.isEmpty()) return@LaunchedEffect
            if (q.length < 3) {
                status = t("Type 3 characters for online results","இணையத் தேடலுக்கு 3 எழுத்துகள் தேவை")
                return@LaunchedEffect
            }
            status=t("Searching…","தேடுகிறது…")
            delay(325)
            val remote = withContext(Dispatchers.IO) { runCatching { if (googleEnabled) maps.find(q,if(t.tamil) "ta" else "en") else OnlinePlaces.find(q) } }
            online = remote.getOrDefault(emptyList())
            if (googleEnabled && remote.isFailure) failed = true
            if (!googleEnabled && online.isEmpty()) {
                status = t("Checking device search…","சாதனத்தில் தேடுகிறது…")
                val device = withContext(Dispatchers.IO) {
                    runCatching {
                        check(Geocoder.isPresent())
                        Geocoder(this@MainActivity).getFromLocationName(q,10).orEmpty()
                            .filter { it.hasLatitude() && it.hasLongitude() }
                            .sortedBy { it.countryCode != "IN" }
                            .map { Stop(it.getAddressLine(0) ?: it.featureName ?: q,"${it.latitude},${it.longitude}") }
                    }
                }
                online = device.getOrDefault(emptyList())
                failed = remote.isFailure && online.isEmpty()
            }
            status = when {
                failed -> t.mapsIssue(remote.exceptionOrNull()) ?: t("Online search unavailable. Try again or enter coordinates.","இணையத் தேடல் கிடைக்கவில்லை. மீண்டும் முயற்சிக்கவும்.")
                online.isNotEmpty() -> ""
                else -> t("No online matches. Add a city or district.","நகரம் அல்லது மாவட்டத்தைச் சேர்க்கவும்.")
            }
        }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        val tint = Muted
        TextField(query,{ query=it; locating=false },Modifier.fillMaxWidth().focusRequester(focus),
            singleLine=true,shape=RoundedCornerShape(32.dp),
            colors=TextFieldDefaults.colors(focusedContainerColor=Paper,unfocusedContainerColor=Paper,
                focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent),
            placeholder={ Text(t("City, stop or landmark","நகரம் அல்லது நிறுத்தம்")) },
            leadingIcon={
                Canvas(Modifier.size(24.dp)) {
                    drawCircle(tint,7.dp.toPx(),Offset(10.dp.toPx(),10.dp.toPx()),style=Stroke(2.dp.toPx()))
                    drawLine(tint,Offset(15.dp.toPx(),15.dp.toPx()),Offset(21.dp.toPx(),21.dp.toPx()),2.dp.toPx())
                }
            },
            trailingIcon={ if (query.isNotEmpty()) IconButton(onClick={ query=""; focus.requestFocus() },
                modifier=Modifier.semantics { contentDescription=t("Clear","அழி") }) { Text("×",fontSize=24.sp) } })
        OutlinedButton(onClick={permission.launch(ACCESS_COARSE_LOCATION)},enabled=!locating,
            modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {
            Text(if(locating) t("Locating…","தேடுகிறது…") else t("◎   Use current location","◎   தற்போதைய இடம்"),fontSize=16.sp)
        }
        if (locationFailed) Text(t("Location unavailable. Search manually.","இடம் கிடைக்கவில்லை."))
        if (status.isNotEmpty()) Text(status)
        if (failed) TextButton(onClick = { retry++ }) { Text(t("Retry search","மீண்டும் தேடு")) }
        if (googleEnabled) Text("Google Maps",fontSize=14.sp,color=Muted)
        else Text(t("Google key missing · Using Photon and OSRM","Google விசை இல்லை · Photon மற்றும் OSRM"),fontSize=13.sp,color=Muted)
        online.forEach { stop ->
            Row(Modifier.fillMaxWidth().heightIn(min=62.dp).clickable { select(stop) }.padding(horizontal=6.dp,vertical=6.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Canvas(Modifier.size(20.dp)) {
                    val r=size.width*.4f
                    val top=Offset(center.x,r)
                    drawCircle(tint,r,top)
                    drawPath(androidx.compose.ui.graphics.Path().apply {
                        moveTo(center.x-r*.88f,r*1.45f)
                        lineTo(center.x,size.height)
                        lineTo(center.x+r*.88f,r*1.45f)
                        close()
                    },tint)
                    drawCircle(Color.White,r*.4f,top)
                }
                Column {
                    Text(stop.title,fontSize=16.sp,lineHeight=22.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    val detail = stop.subtitle
                    if(detail.isNotBlank() && detail!=stop.title) {
                        Text(detail,color=Muted,fontSize=13.sp,lineHeight=19.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (!googleEnabled) Text("Photon · © OpenStreetMap contributors",fontSize = 12.sp)
    }
}

@Composable
fun Loading() {
    val t = LanguageMode.current
    SkyIcon(false)
    Heading(t("Checking the route…","பாதையை ஆராய்கிறது…"))
    Text(t("A turn in the road can move the sun to the other window.","சாலை திரும்பும் போது வெயில் பக்கம் மாறலாம்."))
}

val googleEnabled get() = BuildConfig.MAPS_KEY.isNotBlank()

private fun Language.mapsIssue(error: Throwable?) = when ((error as? MapsError)?.status) {
    403 -> this("Google Maps denied access. Check API access, billing and Android key restrictions.",
        "Google Maps அனுமதி மறுக்கப்பட்டது. API விசை மற்றும் கட்டண அமைப்பைச் சரிபார்க்கவும்.")
    429 -> this("Google Maps request limit reached. Try later.","Google Maps வரம்பை எட்டிவிட்டது. பின்னர் முயற்சிக்கவும்.")
    else -> null
}
