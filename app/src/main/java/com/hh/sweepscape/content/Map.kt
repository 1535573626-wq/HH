package com.hh.sweepscape.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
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
            fun sample(pos:Offset,first:Boolean) {
                val p=Point(pos.x/size.width,pos.y/size.height)
                if(s.design) {
                    if(first) {
                        val index=s.layout.indexOfFirst { it.contains(s.room.floor.world(p.x,p.z)) }
                        if(index>=0) { s.selected=index; return }
                    }
                    s.move(p.x,p.z)
                } else if(s.playing && !s.preview) {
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
            s.lift()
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
        } else if(area==Area.FLOOR && s.realm!=Realm.CLEAR) {
            val pal=s.realm.colors
            if(s.virtual) drawRect(Brush.radialGradient(listOf(lerp(pal.ink,pal.trim,.46f),pal.ink),center,size.width*.68f))
            if(s.virtual) for(i in 0..16) {
                val c=pal.trim.copy(.28f)
                drawLine(c,Offset(i*size.width/16,0f),Offset(i*size.width/16,size.height),2f)
                drawLine(c,Offset(0f,i*size.height/16),Offset(size.width,i*size.height/16),2f)
            }
            for(i in listOf(.31f,.34f,.42f,.43f)) drawCircle(pal.light.copy(.44f),size.minDimension*i,style=Stroke(2f))
            repeat(24) { j -> rotate(15f*j) {
                drawLine(pal.light.copy(.5f),Offset(center.x,center.y-size.minDimension*.34f),Offset(center.x,center.y-size.minDimension*.42f),2f)
            } }
        }
        if(!s.design && mask!=null) stains(mask,map,if(map) emptySet() else s.modeled[area].orEmpty())
        if(map && area==Area.FLOOR) {
            val objects=if(s.design) s.layout else s.room.furniture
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
            val pt=f.uv(s.user.x,f.y,s.user.z)
            val loc=Offset(pt.x*size.width,pt.z*size.height)
            if(pt.x in 0f..1f && pt.z in 0f..1f) {
                drawCircle(mint.copy(.18f),size.minDimension*.072f,loc)
                drawCircle(mint,size.minDimension*.026f,loc)
            }
        }
        if(!s.design && s.mask.surface.area==area) s.cursor?.let { p ->
            val pos=Offset(p.x*size.width,p.z*size.height)
            val r=size.width*(if(s.room.demo || map) .28f else .15f)/s.mask.surface.width
            drawCircle(mint.copy(.22f),r,pos)
            drawCircle(mint,r,pos,style=Stroke(max(2f,r*.06f)))
            repeat(9) { i ->
                val a=i*2.4f+s.revision*.11f
                drawCircle(Color.White,r*.054f,pos+Offset(cos(a),sin(a))*r*(1+i%4*.12f))
            }
        }
    }
}
