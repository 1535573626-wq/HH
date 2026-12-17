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
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import androidx.compose.foundation.interaction.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.animateFloatAsState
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
fun Gear(s:Session) {
    if(!s.inLobby) { Spacer(Modifier.size(56.dp)); return }
    Canvas(Modifier.size(56.dp).clip(CircleShape).background(glass).border(1.dp,Color.White.copy(.45f),CircleShape)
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

private val colors=listOf(0xFF75C9FF,0xFFFFBC76,0xFFC3AAFF).map { Color(it) }
private val names=listOf("清洁","整理","设计")
private val captions=listOf("立即开扫","对比房间","试摆家具")
private val destinations=listOf(Page.PLAY,Page.ORGANIZE,Page.DESIGN)
val Session.inLobby get()=page==Page.LOBBY && !compact && dialog==null && !environments

@Composable
fun ModeCard(s:Session,i:Int,art:ImageBitmap) {
    val frame=Modifier.size(314.dp,362.dp)
    if(!s.inLobby) { Spacer(frame); return }
    val light=colors[i]
    val source=remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val down by source.collectIsPressedAsState()
    val target=when { down -> .96f; hovered -> 1.09f; else -> 1f }
    val magnification by animateFloatAsState(target,label="mode")
    val shape=RoundedCornerShape(42.dp)
    Box(frame.clip(shape).background(Brush.linearGradient(listOf(
        lerp(light,Color.White,.85f),lerp(light,Color.White,.42f),light)))
        .border(if(hovered) 4.dp else 2.dp,Color.White.copy(.8f),shape)
        .hoverable(source).clickable(interactionSource=source,indication=null) { s.openMode(destinations[i]) }) {
        Canvas(Modifier.fillMaxSize()) {
            val u=size.width/314f
            val glow=Offset(158*u,117*u)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(.72f),Color.Transparent),glow,171*u),171*u,glow)
            val base=Offset(157*u,235*u)
            scale(1f,.13f,base) {
                drawCircle(Brush.radialGradient(listOf(Color(0x550D1C37),Color.Transparent),base,110*u),110*u,base)
            }
            val side=(if(i==2) 233 else 242)*u*magnification
            drawImage(art,IntOffset(i*724,0),IntSize(724,724),
                IntOffset(((size.width-side)/2).roundToInt(),(134*u-side*.5f).roundToInt()),
                IntSize(side.roundToInt(),side.roundToInt()),filterQuality=FilterQuality.High)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent,Color.White.copy(.78f)),250*u))
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=28.dp,vertical=21.dp),
            horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Column {
                Label(names[i],34,ink,true)
                Label(captions[i],18,Color(0xFF3A4A63))
            }
            Canvas(Modifier.size(50.dp).background(if(hovered) ink else Color.White.copy(.76f), CircleShape)) {
                val c=if(hovered) Color.White else ink
                val u=size.width/50
                drawLine(c,Offset(15*u,25*u),Offset(35*u,25*u),3*u,StrokeCap.Round)
                for(sign in listOf(1,-1)) drawLine(c,Offset(35*u,25*u),Offset(26*u,(25+sign*9)*u),3*u,StrokeCap.Round)
            }
        }
    }
}

@Composable
fun Brand(d:Int=42) {
    Canvas(Modifier.size(d.dp)) {
        val u=size.width/48f
        val path=Path().apply {
            moveTo(5*u,21*u); lineTo(24*u,5*u); lineTo(43*u,21*u)
            lineTo(43*u,40*u); lineTo(5*u,40*u); close()
        }
        drawPath(path,Color.White,style=Stroke(4*u,join=StrokeJoin.Round))
        val star=Path().apply {
            moveTo(24*u,14*u)
            quadraticBezierTo(25*u,25*u,36*u,26*u)
            quadraticBezierTo(25*u,27*u,24*u,38*u)
            quadraticBezierTo(23*u,27*u,12*u,26*u)
            quadraticBezierTo(23*u,25*u,24*u,14*u)
        }
        drawPath(star,accent)
    }
}

