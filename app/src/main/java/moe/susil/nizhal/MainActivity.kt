package moe.susil.nizhal

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.location.*
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlin.coroutines.resume

val Navy = Color(0xff18294a)
val Sky = Color(0xffe4efff)
val Gold = Color(0xffffcf54)
val Paper = Color(0xfffffcf6)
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
            contentColor = if (color == Navy) Color.White else Navy)) {
        Text(text, fontSize = 16.sp)
    }
}

@Composable
fun Heading(text: String) = Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold)

@Composable
fun SkyIcon(night: Boolean) {
    val pulse = rememberInfiniteTransition(label = "Sky")
    val scale by pulse.animateFloat(.89f,1f,infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "Sun")
    Canvas(Modifier.size(110.dp)) {
        val radius = 34.dp.toPx() * scale
        drawCircle(if (night) Navy else Gold, radius)
        if (night) drawCircle(Paper, radius, center.copy(x = center.x + radius*.4f, y = center.y - radius*.3f))
        else repeat(12) {
            val angle = it * Math.PI / 6
            val delta = androidx.compose.ui.geometry.Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            drawLine(Gold, center + delta * (radius + 6.dp.toPx()), center + delta * (radius + 13.dp.toPx()), 3.dp.toPx())
        }
    }
}

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("trip", MODE_PRIVATE) }
    private val places by lazy { Places(assets.open("india.tsv")) }
    // Old Photon records lack feature types and may represent district centroids.
    // Keep them in Recent, but require explicit selection before routing again.
    private fun initialStop(i: Int) = if (prefs.getBoolean("typedStops",false)) saved(i) else Stop()
    private fun saved(i: Int) = Stop(prefs.getString("name$i","").orEmpty(), prefs.getString("point$i","").orEmpty())

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (android.os.Build.VERSION.SDK_INT < 35) {
            window.statusBarColor = 0xfffffcf6.toInt()
            window.navigationBarColor = 0xfffffcf6.toInt()
        }
        androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            var tamil by remember { mutableStateOf(prefs.getBoolean("ta",false)) }
            MaterialTheme(colorScheme = lightColorScheme(primary = Navy, background = Paper, onBackground = Navy)) {
                CompositionLocalProvider(LanguageMode provides Language(tamil)) {
                    Surface(Modifier.fillMaxSize(),color = Paper, contentColor = Navy) {
                        Planner { tamil = !tamil; prefs.edit().putBoolean("ta",tamil).apply() }
                    }
                }
            }
        }
    }

    private suspend fun routes(a: Stop,b: Stop): List<Route> = withContext(Dispatchers.IO) {
        val bundled = a.city.isNotEmpty() && b.city.isNotEmpty() && a.city != b.city
        val cached = if (prefs.getString("a","") == a.point && prefs.getString("b","") == b.point)
            prefs.getString("road","").orEmpty() else ""
        val raw = when {
            bundled -> assets.open("${a.city}.json").bufferedReader().use { it.readText() }
            cached.isNotEmpty() -> cached
            else -> Road.fetch(a,b)
        }
        val result = Road.parse(raw)
        ensureActive()
        val edit = prefs.edit().putBoolean("typedStops",true).putString("a",a.point).putString("b",b.point)
        listOf(a,b).forEachIndexed { i, stop ->
            edit.putString("name$i",stop.name).putString("point$i",stop.point)
        }
        edit.putString("road",if (bundled) "" else raw).apply()
        result
    }

    @Composable
    private fun Planner(toggle: () -> Unit) {
        val t = LanguageMode.current
        val saver = remember { androidx.compose.runtime.saveable.listSaver<Stop,String>(
            save = { listOf(it.name,it.point) }, restore = { Stop(it[0],it[1]) }) }
        var from by rememberSaveable(stateSaver = saver) { mutableStateOf(initialStop(0)) }
        var to by rememberSaveable(stateSaver = saver) { mutableStateOf(initialStop(1)) }
        var time by rememberSaveable { mutableStateOf<LocalDateTime?>(null) }
        var page by rememberSaveable { mutableIntStateOf(0) }
        var message by rememberSaveable { mutableStateOf(false) }
        BackHandler(page != 0) { page = 0 }
        Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 21.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                Heading("◒  Nizhal")
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { if (page == 0) toggle() else page = 0 }) {
                    Text(if (page == 0) t("தமிழ்","English") else t("Close ×","மூடு ×"))
                }
            }
            key(page) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (page) {
                        1,2 -> Search(page == 1) { if (page == 1) from = it else to = it
                            page = 0; message = false }
                        3 -> {
                            val trips by produceState<Result<List<Route>>?>(null,from,to) {
                                value = runCatching { routes(from,to) }
                            }
                            val data = trips?.getOrNull()
                            when {
                                trips == null -> Loading()
                                data == null -> {
                                    Heading(t("Route unavailable","பாதை கிடைக்கவில்லை"))
                                    Text(t("Check your connection or choose different stops.","இணையம் அல்லது இடங்களைச் சரிபார்க்கவும்."))
                                    Action(t("Edit trip","மாற்று")) { page = 0 }
                                }
                                else -> Results(data,from,to,requireNotNull(time),{ time = it },{ page = 0 })
                            }
                        }
                        else -> {
                            val hour = LocalTime.now().hour
                            SkyIcon(hour !in 6..17)
                            Heading(when {
                                hour < 12 -> t("Good morning","காலை வணக்கம்")
                                hour < 17 -> t("Good afternoon","மதிய வணக்கம்")
                                else -> t("Good evening","மாலை வணக்கம்")
                            })
                            Text(t("Where are you headed?","எங்கே செல்கிறீர்கள்?"))
                            Row(Modifier.background(Color.White,RoundedCornerShape(24.dp)).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    listOf(from,to).forEachIndexed { i,stop ->
                                        if (i == 1) HorizontalDivider(color = Sky)
                                        Column(Modifier.fillMaxWidth().clickable { page = i+1 }.padding(12.dp)) {
                                            Text(if (i == 0) t("●  From","●  புறப்படும் இடம்") else t("○  To","○  சேருமிடம்"),fontSize = 13.sp)
                                            Text(stop.name.ifBlank { t("Choose place","இடத்தைத் தேர்வு செய்") },fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                FilledTonalButton(onClick = { val old = from; from = to; to = old }) { Text("⇅",fontSize = 22.sp) }
                            }
                            Action(time?.format(dateFormat) ?: t("Leaving now  ›","இப்போது  ›")) {
                                val d = time ?: LocalDateTime.now()
                                DatePickerDialog(this@MainActivity,{ _,y,m,day ->
                                    TimePickerDialog(this@MainActivity,{ _,h,min -> time = LocalDateTime.of(y,m+1,day,h,min) },
                                        d.hour,d.minute,false).show()
                                },d.year,d.monthValue-1,d.dayOfMonth).show()
                            }
                            if (time != null) TextButton(onClick = { time = null }) { Text(t("Reset to now","இப்போது")) }
                            if (message) Text(t("Choose different stops","வேறு இடங்களைத் தேர்வு செய்க"))
                            Action(t("Find my shade  →","நிழல் பக்கம் காட்டு  →"),Navy) {
                                when {
                                    from.point.isEmpty() -> page = 1
                                    to.point.isEmpty() -> page = 2
                                    from.coordinates() == to.coordinates() -> message = true
                                    else -> { if (time == null) time = LocalDateTime.now().withSecond(0).withNano(0); page = 3 }
                                }
                            }
                            Action(t("Try Salem → Coimbatore offline","சேலம் → கோவை ஆஃப்லைன்"),Color.White) {
                                from = Stop("Salem","Salem"); to = Stop("Coimbatore","Coimbatore")
                                time = LocalDate.now().plusDays(1).atTime(14,20); message = false
                            }
                            Text(t("Photon and Android search place names. OSRM receives route coordinates. The last trip stays on this device.",
                                "Photon மற்றும் Android இடங்களைத் தேடும். OSRM பாதை விவரங்களைப் பெறும். கடைசிப் பயணம் சாதனத்தில் சேமிக்கப்படும்."),fontSize = 13.sp)
                            Text("© GeoNames · CC BY 4.0",fontSize = 13.sp)
                            TextButton(onClick = {
                                prefs.edit().clear().putBoolean("ta",t.tamil).apply()
                                from = Stop(); to = Stop(); message = false
                            }) { Text(t("Clear saved trip","பயணத்தை அழி")) }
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
    private fun Search(origin: Boolean, select: (Stop) -> Unit) {
        val t = LanguageMode.current
        var query by rememberSaveable { mutableStateOf("") }
        var local by remember { mutableStateOf(emptyList<Stop>()) }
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
            local = emptyList()
            status = ""
            if (q.length < 2) {
                local = listOf(saved(0),saved(1)).filter { it.point.isNotBlank() }
                if (local.isNotEmpty() && !prefs.getBoolean("typedStops",false))
                    status = t("Older results may be district centres. Search again for the town.",
                        "பழைய முடிவுகள் மாவட்ட மையமாக இருக்கலாம். ஊரை மீண்டும் தேடவும்.")
                return@LaunchedEffect
            }
            status = t("Searching…","தேடுகிறது…")
            local = withContext(Dispatchers.Default) { places.find(q) }
            if (local.firstOrNull()?.name == q.replace(", ",",")) { status = ""; return@LaunchedEffect }
            if (q.length < 3) {
                status = t("Type 3 characters for online results","இணையத் தேடலுக்கு 3 எழுத்துகள் தேவை")
                return@LaunchedEffect
            }
            delay(550)
            val remote = withContext(Dispatchers.IO) { runCatching { OnlinePlaces.find(q) } }
            online = remote.getOrDefault(emptyList())
            if (online.isEmpty()) {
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
                failed -> t("Online search unavailable. Try again or enter coordinates.","இணையத் தேடல் கிடைக்கவில்லை. மீண்டும் முயற்சிக்கவும்.")
                online.isNotEmpty() -> ""
                else -> t("No online matches. Add a city or district.","நகரம் அல்லது மாவட்டத்தைச் சேர்க்கவும்.")
            }
        }
        Heading(if (origin) t("Depart from","புறப்படும் இடம்") else t("Travel to","சேருமிடம்"))
        OutlinedTextField(query,{ query=it; locating=false },Modifier.fillMaxWidth(),singleLine=true,
            label={ Text(t("City, stop, landmark or lat,lon","நகரம் அல்லது முகவரி")) },
            trailingIcon={ if (query.isNotEmpty()) TextButton(onClick={ query="" }) { Text("×") } })
        Action(if (locating) t("Locating…","தேடுகிறது…") else t("◎  Use current location","தற்போதைய இடம்")) {
            permission.launch(ACCESS_COARSE_LOCATION)
        }
        if (locationFailed) Text(t("Location unavailable. Search manually.","இடம் கிடைக்கவில்லை."))
        if (status.isNotEmpty()) Text(status)
        if (failed) TextButton(onClick = { retry++ }) { Text(t("Retry search","மீண்டும் தேடு")) }
        if (online.isNotEmpty()) {
            Text(t("Online matches","இணைய முடிவுகள்"),fontWeight = FontWeight.Bold)
            online.forEach { stop -> Action(stop.name,Color.White) { select(stop) } }
        }
        val offline = local.distinctBy { it.point }
        if (offline.isNotEmpty()) Text(if (query.trim().length < 2) t("Recent","சமீபத்தியவை")
            else t("On this device","சாதனத்தில்"),fontWeight = FontWeight.Bold)
        offline.forEach { stop ->
            Action(stop.name,Color.White) { select(stop) }
        }
        Text("Photon · © OpenStreetMap contributors",fontSize = 12.sp)
    }
}

@Composable
fun Loading() {
    val t = LanguageMode.current
    SkyIcon(false)
    Heading(t("Checking the route…","பாதையை ஆராய்கிறது…"))
    Text(t("A turn in the road can move the sun to the other window.","சாலை திரும்பும் போது வெயில் பக்கம் மாறலாம்."))
}
