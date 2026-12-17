package com.hh.sweepscape.content

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import com.hh.sweepscape.R
import kotlin.math.*

private val helmets=listOf(0xFF46D0FD,0xFFFF966A,0xFFB89AFF,0xFF87E6A6).map { Color(it) }

@Composable
fun Avatar(face:Int,diameter:Int,action:(()->Unit)?=null,selected:Boolean=false) {
    val tint=helmets[face%helmets.size]
    val button=if(action==null) Modifier else Modifier.semantics { contentDescription="头像 ${face+1}" }.clickable(onClick=action)
    Canvas(Modifier.size(diameter.dp).clip(CircleShape).then(button)) {
        val u=size.width/100
        fun p(x:Int,y:Int)=Offset(x*u,y*u)
        fun pill(x:Int,y:Int,w:Int,h:Int,r:Int,c:Color)=drawRoundRect(c,p(x,y),Size(w*u,h*u),CornerRadius(r*u))
        drawCircle(Brush.linearGradient(listOf(tint,lerp(tint,ink,.5f))))
        drawCircle(if(selected) accent else Color.White.copy(.65f),48*u,style=Stroke((if(selected) 4 else 2)*u))
        drawCircle(ink,36*u,p(50,112))
        pill(46,18,8,20,4,ink)
        drawCircle(accent,6*u,p(50,16))
        pill(10,44,80,20,8,ink)
        pill(15,27,70,52,22,Color(0xFFD9E8FB))
        pill(16,26,68,48,22,Color.White)
        pill(21,35,58,34,17,ink)
        for(x in listOf(38,62)) {
            if(face%2==1) drawArc(tint,180f,180f,false,p(x-5,47),Size(10*u,12*u),style=Stroke(4*u,cap=StrokeCap.Round))
            else pill(x-3,45,6,13,3,tint)
        }
        if(face>=2) drawArc(tint,15f,150f,false,p(45,54),Size(10*u,7*u),style=Stroke(2*u))
        pill(43,85,14,6,3,tint)
    }
}

@Composable
fun GloveBadge(glove:Glove,d:Int=44) {
    Canvas(Modifier.size(d.dp)) {
        val u=size.width/50
        val c=Color(glove.tint)
        for(i in 0..3) {
            val y=listOf(8,3,5,10)[i]*u
            drawLine(c,Offset((15+8*i)*u,y),Offset((15+8*i)*u,29*u),7*u,StrokeCap.Round)
        }
        drawLine(c,Offset(6*u,22*u),Offset(17*u,35*u),9*u,StrokeCap.Round)
        drawRoundRect(c,Offset(12*u,20*u),Size(30*u,21*u),CornerRadius(8*u))
        drawRoundRect(lerp(c,ink,.38f),Offset(15*u,39*u),Size(24*u,8*u),CornerRadius(3*u))
        drawCircle(ink,5*u,Offset(27*u,29*u))
        drawCircle(Color.White,2*u,Offset(27*u,29*u))
    }
}

@Composable
private fun Gear(s:Session) {
    Canvas(Modifier.size(56.dp).clip(CircleShape).background(tile)
        .semantics { contentDescription="设置" }.clickable { s.changePage(Page.SETTINGS) }) {
        val u=size.width/56
        repeat(8) { i->rotate(i*45f) {
            drawLine(Color.White,center-Offset(0f,10*u),center-Offset(0f,14*u),5*u,StrokeCap.Round)
        } }
        drawCircle(Color.White,10*u,style=Stroke(6*u))
    }
}

@Composable
fun Dial(s:Session) {
    Strip {
        Chip("−") { s.turn(s.coverage-10) }
        Box(Modifier.size(90.dp),contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize().semantics { contentDescription="全景覆盖率" }.pointerInput(s) {
                awaitEachGesture {
                    fun adjust(pos:Offset) {
                        val p=pos-Offset(size.width/2f,size.height/2f)
                        val angle=atan2(p.x,-p.y)*180/PI
                        if(p.getDistance()>size.width*.16f) s.turn(((angle+135)*100/270).roundToInt())
                    }
                    val first=awaitFirstDown()
                    adjust(first.position)
                    first.consume()
                    while(true) {
                        val c=awaitPointerEvent().changes.firstOrNull { it.id==first.id } ?: break
                        if(!c.pressed) break
                        adjust(c.position)
                        c.consume()
                    }
                }
            }) {
                val inset=size.width*.09f
                val arc=Size(size.width-2*inset,size.height-2*inset)
                val style=Stroke(size.width*.07f,cap=StrokeCap.Round)
                drawArc(tile,135f,270f,false,Offset(inset,inset),arc,style=style)
                drawArc(accent,135f,2.7f*s.coverage,false,Offset(inset,inset),arc,style=style)
                rotate(-135f+2.7f*s.coverage) { drawCircle(Color.White,inset*.7f,Offset(center.x,inset)) }
            }
            Label("${s.coverage}%",19,Color.White,true)
        }
        Chip("＋") { s.turn(s.coverage+10) }
    }
}

