package moe.susil.nizhal

import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.*
import com.google.android.gms.maps.model.*
import java.io.File
import kotlinx.coroutines.*

@Composable
fun MapPreview(route:Route) {
    val ctx=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val t=LanguageMode.current
    var show by remember { mutableStateOf(false) }
    Action(if(show) t("Hide map","வரைபடத்தை மறை") else t("Preview route","பாதையைக் காண்க")) { show=!show }
    if(!show) return
    val frame=Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(20.dp))
    val points=remember(route) {
        route.legs.map { LatLng(it.lat-it.dy/2,it.lon-it.dx/2) } +
            route.legs.last().let { LatLng(it.lat+it.dy/2,it.lon+it.dx/2) }
    }
    val bounds=remember(points) { LatLngBounds.builder().apply { points.forEach { include(it) } }.build() }
    if(!route.google) {
        Canvas(frame.background(Color(0xff15314a))) {
            val dx=(bounds.northeast.longitude-bounds.southwest.longitude).coerceAtLeast(.00001)
            val dy=(bounds.northeast.latitude-bounds.southwest.latitude).coerceAtLeast(.00001)
            val scale=minOf(size.width/dx,size.height/dy)*.84
            fun pt(p:LatLng)=center+Offset(((p.longitude-bounds.center.longitude)*scale).toFloat(),
                ((bounds.center.latitude-p.latitude)*scale).toFloat())
            val line=Path()
            points.forEachIndexed { i,p -> val v=pt(p); if(i==0) line.moveTo(v.x,v.y) else line.lineTo(v.x,v.y) }
            drawPath(line,Color(0xff80ead1),style=androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
            drawCircle(Color.White,6.dp.toPx(),pt(points.first()))
            drawCircle(Gold,6.dp.toPx(),pt(points.last()))
        }
        return
    }
    val view=remember(route,ctx) { MapView(ctx).apply { onCreate(null) } }
    DisposableEffect(view,lifecycle) {
        val observer=object:DefaultLifecycleObserver {
            override fun onStart(owner:LifecycleOwner)=view.onStart()
            override fun onResume(owner:LifecycleOwner)=view.onResume()
            override fun onPause(owner:LifecycleOwner)=view.onPause()
            override fun onStop(owner:LifecycleOwner)=view.onStop()
        }
        lifecycle.addObserver(observer)
        view.getMapAsync { map ->
            map.uiSettings.isZoomControlsEnabled=true
            map.addPolyline(PolylineOptions().addAll(points).width(10f).color(0xff1764da.toInt()))
            map.addMarker(MarkerOptions().position(points.first()).title(t("Start","தொடக்கம்")))
            map.addMarker(MarkerOptions().position(points.last()).title(t("End","முடிவு")))
            map.setOnMapLoadedCallback { map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds,65)) }
        }
        onDispose {
            lifecycle.removeObserver(observer)
            if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    key(view) { AndroidView(factory={view},modifier=frame) }
}

// A forward-facing cabin. Window light and seat colour follow the recommendation.
fun drawCabin(c:android.graphics.Canvas,side:Int) {
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    fun rect(x:Float,y:Float,w:Float,h:Float,r:Float,color:Long) {
        p.color=color.toInt()
        c.drawRoundRect(x,y,x+w,y+h,r,r,p)
    }
    rect(0f,0f,1000f,400f,0f,0xff102339)
    rect(327f,81f,346f,161f,30f,0xff85bace)
    rect(338f,190f,324f,42f,16f,0xff567e88)
    val road=android.graphics.Path().apply {
        moveTo(490f,190f);lineTo(510f,190f);lineTo(574f,232f);lineTo(426f,232f);close()
    }
    p.color=0xff324964.toInt()
    c.drawPath(road,p)
    repeat(2) { i ->
        c.save()
        if(i==1) { c.translate(1000f,0f); c.scale(-1f,1f) }
        val sun=side!=2 && i!=side
        for(j in 0..2) {
            val x=12f+j*104
            rect(x,18f+22*j,94f,253f-38*j,17f,if(sun) 0xffffcc7a else 0xff7193b7)
            rect(x,186f,94f,70f-16*j,9f,if(sun) 0xffd19556 else 0xff46647d)
        }
        if(sun) {
            p.color=0xfffff6d4.toInt()
            c.drawCircle(160f,123f,36f,p)
            p.shader=android.graphics.RadialGradient(160f,123f,195f,0xaaffca66.toInt(),0x00ffca66,android.graphics.Shader.TileMode.CLAMP)
            c.drawCircle(160f,123f,195f,p)
            p.shader=null
        }
        for(j in 0..3) {
            val x=230f-77*j
            val y=218f+29*j
            val w=187f+60*j
            rect(x,y,w,117f,24f,0xff102339)
            rect(x+5,y+5,w-10,115f,22f,if(sun) 0xff9d674c else 0xff335a73)
            rect(x+w*.16f,y+7,w*.68f,18f+j*4,12f,if(sun) 0xffffc67b else 0xff89e1d3)
        }
        c.restore()
    }
}

@Composable
fun CabinBanner(side:Int) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(2.5f).clip(RoundedCornerShape(22.dp))) {
        drawContext.canvas.nativeCanvas.apply {
            save()
            scale(size.width/1000f,size.height/400f)
            drawCabin(this,side)
            restore()
        }
    }
}

suspend fun shareCard(ctx:Context,lines:List<String>,side:Int) {
    val uri=withContext(Dispatchers.IO) {
        val bitmap=Bitmap.createBitmap(1000,1280,Bitmap.Config.ARGB_8888)
        val c=android.graphics.Canvas(bitmap)
        c.drawColor(0xff102339.toInt())
        drawCabin(c,side)
        val paint=android.text.TextPaint(Paint.ANTI_ALIAS_FLAG)
        lines.forEachIndexed { i,line ->
            paint.textSize=when(i){0->40f;1->48f;2->64f;else->36f}
            paint.typeface=if(i<3) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.color=when(i){0->0xffffc358;2->0xff83e3d0;else->0xfff2f6ff}.toInt()
            c.drawText(android.text.TextUtils.ellipsize(line,paint,900f,android.text.TextUtils.TruncateAt.END).toString(),
                50f,470f+i*94f,paint)
        }
        val dir=File(ctx.cacheDir,"cards").apply { mkdirs() }
        dir.listFiles()?.filter { it.lastModified()<System.currentTimeMillis()-86400000 }?.forEach { it.delete() }
        val file=File.createTempFile("Nizhal-",".png",dir)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
        bitmap.recycle()
        FileProvider.getUriForFile(ctx,ctx.packageName+".cards",file)
    }
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png")
        .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),null))
}
