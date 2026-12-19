package com.hh.sweepscape.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalResources
import com.hh.sweepscape.R
import androidx.compose.ui.draw.clipToBounds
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

private val mapSurface=Color(0xFFE3EEF2)
private val mint=Color(0xFF007968)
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
        if(value==0 || (!map && i in models && (m.dirt==Dirt.FUR || m.dirt==Dirt.RIBBON))) continue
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
                if(map && m.dirt==Dirt.LEAVES) {
                    drawCircle(color,w*1.6f,Offset(x,y))
                    continue
                }
                rotate((i*79%180).toFloat(),Offset(x,y)) {
                    drawRect(color,Offset(x-w*1.3f,y-h*.43f),Size(2.6f*w,.86f*h))
                }
            }
            else -> {
                val color=if(map) Color(0xFFFFB75C) else pigment.copy(.7f)
                drawRect(color,Offset(x-w*.55f,y-h*.55f),Size(1.1f*w,1.1f*h))
            }
        }
    }
}

@Composable
fun Field(s:Session,area:Area,modifier:Modifier, map:Boolean=false,hud:Boolean=false) {
    if(map) {
        val zone=s.room.surfaces.firstOrNull { it.area==area } ?: s.room.floor
        Box(modifier,contentAlignment=Alignment.Center) {
            // Keep the frame outside the measured map and its touch coordinates.
            Box(Modifier.card(if(hud) 12 else 22,base=mapSurface).padding(if(hud) 5.dp else 10.dp)) {
                SurfaceField(s,area,Modifier.aspectRatio(zone.width/zone.depth).clipToBounds(),true,hud)
            }
        }
    } else SurfaceField(s,area,modifier,false,false)
}

