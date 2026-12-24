package com.siper.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.siper.app.R
import com.siper.app.ui.theme.*

internal val steel = Brush.linearGradient(listOf(Color(0xff77716a), Color.White,
    Color(0xff948879),Color(0xffeee7da),Color(0xff605e5b)))

@Composable
internal fun signal(level: String): Color = when(level.uppercase()) {
    "LOW" -> if(siperColors.dark) Color(0xff81d6a2) else Color(0xff176338)
    "MEDIUM" -> if(siperColors.dark) Color(0xffffbb50) else Color(0xff905000)
    "HIGH" -> if(siperColors.dark) Color(0xffff8078) else Color(0xffa11e17)
    else -> siperColors.muted
}

@Composable
internal fun RiskDial(level: String, score: Int?) {
    val tint = signal(level)
    val known = level.uppercase() in listOf("HIGH","MEDIUM","LOW")
    val c = siperColors
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.widthIn(max=216.dp).fillMaxWidth().aspectRatio(1f)
            .shadow(6.dp,CircleShape).background(steel).padding(5.dp)
            .background(c.background,CircleShape),contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(13.dp)) {
                val stroke = Stroke(13.dp.toPx(),cap=StrokeCap.Round)
                drawArc(c.metal,135f,270f,false,style=stroke)
                if(known && score != null) {
                    val sweep = score.coerceIn(0,100)*2.7f
                    drawArc(tint,135f,sweep,false,style=stroke)
                    drawArc(Color.White.copy(alpha=.35f),135f,sweep,false,style=Stroke(2.dp.toPx()))
                }
                drawCircle(steel,radius=size.minDimension*.405f,style=Stroke(2.dp.toPx()))
            }
            val font = with(LocalDensity.current){(maxWidth*.32f).toSp()}
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Text(if(known && score != null) score.toString() else "—",fontFamily=EditorialSerif,color=tint,fontSize=font,lineHeight=font)
                if(known && score != null) Text("/ 100",fontSize=font*.29f,color=c.muted)
            }
        }
        Text(if(known) riskLabel(level.uppercase()) else "Risk bilinmiyor",
            Modifier.padding(vertical=10.dp),color=tint,fontWeight=FontWeight.Bold,fontSize=22.sp)
    }
}

@Composable
internal fun Network(names: List<String>, modifier: Modifier) {
    val c = siperColors
    val points = when(names.size) {
        0 -> emptyList()
        1 -> listOf(Offset(.5f,.84f))
        2 -> listOf(Offset(.14f,.6f),Offset(.86f,.6f))
        else -> listOf(Offset(.14f,.55f),Offset(.86f,.55f),Offset(.5f,.87f))
    }
    val phase = if(points.isNotEmpty() && ValueAnimator.areAnimatorsEnabled())
        rememberInfiniteTransition(label="circle").animateFloat(0f,1f,
            infiniteRepeatable(tween(3200,easing=LinearEasing)),label="reflection") else null
    BoxWithConstraints(modifier) {
        val d = maxWidth
        Canvas(Modifier.fillMaxSize()) {
            val start=Offset(size.width*.5f,size.height*.54f)
            points.forEach { p ->
                val end=p*size.width
                drawLine(c.metal,start,end,5.dp.toPx())
                drawLine(steel,start,end,3.dp.toPx())
                val pos=start+(end-start)*(phase?.value ?: .5f)
                drawCircle(Brush.radialGradient(listOf(Color.White,Color.Transparent),pos,10.dp.toPx()),10.dp.toPx(),pos)
            }
        }
        Image(painterResource(c.inner),null,Modifier.offset(d*.38f,d*.45f).size(d*.24f))
        Image(painterResource(R.drawable.glass_amber),"Siper",Modifier.offset(d*.43f,d*.51f).size(d*.14f))
        points.forEachIndexed { i,p ->
            Box(Modifier.offset(d*(p.x-.085f),d*(p.y-.085f)).size(d*.17f).shadow(5.dp,CircleShape)
                .background(steel).padding(3.dp).border(1.dp,Color.DarkGray,CircleShape),
                contentAlignment=Alignment.Center) {
                Text(names[i].trim().take(1).uppercase(),color=Color.Black,fontFamily=EditorialSerif,
                    fontSize=with(LocalDensity.current){(d*.085f).toSp()})
            }
        }
    }
}

@Composable
internal fun ShieldLayers(sms:Boolean, notifications:Boolean, calls:Boolean) {
    Box(Modifier.size(180.dp),contentAlignment=Alignment.Center) {
        listOf(calls,notifications,sms).forEachIndexed { index,ok ->
            val amount=animateFloatAsState(if(ok) 1f else 0f,
                if(ValueAnimator.areAnimatorsEnabled()) tween(420) else snap(),label="permission")
            Image(painterResource(R.drawable.protect_shield),null,
                Modifier.size((180-index*25).dp).graphicsLayer {
                    alpha=.15f+.85f*amount.value
                    translationY=(1f-amount.value)*(-12).dp.toPx()
                })
        }
    }
}

@Composable
internal fun ThemeCards(change:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        for(dark in listOf(false,true)) {
            val selected=dark==siperColors.dark
            val shape=MaterialTheme.shapes.medium
            Column(Modifier.weight(1f).clip(shape).background(siperColors.background)
                .border(if(selected) 4.dp else 1.dp,steel,shape)
                .selectable(selected,role=Role.RadioButton){change(dark)},
                horizontalAlignment=Alignment.CenterHorizontally) {
                Box {
                    Image(painterResource(if(dark) R.drawable.home_zirh else R.drawable.home_siper),null,
                        Modifier.fillMaxWidth().aspectRatio(1f),contentScale=ContentScale.Crop)
                    if(selected) Icon(Icons.Filled.CheckCircle,null,Modifier.align(Alignment.TopEnd)
                        .padding(7.dp).background(Color.White,CircleShape),tint=Color(0xff423528))
                }
                Text(if(dark) "ZIRH" else "SİPER",Modifier.padding(vertical=10.dp),fontWeight=FontWeight.Bold)
            }
        }
    }
}