@Composable
fun LobbyHeader(s:Session) {
    val holiday=Festival.on(s.today)
    val shape=RoundedCornerShape(42.dp)
    Row(Modifier.size(652.dp,86.dp).clip(shape).background(glass).border(1.dp,Color.White.copy(.45f),shape)
        .padding(horizontal=18.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        if(s.inLobby) {
            Chip("‹  返回") { s.back() }
            Strip { Brand(); Label("House Hero",35,Color.White,true) }
            Label(holiday?.let { "${it.title}特别篇" } ?: "Lv. ${s.hero.level}    ",20,holiday?.let {Color(it.glove.tint)} ?: accent,true)
        }
    }
}

@Composable
fun LobbyActions(s:Session) {
    Row(Modifier.size(606.dp,118.dp).clip(RoundedCornerShape(59.dp)).background(glass)
        .border(1.dp,Color.White.copy(.38f),RoundedCornerShape(59.dp)).padding(horizontal=22.dp),
        horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
        if(s.inLobby) {
            Box(Modifier.width(130.dp),contentAlignment=Alignment.Center) { Chip("自定义清洁") { s.openMode(Page.SETUP) } }
            Row(Modifier.clip(CircleShape).clickable { s.changePage(Page.STATS) }.padding(6.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Avatar(s.hero.face,88)
                Column {
                    Label(s.hero.name,20,Color.White,true)
                    Label("个人主页",16,sub)
                }
            }
            Box(Modifier.width(130.dp),contentAlignment=Alignment.Center) { Chip("房间风格") { s.environments=true } }
        }
    }
}

@Composable
fun Environment(s:Session) {
    Column(Modifier.width(860.dp).clip(RoundedCornerShape(44.dp)).background(glass).padding(36.dp),
        verticalArrangement=Arrangement.spacedBy(25.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Label("房间风格",32,Color.White,true)
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Realm.entries.forEach { r->
                Column(Modifier.width(182.dp).clip(RoundedCornerShape(24.dp))
                    .background(if(s.realm==r && s.opacity>0) accent else tile)
                    .clickable { s.switchTheme(r) }.padding(5.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    val assets=LocalContext.current.assets
                    val image=remember(r) { assets.open("${r.texture}.png").use {
                        android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply { inSampleSize=2 })!!.asImageBitmap()
                    } }
                    Image(image,null,Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(20.dp)),contentScale=ContentScale.Crop)
                    Spacer(Modifier.height(8.dp))
                    Label(r.title,19,if(s.realm==r && s.opacity>0) ink else Color.White,true)
                    Spacer(Modifier.height(5.dp))
                }
            }
        }
        Strip { Label("透视",18,sub); Dial(s); Label("全景",18,sub) }
        Label("请原地预览。开始劳动时会自动恢复透视。",18,sub)
        Strip {
            Chip("恢复透视") { s.turn(0) }
            Chip("看全景") { if(s.coverage==0) s.turn(100); s.environments=false; s.compact=true }
            Chip("返回大厅",true) { s.environments=false }
        }
    }
}

@Composable
fun Roles(s:Session) {
    val scroll=rememberScrollState()
    Strip { Brand(58); Label("House Hero",50,Color.White,true) }
    Label(if(s.heroes.isEmpty()) "创建角色，开始你的第一次清洁" else "今天，谁来出发？",24,sub)
    Row(Modifier.horizontalScroll(scroll),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        s.heroes.forEach { h ->
            Column(Modifier.width(190.dp).clip(RoundedCornerShape(34.dp)).background(Brush.verticalGradient(listOf(helmets[h.face].copy(.30f),tile))).border(1.dp,Color.White.copy(.35f),RoundedCornerShape(34.dp)).clickable { s.login(h) }.padding(16.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Avatar(h.face,118)
                Label(h.name,21,Color.White,true)
                Label("Lv. ${h.level}",17,accent)
            }
        }
        Column(Modifier.size(190.dp,216.dp).clip(RoundedCornerShape(26.dp)).background(accent.copy(.13f)).clickable { s.create() },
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
