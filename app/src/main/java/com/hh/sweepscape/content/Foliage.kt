package com.hh.sweepscape.content

import android.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import androidx.core.graphics.withClip
import kotlin.math.*

// A persistent texture per surface. Repaint only the strip affected by the
// last strokes, including leaves that overlap it from neighbouring cells.
class AutumnLayer(private val mask:Mask,private val atlas:Bitmap) {
    private val width=if(mask.surface.area==Area.FLOOR) 1792 else 896
    private val height=(width*mask.surface.depth/mask.surface.width).roundToInt().coerceIn(512,width)
    private val pixels=createBitmap(width,height)
    private val c=Canvas(pixels)
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shade=Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter=PorterDuffColorFilter(0x770F0804,PorterDuff.Mode.SRC_IN)
    }
    private val rect=RectF()
    private val sprites=List(16) { i->
        // Measured row breaks in the transparent atlas.
        val y=intArrayOf(0,316,604,929,1254)
        Rect(atlas.width*(i%4)/4+4,y[i/4]+3,atlas.width*(i%4+1)/4-4,y[i/4+1]-3)
    }
    private val last=ByteArray(mask.cells.size)
    private var remaining=-1
    private var lastModels:Set<Int>?=null

    fun draw(scope:DrawScope,models:Set<Int>) {
        if(remaining!=mask.left || lastModels!==models) {
            val w=width.toFloat()/mask.cols
            val h=height.toFloat()/mask.rows
            val sx=width/mask.surface.width
            val sy=height/mask.surface.depth
            val padX=(.19f*sx/w).roundToInt()+2
            val padY=(.19f*sy/h).roundToInt()+2
            var x0=mask.cols; var x1=-1
            var y0=mask.rows; var y1=-1
            for(i in mask.cells.indices) if(mask.cells[i]!=last[i] || lastModels!==models) {
                val x=i%mask.cols; val y=i/mask.cols
                x0=min(x0,x); x1=max(x1,x); y0=min(y0,y); y1=max(y1,y)
                last[i]=mask.cells[i]
            }
            c.withClip(floor((x0-padX)*w),floor((y0-padY)*h),ceil((x1+1+padX)*w),ceil((y1+1+padY)*h)) {
                c.drawColor(0,PorterDuff.Mode.CLEAR)
                for(j in max(0,y0-2*padY)..min(mask.rows-1,y1+2*padY)) {
                    for(k in max(0,x0-2*padX)..min(mask.cols-1,x1+2*padX)) {
                        val i=j*mask.cols+k
                        if(mask.cells[i].toInt()==0 || i in models) continue
                        val hash=(i*0x45d9f3b) xor (i*18457 ushr 5)
                        val leaf=sprites[(hash ushr 9) and 15]
                        val r=.069f+.0034f*((hash ushr 18) and 15)
                        c.withTranslation((k+.5f)*w,(j+.5f)*h) {
                            c.scale(sx,sy)
                            c.rotate((hash ushr 1)%360f)
                            rect.set(-r,-r,r,r)
                            c.drawBitmap(atlas,leaf,rect,shade)
                            c.scale(.92f,.91f)
                            c.drawBitmap(atlas,leaf,rect,paint)
                        }
                    }
                }
            }
            remaining=mask.left
            lastModels=models
        }
        scope.drawIntoCanvas {
            rect.set(0f,0f,scope.size.width,scope.size.height)
            it.nativeCanvas.drawBitmap(pixels,null,rect,paint)
        }
    }
}
