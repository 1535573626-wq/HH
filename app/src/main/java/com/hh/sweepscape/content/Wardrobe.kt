package com.hh.sweepscape.content

import androidx.compose.foundation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

// Existing face and glove keys double as hair and kit IDs, including holiday rewards.
internal fun runner(face:Int,kit:Glove)="runner${face.coerceIn(0,3)}_${kit.ordinal}"

@Composable
internal fun HeroModel(face:Int,kit:Glove,d:Int,angle:Float=0f) {
    key(face,kit) {
        var ready by remember { mutableStateOf(false) }
        Box(Modifier.size(d.dp),contentAlignment=Alignment.Center) {
            if(!ready) GloveFallback(kit,d/3)
            Mini(runner(face,kit),d,angle) { ready=it }
        }
    }
}

@Composable
internal fun Showcase(name:String,title:String,on:Boolean,width:Int,size:Int,enabled:Boolean=true,
                      tint:Color=accent,action:()->Unit) {
    val input=remember { MutableInteractionSource() }
    val hover by input.collectIsHoveredAsState()
    val lift by animateDpAsState(if(hover && enabled) (-5).dp else 0.dp,label="pickup")
    val focus=on || hover
    val keyColor=when(tint) {
        accent -> accent
        plum -> plum
        else -> lerp(ink,tint,.31f)
    }
    val fill=if(enabled) Color.White else Color(0xFFE9EFF3)
    Column(Modifier.width(width.dp).card(if(width<100) 16 else 22,fill,on,hover,keyColor)
        .hoverable(input,enabled).spatialHoverEffect().semantics { selected=on; contentDescription=title }
        .clickable(enabled=enabled,interactionSource=input,indication=null,onClick=action)
        .padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        key(name) {
            Box(Modifier.size(size.dp),contentAlignment=Alignment.TopCenter) {
                Mini(name,size*4/5,if(hover && enabled) 20f else if(on) -9f else 0f,
                    Modifier.offset { IntOffset(0,lift.roundToPx()) }) {}
            }
        }
        Label(if(on) "✓ $title" else title,16,if(!enabled) sub else if(on) keyColor else ink,focus)
    }
}

@Composable
internal fun Wardrobe(s:Session,create:Boolean=false) {
    val h=s.hero
    val hair=if(create) s.face else h.face
    val suit=if(create) s.starter else h.glove
    val colors=listOf(Glove.MINT,Glove.CORAL,Glove.SKY,Glove.GOLD,Glove.PUMPKIN,Glove.SNOW)
    Row(Modifier.fillMaxWidth().height(315.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.SpaceEvenly) {
        Box(Modifier.size(302.dp),contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val dye=Color(suit.tint)
                drawCircle(lerp(Color.White,dye,.34f),size.width*.46f)
                drawCircle(Color.White.copy(.80f),size.width*.43f,style=androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                drawOval(ink.copy(.10f),androidx.compose.ui.geometry.Offset(size.width*.28f,size.height*.90f),
                    androidx.compose.ui.geometry.Size(size.width*.44f,size.height*.057f))
            }
            HeroModel(hair,suit,244,-8f)
        }
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("凌风","双丸","短波","卷云").forEachIndexed { i,label->
                    Showcase(runner(i,suit),label,hair==i,132,94) {
                        if(create) s.face=i else s.portrait(i)
                    }
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                colors.filter { !create || it.level==1 }.forEach { g->
                    val owned=if(create) g.level==1 else h.owns(g)
                    val label=when {
                        owned -> g.title
                        g.level>0 -> "Lv.${g.level}"
                        else -> Festival.entries.first { it.glove==g }.title
                    }
                    Showcase("glove${g.ordinal}",label,g==suit,if(create) 132 else 86,74,owned,Color(g.tint)) {
                        if(create) s.starter=g else s.equip(g)
                    }
                }
            }
        }
    }
}
