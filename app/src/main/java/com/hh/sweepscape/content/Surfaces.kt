package com.hh.sweepscape.content

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

// Text colours are independent of the much brighter kit and world materials.
internal val ink=Color(0xFF152F43)
internal val sub=Color(0xFF496276)
internal val accent=Color(0xFF00685F)
internal val plum=Color(0xFF6346A7)
internal val copper=Color(0xFFA34213)
internal val danger=Color(0xFFAC3043)
internal val tile=Color(0xFFDEEBF0)
internal val rule=Color(0xFFC4D5DF)
internal val focusRing=Color(0xFF00887B)
internal val softMint=Color(0xFFCCF3E6)
internal val switchOff=Color(0xFF71899C)
internal val alertPressed=Color(0xFFFFD4D8)
internal val panelStops=listOf(Color(0xFFFFFEFA),Color(0xFFF6FBFE),Color(0xFFECF4FA))
internal val primaryStops=listOf(Color(0xFF04766E),Color(0xFF005D5D))
private val frost=Brush.linearGradient(panelStops)
private val rim=Brush.verticalGradient(listOf(Color.White,Color(0xFFDCE9F0),Color(0xFF9EB7C8)))
private val primary=Brush.verticalGradient(primaryStops)
private val raised=Brush.verticalGradient(listOf(Color.White,Color(0xFFF1F7FA)))

// A continuous, opaque edge keeps type legible against bright passthrough and dark scenes.
internal fun Modifier.panel(radius:Int=40,fill:Brush=frost):Modifier {
    val shape=RoundedCornerShape(radius.dp)
    return clip(shape).background(fill).border(2.dp,rim,shape)
}

internal fun Modifier.card(radius:Int=24,base:Color=Color.White,selected:Boolean=false,
                           hover:Boolean=false,tint:Color=focusRing):Modifier {
    val shape=RoundedCornerShape(radius.dp)
    val fill=when {
        hover -> Color(0xFFE0FDF5)
        selected -> lerp(Color.White,tint,.15f)
        else -> base
    }
    val edge=when {
        hover -> focusRing
        selected -> tint
        else -> rule
    }
    return clip(shape).background(fill).border(if(hover) 3.dp else if(selected) 2.dp else 1.dp,edge,shape)
}

@Composable
fun Chip(name:String,on:Boolean=false,destructive:Boolean=false,action:()->Unit) {
    val source=remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val shape=RoundedCornerShape(22.dp)
    val fill=when {
        destructive -> if(hovered || pressed) alertPressed else Color(0xFFFFECEE)
        on -> if(pressed) Color(0xFF003D40) else if(hovered) Color(0xFF004D4B) else null
        pressed -> Color(0xFFAEEADB)
        hovered -> softMint
        else -> null
    }
    val edge=when {
        destructive -> if(hovered) danger else Color(0xFFEDB6BC)
        hovered -> if(on) Color(0xFF60F1D0) else focusRing
        on -> accent
        else -> Color(0xFFBDD0DB)
    }
    Box(Modifier.hoverable(source).spatialHoverEffect().clip(shape)
        .background(if(on && !destructive) Color(0xFF004445) else edge)
        .clickable(interactionSource=source,indication=null,role=Role.Button,onClick=action)
        .padding(top=if(pressed) 2.dp else 0.dp,bottom=if(pressed) 0.dp else 2.dp)
        .clip(shape).then(if(fill!=null) Modifier.background(fill) else Modifier.background(if(on) primary else raised))
        .border(if(hovered) 2.dp else 1.dp,edge,shape)
        .padding(horizontal=16.dp,vertical=10.dp),contentAlignment=Alignment.Center) {
        Label(name,19,when { destructive->danger; on->Color.White; hovered->accent; else->ink },on || destructive)
    }
}

@Composable
internal fun Preference(name:String,value:Boolean,action:()->Unit) {
    val source=remember { MutableInteractionSource() }
    val hover by source.collectIsHoveredAsState()
    Row(Modifier.fillMaxWidth().height(56.dp).card(17,hover=hover)
        .hoverable(source).spatialHoverEffect()
        .toggleable(value=value,interactionSource=source,indication=null,role=Role.Switch) { action() }
        .padding(horizontal=18.dp),horizontalArrangement=Arrangement.SpaceBetween,
        verticalAlignment=Alignment.CenterVertically) {
        Label(name,19,ink,true)
        Box(Modifier.size(54.dp,30.dp).background(if(value) accent else switchOff,CircleShape)
            .padding(4.dp),contentAlignment=if(value) Alignment.CenterEnd else Alignment.CenterStart) {
            Spacer(Modifier.size(22.dp).background(Color.White,CircleShape))
        }
    }
}

@Composable
internal fun Progress(value:Float) {
    Box(Modifier.fillMaxWidth().height(10.dp).background(tile,CircleShape)) {
        if(value>0f) Box(Modifier.fillMaxHeight().fillMaxWidth(value.coerceAtMost(1f))
            .background(Brush.horizontalGradient(listOf(accent,Color(0xFF00AD92))),CircleShape))
    }
}