@Composable
private fun SurfaceField(s:Session,area:Area,modifier:Modifier,map:Boolean,hud:Boolean) {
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
                s.selection?.let { s.arrangement.mark(it,s.room.origin) }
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
    val perimeter=remember(s.room,map) { if(map && area==Area.FLOOR) s.room.floor.perimeter() else emptyList() }
    val walls=remember(s.room,map,hud,area) {
        if(!map || hud || area!=Area.FLOOR) emptyList() else s.room.shell?.faces.orEmpty().asSequence()
            .filter { it.part==ShellPart.WALL && abs(it.u.z*it.v.x-it.u.x*it.v.z)<it.area*.4f }
            .mapNotNull { face ->
                val a=Point(face.a.x,face.a.z)
                val b=Point(face.b.x,face.b.z)
                val c=Point(face.c.x,face.c.z)
                listOf(a to b,b to c,c to a).maxBy { it.first.distance(it.second) }
                    .takeIf { it.first.distance(it.second)>.06f }
            }.take(1800).toList()
    }
    val mask=s.round.masks.firstOrNull { it.surface.area==area }
    val res=LocalResources.current
    val leaves=remember(s.page,mask,map,res) {
        if(s.page==Page.PLAY && !map && mask!=null && mask.dirt==Dirt.LEAVES)
            AutumnLayer(mask,android.graphics.BitmapFactory.decodeResource(res,R.drawable.autumn))
        else null
    }
    val pigments=rememberPigment(mask.takeIf { !map && s.page==Page.PLAY })
    Canvas(input) {
        s.revision
        val f=s.room.floor
        if(map) {
            drawRect(mapSurface)
            for(i in 1..15) {
                val c=Color(0xFFC8DBE4)
                drawLine(c,Offset(i*size.width/16,0f),Offset(i*size.width/16,size.height))
                drawLine(c,Offset(0f,i*size.height/16),Offset(size.width,i*size.height/16))
            }
            if(area!=Area.FLOOR) drawRect(Color(0xFF277987),style=Stroke(3f))
            if(area==Area.FLOOR && f.triangles.isNotEmpty()) {
                val path=Path()
                f.triangles.forEachIndexed { i,v ->
                    val p=f.uv(v.x,f.y,v.z)
                    if(i%3==0) path.moveTo(p.x*size.width,p.z*size.height) else path.lineTo(p.x*size.width,p.z*size.height)
                    if(i%3==2) path.close()
                }
                drawPath(path,Color(0xFFFCFEFF))
            }
        }
        if(s.page==Page.PLAY && mask!=null) {
            val models=if(map) emptySet() else s.modeled[area].orEmpty()
            when {
                leaves!=null && area in s.folded -> Unit
                leaves!=null -> leaves.draw(this,models)
                pigments!=null -> pigments.draw(this)
                else -> stains(mask,map,models)
            }
        }
        if(map && area==Area.FLOOR) {
            if(s.page==Page.SETUP || s.page==Page.PLAY) {
                for(zone in s.exclusions+listOfNotNull(s.selection)) {
                    val top=f.uv(zone.x-zone.width/2,f.y,zone.z-zone.depth/2)
                    val origin=Offset(top.x*size.width,top.z*size.height)
                    val bounds=Size(zone.width/f.width*size.width,zone.depth/f.depth*size.height)
                    drawRect(Color(0x66738CA9),origin,bounds)
                    drawRect(Color(0xFFB43C4C),origin,bounds,style=Stroke(2f))
                }
            }
            fun xy(p:Point):Offset {
                val uv=f.uv(p.x,f.y,p.z)
                return Offset(uv.x*size.width,uv.z*size.height)
            }
            for((a,b) in perimeter) drawLine(accent,xy(a),xy(b),size.minDimension*.013f,StrokeCap.Round)
            for((a,b) in walls) drawLine(Color(0xFF436178),xy(a),xy(b),size.minDimension*.011f)
            for(t in s.room.surfaces) if(t.area==Area.DOOR || t.area==Area.WINDOW)
                drawLine(if(t.area==Area.DOOR) mint else Color(0xFF3975D5),xy(t.world(0f,0f)),xy(t.world(1f,0f)),size.minDimension*.023f)
            val objects=when {
                s.design -> s.layout
                s.page==Page.ORGANIZE -> s.arrangement.current?.items.orEmpty().map { it.surface(s.room.origin) }
                else -> s.room.furniture
            }
            if(!hud || s.page==Page.ORGANIZE) objects.forEachIndexed { index,item ->
                val pos=f.uv(item.x,item.y,item.z)
                val w=item.width/f.width*size.width
                val h=item.depth/f.depth*size.height
                val o=Offset(pos.x*size.width-w/2,pos.z*size.height-h/2)
                val c=if(s.design && index==(s.pick?.index ?: if(s.compact) s.gaze else s.selected)) mint else if(item.area==Area.CHAIR) Color(0xFF9F8ECD) else Color(0xFF94AABF)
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
                drawCircle(Color.White,size.minDimension*.043f,loc)
                drawCircle(mint,size.minDimension*.032f,loc)
            }
        }
        if(s.playing && mask!=null && s.mask===mask) mask.gap?.let { target->
            val p=Offset(target.x*size.width,target.z*size.height)
            val r=if(map) size.minDimension*.054f else size.width*.11f/mask.surface.width
            val line=max(2f,r*.14f)
            drawCircle(Color(0xCA12243F),r,p,style=Stroke(line*2))
            for(i in 0..3) drawArc(Color(0xFFFFDF8D),i*90f+10f,70f,false,
                p-Offset(r,r),Size(r*2,r*2),style=Stroke(line,cap=StrokeCap.Round))
        }
        if(s.page==Page.PLAY && s.mask.surface.area==area && s.cursor==null && !map) s.handAim?.let { p->
            val dot=Offset(p.x*size.width,p.z*size.height)
            drawCircle(Color(0x880D1C37),9f,dot)
            drawCircle(Color.White,6f,dot)
            if(s.holding) scale(1f,size.height*s.mask.surface.width/(size.width*s.mask.surface.depth),dot) {
                drawCircle(Color(0xFFFFCF71),size.width*s.radius/s.mask.surface.width,dot,style=Stroke(3f))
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
