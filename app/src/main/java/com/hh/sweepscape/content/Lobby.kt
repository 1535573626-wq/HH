package com.hh.sweepscape.content

import androidx.compose.foundation.*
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

@Composable
internal fun GloveFallback(glove:Glove,d:Int) {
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
    val gear=remember { MutableInteractionSource() }
    val hovered by gear.collectIsHoveredAsState()
    Canvas(Modifier.size(56.dp).panel(28).hoverable(gear)
        .then(if(hovered) Modifier.background(softMint).border(3.dp,focusRing,CircleShape) else Modifier)
        .semantics { contentDescription="设置" }.spatialHoverEffect().clickable { s.changePage(Page.SETTINGS) }) {
        val u=size.width/56
        repeat(8) { i->rotate(i*45f) {
            drawLine(ink,center-Offset(0f,10*u),center-Offset(0f,14*u),5*u,StrokeCap.Round)
        } }
        drawCircle(ink,10*u,style=Stroke(6*u))
    }
}

private val modeColors=listOf(accent,copper,plum)
private val modeSurfaces=listOf(Color(0xFFABF0DF),Color(0xFFFFD5AE),Color(0xFFDCD2FF))
private val names=listOf("清洁","整理","设计")
private val captions=listOf("立即开扫","对比房间","试摆家具")
private val destinations=listOf(Page.PLAY,Page.ORGANIZE,Page.DESIGN)
val Session.inLobby get()=page==Page.LOBBY && !compact && dialog==null && !environments

