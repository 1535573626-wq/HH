package com.hh.sweepscape.content

import androidx.compose.foundation.*
import androidx.compose.ui.res.imageResource
import com.hh.sweepscape.R
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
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
    val id=face.coerceIn(0,3)
    val art=ImageBitmap.imageResource(R.drawable.hero_team)
    val tint=helmets[id]
    val source=remember { MutableInteractionSource() }
    val hover by source.collectIsHoveredAsState()
    val scale by animateFloatAsState(if(hover || selected) 1.09f else 1f,label="portrait")
    val button=if(action==null) Modifier else Modifier.semantics { contentDescription="头像 ${id+1}" }
        .hoverable(source).spatialHoverEffect().clickable(interactionSource=source,indication=null,onClick=action)
    Canvas(Modifier.size(diameter.dp).clip(CircleShape).then(button)) {
        val d=size.width
        drawCircle(Brush.linearGradient(listOf(lerp(tint,Color.White,.32f),tint,lerp(tint,ink,.4f))))
        drawCircle(Brush.radialGradient(listOf(tint.copy(.1f),ink.copy(.80f)),center=Offset(.32f*d,.28f*d),radius=.75f*d),d*.47f)
        drawArc(Color.White.copy(.4f),207f,87f,false,Offset(.07f*d,.07f*d),Size(.86f*d,.86f*d),style=Stroke(d*.009f))
        val w=art.width/2
        val h=art.height/2
        val side=(d*scale).roundToInt()
        drawImage(art,IntOffset(id%2*w,id/2*h+5),IntSize(w,h-12),IntOffset(((d-side)/2).roundToInt(),(d-side+.025f*d).roundToInt()),
            IntSize(side,side),filterQuality=FilterQuality.High)
        drawCircle(if(selected) Color.White else tint.copy(.8f),d*.485f,style=Stroke(if(selected) d*.048f else d*.02f))
    }
}

@Composable
fun GloveBadge(glove:Glove,d:Int=44,selected:Boolean=false) {
    var loaded by remember(glove) { mutableStateOf(false) }
    Box(Modifier.size(d.dp)) {
        if(!loaded) GloveFallback(glove,d)
        Mini("glove${glove.ordinal}",d,if(selected) 22f else -13f) { loaded=it }
    }
}

@Composable
private fun GloveFallback(glove:Glove,d:Int) {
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
        .semantics { contentDescription="设置" }.spatialHoverEffect().clickable { s.changePage(Page.SETTINGS) }) {
        val u=size.width/56
        repeat(8) { i->rotate(i*45f) {
            drawLine(Color.White,center-Offset(0f,10*u),center-Offset(0f,14*u),5*u,StrokeCap.Round)
        } }
        drawCircle(Color.White,10*u,style=Stroke(6*u))
    }
}

