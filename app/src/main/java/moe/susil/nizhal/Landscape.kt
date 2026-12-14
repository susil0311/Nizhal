package moe.susil.nizhal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
fun Landscape(hour: Int) {
    val t = LanguageMode.current
    val night = hour !in 6..18
    val dusk = hour in 16..18
    val colors = when {
        night -> listOf(0xff101b39,0xff38497a,0xff958ebb)
        dusk -> listOf(0xff513451,0xffdc765e,0xffffd68c)
        else -> listOf(0xff184d78,0xff62b3cd,0xffffe1a1)
    }.map { Color(it) }
    val motion = rememberInfiniteTransition(label="Sky")
    val drift by motion.animateFloat(-1f,1f,infiniteRepeatable(tween(14000),RepeatMode.Reverse),label="Clouds")
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Brush.verticalGradient(colors))) {
        Canvas(Modifier.matchParentSize()) {
            val w=size.width
            val h=size.height
            val sun=Offset(w*.81f,h*.53f)
            val r=minOf(w*.094f,h*.17f)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(.45f),Color.Transparent),sun,r*2.4f),r*2.4f,sun)
            drawCircle(if(night) Color.White else Color(0xffffe49f),r,sun)
            if(night) repeat(23) {
                drawCircle(Color.White.copy(.65f),1.dp.toPx(),Offset(w*((it*37)%97)/97f,h*((it*17)%61)/100f))
            }
            repeat(3) {
                val x=w*(.12f+it*.33f+drift*.046f)
                val y=h*(.56f+it*.043f)
                drawLine(Color.White.copy(.32f),Offset(x,y),Offset(x+w*.16f,y),4.dp.toPx(),StrokeCap.Round)
            }
            fun hill(color:Color, a:Float,b:Float,c:Float,d:Float) {
                drawPath(Path().apply {
                    moveTo(0f,h*a)
                    cubicTo(.38f*w,h*b,.59f*w,h*c,w,h*d)
                    lineTo(w,h); lineTo(0f,h); close()
                },color)
            }
            hill(Color(0xff526881),.76f,.36f,1.12f,.55f)
            hill(Color(0xff284859),.62f,.98f,.53f,.83f)
            hill(Color(0xff10263c),.81f,.93f,.8f,.84f)
            val u=minOf(w/340,h/190)
            val base=Offset(w*.61f,h*.85f)
            fun rect(x:Int,y:Int,width:Int,height:Int,color:Color) =
                drawRoundRect(color,base+Offset(x*u,y*u),Size(width*u,height*u),CornerRadius(3*u))
            rect(0,-29,63,28,Gold)
            repeat(6) { rect(3+it*10,-25,8,12,Color(0xff19324a)) }
            rect(0,-9,63,3,Color.White)
            for(x in listOf(12,51)) {
                val wheel=base+Offset(x*u,-2*u)
                drawCircle(Color(0xff08162b),6*u,wheel)
                drawCircle(Color.White,2*u,wheel)
            }
        }
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(.32f),Color.Transparent)))
            .padding(start=22.dp,top=21.dp,end=22.dp,bottom=116.dp)) {
            Text(when {
                hour<12 -> t("Good morning","காலை வணக்கம்")
                hour<17 -> t("Good afternoon","மதிய வணக்கம்")
                else -> t("Good evening","மாலை வணக்கம்")
            },color=Color.White,fontSize=27.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold)
            Text(t("Where are you headed?","எங்கே செல்கிறீர்கள்?"),color=Color.White)
        }
    }
}
