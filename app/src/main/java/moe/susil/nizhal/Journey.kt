package moe.susil.nizhal

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.*
import android.os.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.time.Instant
import kotlin.math.roundToInt

@SuppressLint("MissingPermission")
private fun fixes(context:Context) = callbackFlow<Location> {
    val manager=context.getSystemService(LocationManager::class.java)!!
    val listener=object:LocationListener {
        override fun onLocationChanged(location:Location) { trySend(location) }
        override fun onProviderEnabled(provider:String) {}
        override fun onProviderDisabled(provider:String) { close(IllegalStateException()) }
        @Deprecated("Legacy Android")
        override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?) {}
    }
    check(manager.isProviderEnabled(LocationManager.GPS_PROVIDER))
    manager.requestLocationUpdates(LocationManager.GPS_PROVIDER,10000L,0f,listener,Looper.getMainLooper())
    awaitClose { manager.removeUpdates(listener) }
}

@SuppressLint("MissingPermission")
private fun alert(context:Context,body:String) {
    val manager=context.getSystemService(NotificationManager::class.java)!!
    if(!manager.areNotificationsEnabled()) return
    manager.createNotificationChannel(NotificationChannel("seat","Nizhal",NotificationManager.IMPORTANCE_DEFAULT))
    manager.notify(44,Notification.Builder(context,"seat").setSmallIcon(R.drawable.sun)
        .setContentTitle("Nizhal").setContentText(body).setAutoCancel(true).setTimeoutAfter(120000).build())
}

@Composable
fun Journey(route:Route,to:Stop,scheduled:Int) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val t=LanguageMode.current
    var active by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var estimate by remember { mutableStateOf("") }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        active=context.checkSelfPermission(ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        message=if(active) "" else t("Allow precise location for live tracking.","துல்லியமான இருப்பிட அனுமதி தேவை.")
    }
    if(active) {
        DisposableEffect(Unit) {
            onDispose { context.getSystemService(NotificationManager::class.java)?.cancel(44) }
        }
        LaunchedEffect(route,owner,scheduled) {
            var path=route
            var first=0
            var misses=0
            var lastRequest=-120000L
            var lastSide=-1
            var candidate=-1
            var count=0
            var adjusted=scheduled
            val maps=GoogleMaps(context.applicationContext)
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                message=t("Waiting for GPS…","GPS தொடர்புக்காகக் காத்திருக்கிறது…")
                estimate=""
                try {
                    fixes(context).conflate().collect { loc ->
                        val now=SystemClock.elapsedRealtime()
                        if(loc.accuracy>80 || now-loc.elapsedRealtimeNanos/1000000>30000) {
                            message=t("Waiting for a clearer GPS signal","GPS சிக்னல் பலவீனமாக உள்ளது")
                            return@collect
                        }
                        val p=withContext(Dispatchers.Default) { path.project(loc.latitude,loc.longitude,first) }
                        if(p.metres>150) {
                            estimate=""
                            message=t("Checking route deviation…","பாதை மாற்றம் சரிபார்க்கப்படுகிறது…")
                            if(++misses>=3 && now-lastRequest>=120000) {
                                lastRequest=now
                                val origin=Stop("GPS","${loc.latitude},${loc.longitude}")
                                val replacement=withContext(Dispatchers.IO) {
                                    runCatching {
                                        if(route.google) maps.routes(origin,to,null,Instant.now(),if(t.tamil) "ta" else "en").first()
                                        else Road.fetch(origin,to,false).first()
                                    }.getOrNull()
                                }
                                if(replacement!=null) {
                                    path=replacement
                                    first=0
                                    misses=0
                                    adjusted=0
                                    message=t("New route to destination","புதிய பாதை கிடைத்தது")
                                } else message=t("Rerouting failed. Will retry.","புதிய பாதை கிடைக்கவில்லை. மீண்டும் முயற்சிக்கப்படும்.")
                            }
                            return@collect
                        }
                        misses=0
                        first=p.index
                        val sun=withContext(Dispatchers.Default) {
                            val remaining=path.remaining(p)
                            val factor=if(adjusted>0) adjusted*60.0/path.legs.sumOf { it.seconds } else 1.0
                            if(remaining.isEmpty()) null else Solar(remaining.map { it.copy(seconds=it.seconds*factor) },Instant.now().epochSecond)
                        }
                        if(sun==null || sun.total<25) {
                            message=t("Near destination","சேருமிடம் அருகில்")
                            estimate=""
                            active=false
                            return@collect
                        }
                        val label=when(sun.seat) {
                            0 -> t("Left","இடது")
                            1 -> t("Right","வலது")
                            else -> t("Either side","இரு பக்கமும்")
                        }
                        message=t("Live · ","நேரலை · ")+label+" · "+sun.displayedMinutes()+t(" min left"," நிமிடம் மீதம்")
                        estimate=t("Sun left / right (min) · ","வெயில் இடது / வலது (நிமி) · ")+
                            sun.displayTimes.take(2).joinToString(" / ") + if(path!==route) t(" · Rerouted"," · புதிய பாதை") else ""
                        if(candidate==sun.seat) count++ else { candidate=sun.seat; count=1 }
                        if(count==3 && candidate!=2) {
                            if(lastSide>=0 && candidate!=lastSide) alert(context,t("Less sun now · ","குறைவான வெயில் · ")+label)
                            lastSide=candidate
                        }
                    }
                } catch(e:CancellationException) { throw e }
                catch(e:Exception) {
                    message=t("Check GPS and precise location permission.","GPS மற்றும் இருப்பிட அனுமதியைச் சரிபார்க்கவும்.")
                    active=false
                }
            }
        }
    }
    if(message.isNotBlank()) Text(message)
    if(active && estimate.isNotBlank()) Text(estimate)
    Action(if(active) t("Stop tracking","நிறுத்து") else t("Start live journey","நேரலைப் பயணத்தைத் தொடங்கு")) {
        if(active) { active=false; message=""; estimate="" }
        else launcher.launch(buildList {
            add(ACCESS_COARSE_LOCATION)
            add(ACCESS_FINE_LOCATION)
            if(Build.VERSION.SDK_INT>=33) add(POST_NOTIFICATIONS)
        }.toTypedArray())
    }
    Text(t("GPS and seat alerts run while this screen is visible. Off route, your location goes to the route provider for a direct route to your destination, skipping via stops. The plan below stays unchanged.",
        "இந்தத் திரையில் மட்டும் GPS மற்றும் அறிவிப்புகள் இயங்கும். பாதை மாறினால் இருப்பிடம் அனுப்பப்பட்டு வழியிடங்கள் இல்லாத நேரடி பாதை கணிக்கப்படும். கீழே உள்ள திட்டம் மாறாது."),style=MaterialTheme.typography.bodySmall,color=Muted)
}
