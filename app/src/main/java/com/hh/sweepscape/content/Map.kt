package com.hh.sweepscape.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.*

private val mint=Color(0xFF69FFDA)
private fun DrawScope.stains(m:Mask, map:Boolean, models:Set<Int>) {
    val w=size.width/m.cols
    val h=size.height/m.rows
    val pigment=when(m.dirt) {
        Dirt.MUD -> Color(0xFF894428)
        Dirt.LAVA -> Color(0xFFFF5113)
        Dirt.WATER -> Color(0xFF54BDFF)
        Dirt.DUST -> Color(0xFFBFAC90)
        else -> Color(0xFFFFB43E)
    }
    // Paint contiguous dirty spans so a stroke reveals the real floor in one pass.
    if(m.dirt==Dirt.DUST) {
        val coat=if(map) Color(0xFFDBA656) else Color(0xCD955C34)
        for(row in 0 until m.rows) {
            var x=0
            while(x<m.cols) {
                val start=x
                while(x<m.cols && m.cells[row*m.cols+x]>0) x++
                if(start<x) drawRect(coat,Offset(start*w,row*h),Size((x-start)*w,h+.45f))
                x++
            }
        }
        if(!map) for(j in 0 until m.cells.size/10) {
            val i=(j*7919)%m.cells.size
            if(m.cells[i].toInt()==0) continue
            val pos=Offset((i%m.cols+.5f)*w,(i/m.cols+.5f)*h)
            drawCircle(if(i%3==0) Color(0x77FFCE85) else Color(0x66693E25),w*(.12f+(i%7)*.05f),pos)
        }
        return
    }
    for(i in m.cells.indices) {
        val value=m.cells[i].toInt()
        if(value==0 || (!map && i in models && m.dirt!=Dirt.MUD)) continue
        val x=(i%m.cols+.5f)*w
        val y=(i/m.cols+.5f)*h
        when(m.dirt) {
            Dirt.FUR -> {
                drawCircle(Color(0xFFDFD6BE),w*1.4f,Offset(x,y))
                drawCircle(Color(0xFF9D8272),w*.8f,Offset(x+w*.6f,y+h*.5f))
            }
            Dirt.LEAVES, Dirt.RIBBON -> {
                val color=if(m.dirt==Dirt.LEAVES) lerp(pigment,Color(0xFFA14515),i%13/13f)
                    else Color.hsv((i*37%360).toFloat(),.72f,1f)
                rotate((i*79%180).toFloat(),Offset(x,y)) {
                    if(m.dirt==Dirt.LEAVES) {
                        drawOval(color,Offset(x-w*1.85f,y-h*.8f),Size(w*3.7f,h*1.6f))
                        drawLine(Color(0xFFFFDF89),Offset(x-w*1.9f,y),Offset(x+w,y),.22f*h)
                    } else drawRect(color,Offset(x-w*1.3f,y-h*.43f),Size(2.6f*w,.86f*h))
                }
            }
            else -> {
                val color=if(map) Color(0xFFFFB75C) else pigment
                drawOval(color.copy(alpha=.20f+value*.135f),Offset(x-.85f*w,y-.85f*h),Size(1.7f*w,1.7f*h))
                if(!map && i%13==0) drawCircle(Color(0xFFFFDA91).copy(.6f),.21f*w,Offset(x,y))
            }
        }
    }
}