private val colors=listOf(0xFF3BF3FF,0xFFFF838C,0xFFBE8BFF).map { Color(it) }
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
    var loaded by remember(i) { mutableStateOf(false) }
    val target=when { down -> .96f; hovered -> 1.09f; else -> 1f }
    val magnification by animateFloatAsState(target,label="mode")
    val shape=RoundedCornerShape(30.dp,30.dp,30.dp,9.dp)
    Box(frame.clip(shape).background(Brush.linearGradient(listOf(
        lerp(ink,light,.27f),ink,Color(0xFF151434))))
        .border(if(hovered) 4.dp else 2.dp,light.copy(if(hovered) 1f else .7f),shape)
        .hoverable(source).spatialHoverEffect().clickable(interactionSource=source,indication=null) { s.openMode(destinations[i]) }) {
        Canvas(Modifier.fillMaxSize()) {
            val u=size.width/314f
            val glow=Offset(158*u,117*u)
            drawCircle(Brush.radialGradient(listOf(light.copy(.5f),Color.Transparent),glow,171*u),171*u,glow)
            for(k in 0..2) {
                val radius=(99+13*k)*u
                drawArc(light.copy(.52f-.1f*k),-68f+k*47f,233f,false,glow-Offset(radius,radius),
                    Size(radius*2,radius*2),style=Stroke(if(k==0) 2*u else u))
            }
            for(k in 0..4) drawLine(light.copy(.94f-.14f*k),Offset((23+8*k)*u,30*u),Offset((29+8*k)*u,20*u),3*u)
            val base=Offset(157*u,235*u)
            scale(1f,.13f,base) {
                drawCircle(Brush.radialGradient(listOf(Color(0x550D1C37),Color.Transparent),base,110*u),110*u,base)
            }
            val side=(if(i==2) 233 else 242)*u*magnification
            if(!loaded) drawImage(art,IntOffset(i*724,0),IntSize(724,724),
                IntOffset(((size.width-side)/2).roundToInt(),(134*u-side*.5f).roundToInt()),
                IntSize(side.roundToInt(),side.roundToInt()),filterQuality=FilterQuality.High)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent,ink.copy(.96f)),213*u))
        }
        val model=when(i) { 0->"vacuum"; 1->"chair"; else->"loft" }
        Mini(model,198,if(hovered) 18f else 0f,Modifier.align(Alignment.TopCenter).padding(top=36.dp).offset(x=((1-i)*31).dp)) { loaded=it }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=28.dp,vertical=21.dp),
            horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Column {
                Label(names[i],34,Color.White,true)
                Label(captions[i],18,light)
            }
            Canvas(Modifier.size(50.dp).background(if(hovered) Color.White else light, CircleShape)) {
                val c=ink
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
            quadraticTo(25*u,25*u,36*u,26*u)
            quadraticTo(25*u,27*u,24*u,38*u)
            quadraticTo(23*u,27*u,12*u,26*u)
            quadraticTo(23*u,25*u,24*u,14*u)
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
            Row(Modifier.clip(CircleShape).spatialHoverEffect().clickable { s.changePage(Page.STATS) }.padding(6.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Avatar(s.hero.face,100)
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
                    .background(if(s.realm==r && s.coverage>0) accent else tile)
                    .spatialHoverEffect().clickable { s.switchTheme(r) }.padding(5.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    val assets=LocalContext.current.assets
                    val image=remember(r) { assets.open("${r.texture}.png").use {
                        android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply { inSampleSize=2 })!!.asImageBitmap()
                    } }
                    Image(image,null,Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(20.dp)),contentScale=ContentScale.Crop)
                    Spacer(Modifier.height(8.dp))
                    Label(r.title,19,if(s.realm==r && s.coverage>0) ink else Color.White,true)
                    Spacer(Modifier.height(5.dp))
                }
            }
        }
        Label("头显旋钮    ${s.coverage}%    ·    向左恢复透视，向右进入三维场景",20,accent,true)
        Label("原地体验，清洁或整理时请保持看得清真实环境。",18,sub)
        Strip {
            if(s.room.shell!=null) Chip(if(s.shellVisible) "关闭扫描换景" else "扫描换景",s.shellVisible) { s.toggleShell() }
            Chip("场景亮度 ${s.lighting}%") { s.changeLight() }
            Chip("收起窗口") {  s.environments=false; s.compact=true }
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
            Column(Modifier.width(216.dp).clip(RoundedCornerShape(34.dp)).background(Brush.verticalGradient(listOf(helmets[h.face].copy(.30f),tile))).border(1.dp,Color.White.copy(.35f),RoundedCornerShape(34.dp)).spatialHoverEffect().clickable { s.login(h) }.padding(16.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Avatar(h.face,156)
                Label(h.name,21,Color.White,true)
                Label("Lv. ${h.level}",17,accent)
            }
        }
        Column(Modifier.size(216.dp,254.dp).clip(RoundedCornerShape(26.dp)).background(accent.copy(.13f)).spatialHoverEffect().clickable { s.create() },
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Box(Modifier.size(94.dp).border(2.dp,accent,CircleShape),contentAlignment=Alignment.Center) { Label("＋",46,accent) }
            Spacer(Modifier.height(15.dp))
            Label("新建角色",21,accent,true)
        }
    }
    s.lastPlayer?.let { h->
        Chip("${h.name}  ·  ${if(s.room.demo) "扫描后开扫" else "一键开扫"}",true) { s.quickPlay(h) }
    }
    if(s.heroes.size>3) Strip { Chip("上一组") { scroll.dispatchRawDelta(-500f) }; Chip("下一组") { scroll.dispatchRawDelta(500f) } }
}

@Composable
fun Create(s:Session) {
    Label("选一个头像",26,Color.White,true)
    Strip { helmets.indices.forEach { i->Avatar(i,162,{ s.face=i },i==s.face) } }
    Strip {
        Label("昵称",20,sub)
        BasicTextField(s.name,{ s.name=it.take(8) },Modifier.width(262.dp).clip(RoundedCornerShape(16.dp))
            .background(tile).padding(16.dp),singleLine=true,textStyle=TextStyle(color=Color.White,fontSize=22.sp),cursorBrush=SolidColor(accent))
    }
    Chip("下一步",true) { s.confirmName() }
}
