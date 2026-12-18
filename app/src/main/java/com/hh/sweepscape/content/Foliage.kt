package com.hh.sweepscape.content

import android.graphics.*
import androidx.core.graphics.createBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.*

/** Pre-render the undergrowth once. The raised, close-up leaves are separate GLB meshes. */
private val sprites by lazy {
    val colors=intArrayOf(0xFFD3531A.toInt(),0xFFF6A31D.toInt(),0xFFDF3933.toInt(),0xFFB46924.toInt(),0xFFFFCA46.toInt())
    List(48) { i->
        val bitmap=createBitmap(96,96)
        val c=Canvas(bitmap)
        c.translate(48f,48f)
        c.rotate(i*137.51f)
        val path=Path()
        val color=colors[i%colors.size]
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        val lobes=when(i%4) {
            0 -> floatArrayOf(0f,15f,9f,26f,16f,32f,12f,13f,0f)
            1 -> floatArrayOf(0f,11f,18f,21f,23f,22f,20f,14f,0f)
            2 -> floatArrayOf(0f,9f,6f,15f,11f,17f,19f,12f,18f,13f,8f,0f)
            else -> floatArrayOf(0f,6f,10f,14f,16f,15f,11f,9f,0f)
        }
        fun x(j:Int)=-34f+77f*j/lobes.lastIndex
        path.moveTo(-34f,0f)
        for(j in 1..lobes.lastIndex) path.lineTo(x(j),-lobes[j])
        for(j in lobes.lastIndex-1 downTo 0) path.lineTo(x(j),lobes[j]*.91f)
        path.close()
        paint.color=0x66290707
        c.translate(-1f,3f)
        c.drawPath(path,paint)
        c.translate(1f,-3f)
        paint.shader=LinearGradient(-6f,-21f,8f,23f,intArrayOf(0xFFFFD05D.toInt(),color,0xFF7F341B.toInt()),null,Shader.TileMode.CLAMP)
        c.drawPath(path,paint)
        paint.shader=null
        paint.color=0xAAFFE697.toInt()
        paint.strokeWidth=1.4f
        c.drawLine(-47f,0f,40f,0f,paint)
        paint.strokeWidth=.9f
        for(j in 2 until lobes.lastIndex) for(sign in listOf(-1,1))
            c.drawLine(x(j)-9f,0f,x(j),lobes[j]*.75f*sign,paint)
        bitmap
    }
}

fun DrawScope.foliage(m:Mask,models:Set<Int>) {
    val w=size.width/m.cols
    val h=size.height/m.rows
    val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    val rect=RectF()
    drawIntoCanvas { canvas ->
        val out=canvas.nativeCanvas
        for(i in m.cells.indices) {
            if(m.cells[i].toInt()==0 || i in models) continue
            val index=(i*139+i/13*17)%48
            val center=Offset((i%m.cols+.5f)*w,(i/m.cols+.5f)*h)
            val r=.094f+.006f*(index%8)
            val rx=size.width*r/m.surface.width
            val ry=size.height*r/m.surface.depth
            rect.set(center.x-rx,center.y-ry,center.x+rx,center.y+ry)
            out.drawBitmap(sprites[index],null,rect,paint)
        }
    }
}
