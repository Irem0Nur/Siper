package com.siper.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.text.font.FontWeight
import com.siper.app.R
import com.siper.app.ui.theme.*
import kotlin.math.*

private val light = intArrayOf(R.drawable.light_studio_0,R.drawable.light_studio_1,R.drawable.light_studio_2,R.drawable.light_studio_3,R.drawable.light_studio_4,R.drawable.light_studio_5,R.drawable.light_studio_6,R.drawable.light_studio_7,R.drawable.light_studio_8)
private val dark = intArrayOf(R.drawable.dark_studio_0,R.drawable.dark_studio_1,R.drawable.dark_studio_2,R.drawable.dark_studio_3,R.drawable.dark_studio_4,R.drawable.dark_studio_5,R.drawable.dark_studio_6,R.drawable.dark_studio_7,R.drawable.dark_studio_8)

@Composable
internal fun Studio(title:String, art:Int, names:List<String> = emptyList(), scanning:Boolean=false) {
    val c = siperColors
    val ratio = when(art) { 6 -> 1f; 7 -> 3f; 8 -> 1.85f; 2,5 -> 1.6f; else -> 1.12f }
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min=96.dp)) {
        val size = maxWidth / ratio
        Image(painterResource((if(c.dark) dark else light)[art]),null,
            Modifier.align(if(art==8) Alignment.CenterStart else Alignment.CenterEnd)
                .width(if(art==7) maxWidth else size).height(size).drawWithContent {
                    drawContent()
                    drawRect(Brush.horizontalGradient(*(if(art==8)
                        arrayOf(0.72f to Color.Transparent,1f to c.background)
                        else arrayOf(0f to c.background,.18f to Color.Transparent,.91f to Color.Transparent,1f to c.background))))
                    drawRect(Brush.verticalGradient(0f to c.background,.26f to Color.Transparent,
                        .87f to Color.Transparent,1f to c.background))
                },contentScale=ContentScale.Crop)
        if(art==8) {
            Text(title.take(1).uppercase(), Modifier.offset(x=size*.495f,y=size*.54f),
                fontFamily=EditorialSerif,fontSize=32.sp,color=Color(0xff292d32))
            Text(title, Modifier.align(Alignment.CenterEnd).fillMaxWidth(.48f),fontSize=23.sp,
                lineHeight=27.sp,fontFamily=EditorialSerif,color=c.text)
        } else Text(title,Modifier.padding(start=4.dp,top=8.dp),
            fontFamily=EditorialSerif,fontSize=36.sp,lineHeight=35.sp,color=c.text)
        if(art==6) Network(names,Modifier.size(size))
        if(scanning) ScanMotion(art==4,Modifier.align(Alignment.CenterEnd).size(size))
    }
}

@Composable
private fun ScanMotion(audio:Boolean,modifier:Modifier) {
    val moving = android.animation.ValueAnimator.areAnimatorsEnabled()
    val phase = if(moving) rememberInfiniteTransition(label="scan").animateFloat(0f,6.28318f,
        infiniteRepeatable(tween(1900,easing=LinearEasing)),label="glints") else null
    Canvas(modifier) {
        val t=phase?.value ?: 0f
        val w=size.width
        if(audio) repeat(47) { i ->
            val x=w*(.04f+i*.02f)
            val h=w*(.012f+.09f*abs(sin(i*2f+t)*cos(i*.13f-t)))
            drawLine(Color(0xffffd591),Offset(x,w*.76f-h),Offset(x,w*.76f+h),w*.009f,StrokeCap.Round)
        } else repeat(150) { i ->
            val a=i*2.4f+t
            val radius=w*(.43f+.045f*sin(i*4f))
            drawCircle(if(i%3==0) Color(0xffdca754) else Color.White,w*(.002f+.003f*abs(sin(i+t))),
                Offset(w*.53f+radius*cos(a),w*.62f+radius*(.54f*sin(a)-.18f*cos(a))))
        }
    }
}

@Composable
internal fun Frost(modifier:Modifier=Modifier,body:@Composable ColumnScope.()->Unit) {
    val c=siperColors
    val shape=RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().shadow(3.dp,shape)
        .background(Brush.linearGradient(listOf(c.surface,c.background,c.surface.copy(alpha=.68f))))
        .border(1.dp,Brush.linearGradient(listOf(c.glass,c.metal,c.glass)),shape).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(9.dp),content=body)
}

@Composable
internal fun Verdict(level:String,score:Int?,reasons:List<String>) {
    RiskDial(level,score)
    if(reasons.isNotEmpty()) Frost {
        Text("Risk nedenleri",style=MaterialTheme.typography.titleLarge)
        reasons.forEach { Text("•  $it",style=MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
internal fun ScanPage(audio:Boolean,padding:PaddingValues) {
    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement=Arrangement.spacedBy(20.dp)) {
        Studio(if(audio) "Ses kaydı\ninceleniyor." else "Mesajın\ninceleniyor.",if(audio) 4 else 1,scanning=true)
        if(android.animation.ValueAnimator.areAnimatorsEnabled())
            LinearProgressIndicator(Modifier.fillMaxWidth(),color=Color(0xffcc8428))
        Text("Risk işaretleri değerlendiriliyor.",style=MaterialTheme.typography.titleMedium)
    }
}
