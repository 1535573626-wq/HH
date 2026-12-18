package com.hh.sweepscape.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import kotlin.math.*

// A small occupancy grid cancels shared triangle edges, including partial
// overlaps between plane anchors. Never use this approximation for collision.
fun Surface.perimeter():List<Pair<Point,Point>> {
    val k=78f/max(width,depth)
    val w=(width*k).roundToInt().coerceAtLeast(1)
    val h=(depth*k).roundToInt().coerceAtLeast(1)
    val cells=BooleanArray(w*h) { i->inside(world((i%w+.5f)/w,(i/w+.5f)/h)) }
    fun occupied(x:Int,z:Int)=x in 0 until w && z in 0 until h && cells[z*w+x]
    fun point(x:Int,z:Int)=world(x.toFloat()/w,z.toFloat()/h)
    return buildList {
        for(z in 0..h) for(x in 0..w) {
            val active=occupied(x,z)
            if(active!=occupied(x-1,z)) add(point(x,z) to point(x,z+1))
            if(active!=occupied(x,z-1)) add(point(x,z) to point(x+1,z))
        }
    }
}

@Composable
fun ScanOutline(f:Surface) {
    val lines=remember(f) { f.perimeter() }
    Box(Modifier.size(322.dp,210.dp).padding(8.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.aspectRatio(f.width/f.depth)) {
            fun at(p:Point):Offset {
                val v=f.uv(p.x,f.y,p.z)
                return Offset(v.x*size.width,v.z*size.height)
            }
            val path=Path()
            f.triangles.forEachIndexed { i,p ->
                val v=at(p)
                if(i%3==0) path.moveTo(v.x,v.y) else path.lineTo(v.x,v.y)
                if(i%3==2) path.close()
            }
            drawPath(path,accent.copy(.21f))
            for((a,b) in lines) drawLine(accent,at(a),at(b),3.5f,StrokeCap.Round)
        }
    }
}