@Composable
fun ModeCard(s:Session,i:Int,art:ImageBitmap) {
    val frame=Modifier.size(314.dp,362.dp)
    if(!s.inLobby) { Spacer(frame); return }
    val light=modeSurfaces[i]
    val tone=modeColors[i]
    val source=remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val down by source.collectIsPressedAsState()
    var loaded by remember(i) { mutableStateOf(false) }
    val target=when { down -> .96f; hovered -> 1.09f; else -> 1f }
    val magnification by animateFloatAsState(target,label="mode")
    val shape=RoundedCornerShape(38.dp)
    Box(frame.panel(38,Brush.verticalGradient(
        0f to lerp(light,Color.White,.62f),.46f to light,.76f to Color.White))
        .then(if(hovered) Modifier.border(4.dp,tone,shape) else Modifier)
        .hoverable(source).spatialHoverEffect().clickable(interactionSource=source,indication=null) { s.openMode(destinations[i]) }) {
        Canvas(Modifier.fillMaxSize()) {
            val u=size.width/314f
            val glow=Offset(157*u,126*u)
            val radius=110*u*magnification
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(.93f),Color.Transparent),glow,radius),radius,glow)
            drawCircle(Color.White.copy(.55f),radius,glow,style=Stroke(2*u))
            drawArc(tone.copy(.23f),-72f+i*80,84f,false,glow-Offset(radius,radius),Size(radius*2,radius*2),
                style=Stroke(3*u,cap=StrokeCap.Round))
            // A pair of highlights and a soft contact shadow ground each miniature.
            for(j in 0..1) {
                val x=(if(j==0) 43f else 267f)*u
                val y=(if(j==0) 63f else 182f)*u
                val r=(if(j==0) 9f else 6f)*u
                drawPath(Path().apply {
                    moveTo(x,y-r*1.3f)
                    quadraticTo(x,y,x+r,y); quadraticTo(x,y,x,y+r*1.3f)
                    quadraticTo(x,y,x-r,y); quadraticTo(x,y,x,y-r*1.3f); close()
                },Color.White)
            }
            val base=Offset(157*u,226*u)
            scale(1f,.16f,base) {
                drawCircle(Brush.radialGradient(listOf(tone.copy(.28f),Color.Transparent),base,110*u),110*u,base)
            }
            val side=(if(i==2) 222 else 230)*u*magnification
            if(!loaded) drawImage(art,IntOffset(i*724,0),IntSize(724,724),
                IntOffset(((size.width-side)/2).roundToInt(),(127*u-side*.5f).roundToInt()),
                IntSize(side.roundToInt(),side.roundToInt()),filterQuality=FilterQuality.High)
        }
        val model=when(i) { 0->"vacuum"; 1->"chair"; else->"loft" }
        Mini(model,198,if(hovered) 18f else 0f,Modifier.align(Alignment.TopCenter).padding(top=32.dp)
            .offset { IntOffset(((1-i)*31).dp.roundToPx(),if(hovered) (-7).dp.roundToPx() else 0) }) { loaded=it }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=28.dp,vertical=21.dp),
            horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Column {
                Label(names[i],35,ink,true)
                Label(captions[i],19,tone,true)
            }
            Canvas(Modifier.size(50.dp).background(if(hovered) ink else tone,CircleShape)) {
                val c=Color.White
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
        drawPath(path,ink,style=Stroke(4*u,join=StrokeJoin.Round))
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
    Row(Modifier.size(652.dp,86.dp).panel(43)
        .padding(horizontal=18.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        if(s.inLobby) {
            Chip("‹  返回") { s.back() }
            Strip { Brand(); Label("House Hero",35,ink,true) }
            Label(holiday?.let { "${it.title}特别篇" } ?: "Lv. ${s.hero.level}    ",20,if(holiday==Festival.HALLOWEEN) copper else accent,true)
        }
    }
}

@Composable
fun LobbyActions(s:Session) {
    Row(Modifier.size(634.dp,118.dp).panel(55).padding(horizontal=20.dp),
        horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
        if(s.inLobby) {
            Box(Modifier.width(130.dp),contentAlignment=Alignment.Center) { Chip("自定义清洁") { s.openMode(Page.SETUP) } }
            val profile=remember { MutableInteractionSource() }
            val hover by profile.collectIsHoveredAsState()
            Row(Modifier.clip(CircleShape).hoverable(profile)
                .then(if(hover) Modifier.background(softMint).border(3.dp,focusRing,CircleShape) else Modifier)
                .spatialHoverEffect().clickable { s.changePage(Page.STATS) }.padding(6.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                HeroModel(s.hero.face,s.hero.glove,84)
                Column {
                    Label(s.hero.name,20,ink,true)
                    Label("个人主页",16,sub)
                }
            }
            Box(Modifier.width(130.dp),contentAlignment=Alignment.Center) { Chip("房间风格") { s.environments=true } }
        }
    }
}

@Composable
fun Environment(s:Session) {
    Column(Modifier.width(860.dp).panel(44).padding(36.dp),
        verticalArrangement=Arrangement.spacedBy(25.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Label("房间风格",32,ink,true)
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Realm.entries.forEach { r->
                val selected=s.realm==r
                val source=remember { MutableInteractionSource() }
                val hover by source.collectIsHoveredAsState()
                Column(Modifier.width(182.dp).card(25,selected=selected,hover=hover)
                    .hoverable(source).spatialHoverEffect().semantics { this.selected=selected }
                    .clickable { s.switchTheme(r) }.padding(7.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    val assets=LocalContext.current.assets
                    val image=remember(r) { assets.open("${r.texture}.png").use {
                        android.graphics.BitmapFactory.decodeStream(it,null,android.graphics.BitmapFactory.Options().apply { inSampleSize=2 })!!.asImageBitmap()
                    } }
                    Image(image,null,Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(20.dp)),contentScale=ContentScale.Crop)
                    Spacer(Modifier.height(8.dp))
                    Label((if(selected) "✓ " else "")+r.title,19,if(selected) accent else ink,true)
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
    Strip { Brand(58); Label("House Hero",50,ink,true) }
    Label(if(s.heroes.isEmpty()) "创建角色，开始你的第一次清洁" else "今天，谁来出发？",24,sub)
    Row(Modifier.horizontalScroll(scroll),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        s.heroes.forEach { h ->
            val source=remember(h.id) { MutableInteractionSource() }
            val hover by source.collectIsHoveredAsState()
            val current=s.lastPlayer?.id==h.id
            Column(Modifier.size(216.dp,258.dp)
                .card(32,base=lerp(Color.White,Color(h.glove.tint),.13f),selected=current,hover=hover)
                .hoverable(source).spatialHoverEffect().clickable { s.login(h) }.padding(12.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(158.dp),contentAlignment=Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Color.White.copy(.58f),size.width*.46f)
                    }
                    HeroModel(h.face,h.glove,142,if(hover) 13f else 0f)
                }
                Label(h.name,21,ink,true)
                Label("Lv. ${h.level}",17,accent,true)
            }
        }
        val add=remember { MutableInteractionSource() }
        val hover by add.collectIsHoveredAsState()
        Column(Modifier.size(216.dp,258.dp).card(32,base=Color.White,hover=hover)
            .hoverable(add).spatialHoverEffect().clickable { s.create() },
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Box(Modifier.size(92.dp).background(softMint,CircleShape),contentAlignment=Alignment.Center) { Label("＋",48,accent) }
            Spacer(Modifier.height(22.dp))
            Label("新建角色",21,ink,true)
        }
    }
    s.lastPlayer?.let { h->
        Chip("${h.name}  ·  ${if(s.room.demo) "扫描后开扫" else "一键开扫"}",true) { s.quickPlay(h) }
    }
    if(s.heroes.size>3) Strip { Chip("上一组") { scroll.dispatchRawDelta(-500f) }; Chip("下一组") { scroll.dispatchRawDelta(500f) } }
}

@Composable
fun Create(s:Session) {
    Wardrobe(s,create=true)
    Strip {
        Label("昵称",20,sub)
        val field=remember { MutableInteractionSource() }
        val focused by field.collectIsFocusedAsState()
        val hovered by field.collectIsHoveredAsState()
        BasicTextField(s.name,{ s.name=it.take(8) },
            Modifier.width(262.dp).hoverable(field).card(18,hover=focused || hovered).padding(16.dp),
            interactionSource=field,singleLine=true,textStyle=TextStyle(color=ink,fontSize=22.sp),
            cursorBrush=SolidColor(accent))
    }
    Chip("下一步",true) { s.confirmName() }
}