@Composable
private fun ModeCards(s:Session) {
    val art=ImageBitmap.imageResource(R.drawable.modes)
    val destinations=listOf(Page.SETUP,Page.ORGANIZE,Page.DESIGN)
    Row(horizontalArrangement=Arrangement.spacedBy(18.dp)) {
        listOf("清洁","整理","设计").forEachIndexed { i,title ->
            val shape=RoundedCornerShape(32.dp)
            Box(Modifier.size(296.dp,312.dp).clip(shape).clickable { s.changePage(destinations[i]) }
                .border(2.dp,Color.White.copy(.38f),shape)) {
                Canvas(Modifier.fillMaxSize()) {
                    drawImage(art,IntOffset(512*i+2,223),IntSize(508,536),IntOffset.Zero,IntSize(size.width.roundToInt(),size.height.roundToInt()))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent,Color(0xCA0A1125)),startY=size.height*.56f))
                }
                Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal=23.dp,vertical=18.dp),
                    horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Label(title,34,Color.White,true)
                    Box(Modifier.size(39.dp).background(Color.White.copy(.24f),CircleShape),contentAlignment=Alignment.Center) { Label("›",28) }
                }
            }
        }
    }
}

@Composable
fun Lobby(s:Session) {
    val holiday=Festival.on(s.today)
    val tint=holiday?.let { Color(it.glove.tint) } ?: accent
    Column(Modifier.fillMaxSize().padding(horizontal=40.dp,vertical=26.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            Chip("‹  返回") { s.back() }
            Label(if(holiday==null) "House Hero" else "House Hero   ·   ${holiday.title}特别篇",37,tint,true)
            if(s.opacity>0) Chip("看全景") { s.compact=true } else Label("Lv. ${s.hero.level}    ",22,tint,true)
        }
        ModeCards(s)
        Row(Modifier.fillMaxWidth().height(210.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            Column(Modifier.width(335.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Label("房间风格",18,sub,true)
                Realm.entries.chunked(2).forEach { pair ->
                    Strip { pair.forEach { r -> Chip(r.title,s.realm==r && s.opacity>0) { s.switchTheme(r) } } }
                }
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Avatar(s.hero.face,96,{ s.changePage(Page.STATS) })
                Label(s.hero.name,19,Color.White,true)
                Gear(s)
            }
            Column(Modifier.width(335.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Label("全景覆盖   ·   请原地预览",18,sub)
                Dial(s)
                Chip("恢复透视",s.coverage==0) { s.turn(0) }
            }
        }
    }
}

@Composable
fun Roles(s:Session) {
    val scroll=rememberScrollState()
    Label("House Hero",48,accent,true)
    Label(if(s.heroes.isEmpty()) "先创建你的第一位英雄" else "今天，谁来出发？",26)
    Row(Modifier.horizontalScroll(scroll),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        s.heroes.forEach { h ->
            Column(Modifier.width(174.dp).clip(RoundedCornerShape(26.dp)).background(tile).clickable { s.login(h) }.padding(16.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Avatar(h.face,108)
                Label(h.name,21,Color.White,true)
                Label("Lv. ${h.level}",17,accent)
            }
        }
        Column(Modifier.size(174.dp,208.dp).clip(RoundedCornerShape(26.dp)).background(accent.copy(.13f)).clickable { s.create() },
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Box(Modifier.size(94.dp).border(2.dp,accent,CircleShape),contentAlignment=Alignment.Center) { Label("＋",46,accent) }
            Spacer(Modifier.height(15.dp))
            Label("新建角色",21,accent,true)
        }
    }
    if(s.heroes.size>3) Strip { Chip("上一组") { scroll.dispatchRawDelta(-500f) }; Chip("下一组") { scroll.dispatchRawDelta(500f) } }
}

@Composable
fun Create(s:Session) {
    Label("选一个头像",26,Color.White,true)
    Strip { helmets.indices.forEach { i->Avatar(i,112,{ s.face=i },i==s.face) } }
    Strip {
        Label("昵称",20,sub)
        BasicTextField(s.name,{ s.name=it.take(8) },Modifier.width(262.dp).clip(RoundedCornerShape(16.dp))
            .background(tile).padding(16.dp),singleLine=true,textStyle=TextStyle(color=Color.White,fontSize=22.sp),cursorBrush=SolidColor(accent))
    }
    Chip("下一步",true) { s.confirmName() }
}