@Composable
fun Field(s:Session,area:Area,modifier:Modifier, map:Boolean=false,hud:Boolean=false) {
    val edit=map && !hud
    val input=if(!edit) modifier else modifier.pointerInput(s.round,s.page,s.active) {
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val start=s.room.floor.world(down.position.x/size.width,down.position.y/size.height)
            fun sample(pos:Offset,first:Boolean) {
                val p=Point(pos.x/size.width,pos.y/size.height)
                if(s.page==Page.SETUP || (s.page==Page.ORGANIZE && s.arrangement.annotation!=null)) {
                    val end=s.room.floor.world(p.x.coerceIn(0f,1f),p.z.coerceIn(0f,1f))
                    s.selection=Surface(Area.FLOOR,(start.x+end.x)/2,s.room.floor.y,(start.z+end.z)/2,
                        abs(start.x-end.x),abs(start.z-end.z))
                } else if(s.design) {
                    if(first) {
                        val index=s.layout.indexOfFirst { it.contains(s.room.floor.world(p.x,p.z)) }
                        if(index>=0) { s.selected=index; return }
                    }
                    s.move(p.x,p.z)
                } else if(s.playing && !s.preview && s.tool==null) {
                    if(first) s.lift()
                    s.sweep(p)
                }
            }
            sample(down.position,true)
            down.consume()
            while(true) {
                val c=awaitPointerEvent().changes.firstOrNull { it.id==down.id } ?: break
                if(!c.pressed) break
                sample(c.position,false)
                c.consume()
            }
            if(s.page==Page.ORGANIZE) {
                s.selection?.let { s.arrangement.mark(it,s.room.floor) }
                s.selection=null
            }
            if(s.page==Page.SETUP) {
                s.selection?.takeIf { it.width>.08f && it.depth>.08f }?.let { s.exclusions+=it }
                s.selection=null
            }
            s.lift()
        }
    }
    // A brief inward burst follows newly removed dirt. Idle contact only shows the outline.
    val pulse=remember(s.round) { Animatable(1f) }
    if(!map && s.playing && s.mask.surface.area==area) {
        LaunchedEffect(s.lastSound) {
            if(s.lastSound!=0L && s.cursor!=null) {
                pulse.snapTo(0f)
                pulse.animateTo(1f,tween(165))
            }
        }
    }
    Canvas(input) {
        s.revision
        val f=s.room.floor
        val mask=s.round.masks.firstOrNull { it.surface.area==area }
        if(map) {
            drawRect(Color(0xFF102938))
            for(i in 1..15) {
                val c=Color(0xFF214452)
                drawLine(c,Offset(i*size.width/16,0f),Offset(i*size.width/16,size.height))
                drawLine(c,Offset(0f,i*size.height/16),Offset(size.width,i*size.height/16))
            }
            drawRect(Color(0xFF588690),style=Stroke(3f))
            if(area==Area.FLOOR && f.triangles.isNotEmpty()) {
                val path=Path()
                f.triangles.forEachIndexed { i,v ->
                    val p=f.uv(v.x,f.y,v.z)
                    if(i%3==0) path.moveTo(p.x*size.width,p.z*size.height) else path.lineTo(p.x*size.width,p.z*size.height)
                    if(i%3==2) path.close()
                }
                drawPath(path,Color(0xFF265361))
            }
        }
        if(s.page==Page.PLAY && mask!=null) stains(mask,map,if(map) emptySet() else s.modeled[area].orEmpty())
        if(map && area==Area.FLOOR) {
            if(s.page==Page.SETUP || s.page==Page.PLAY) {
                for(zone in s.exclusions+listOfNotNull(s.selection)) {
                    val top=f.uv(zone.x-zone.width/2,f.y,zone.z-zone.depth/2)
                    val origin=Offset(top.x*size.width,top.z*size.height)
                    val bounds=Size(zone.width/f.width*size.width,zone.depth/f.depth*size.height)
                    drawRect(Color(0x66738CA9),origin,bounds)
                    drawRect(Color(0xFFF9978A),origin,bounds,style=Stroke(2f))
                }
            }
            val objects=when {
                s.design -> s.layout
                s.page==Page.ORGANIZE -> s.arrangement.current?.items.orEmpty().map { it.surface(f) }
                else -> s.room.furniture
            }
            objects.forEachIndexed { index,item ->
                val pos=f.uv(item.x,item.y,item.z)
                val w=item.width/f.width*size.width
                val h=item.depth/f.depth*size.height
                val o=Offset(pos.x*size.width-w/2,pos.z*size.height-h/2)
                val c=if(s.design && index==s.selected) mint else Color(0xFF7A96AE)
                drawRoundRect(c,o,Size(w,h),CornerRadius(5f))
                if(item.area==Area.SOFA) for(i in 1..2)
                    drawLine(Color(0xFF294459),o+Offset(i*w/3,0f),o+Offset(i*w/3,h),2f)
            }
            if(s.page==Page.ORGANIZE) drawComparison(s,f)
            val pt=f.uv(s.user.x,f.y,s.user.z)
            val loc=Offset(pt.x*size.width,pt.z*size.height)
            if(pt.x in 0f..1f && pt.z in 0f..1f) {
                val radius=size.minDimension*.17f
                drawArc(mint.copy(.38f),s.heading-120f,60f,true,
                    loc-Offset(radius,radius),Size(2*radius,2*radius))
                drawCircle(mint.copy(.18f),size.minDimension*.072f,loc)
                drawCircle(mint,size.minDimension*.026f,loc)
            }
        }
        if(s.page==Page.PLAY && s.mask.surface.area==area) s.cursor?.let { p ->
            val pos=Offset(p.x*size.width,p.z*size.height)
            val r=size.width*s.radius/s.mask.surface.width
            val ring=if(s.hero.glove==Glove.MINT) Color(0xFFE8F6FF) else Color(s.hero.glove.tint)
            val aspect=size.height*s.mask.surface.width/(size.width*s.mask.surface.depth)
            scale(1f,aspect,pos) {
                drawCircle(ring.copy(.16f),r,pos)
                drawCircle(ring,r,pos,style=Stroke(max(2f,r*.06f)))
                if(!map && s.playing && pulse.value<1f) repeat(9) { i ->
                    val remaining=1f-pulse.value
                    val a=i*2.4f+pulse.value*.45f
                    val distance=r*(.24f+remaining*(.9f+i%4*.1f))
                    drawCircle(Color.White.copy(remaining),r*.065f,pos+Offset(cos(a),sin(a))*distance)
                }
            }
        }
    }
}
