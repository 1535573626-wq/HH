package com.hh.sweepscape.content

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.*

// All material coordinates are in metres. Fine grit and basalt veins stay
// fixed while the underlying cleaning mask changes. No per-frame noise.
internal object Pigment {
    private fun hash(i:Int,j:Int):Float {
        var x=i*0x45d9f3b+j*0x174f21
        x=(x xor (x ushr 16))*0x45d9f3b
        return ((x xor (x ushr 16)) and 65535)/65535f
    }
    private fun smooth(a:Float)=a*a*(3-2*a)
    private fun field(x:Float,y:Float):Float {
        val i=floor(x).toInt(); val j=floor(y).toInt()
        val u=smooth(x-i); val v=smooth(y-j)
        val a=hash(i,j)*(1-u)+hash(i+1,j)*u
        val b=hash(i,j+1)*(1-u)+hash(i+1,j+1)*u
        return a+(b-a)*v
    }
    private fun rgb(r:Float,g:Float,b:Float,a:Float=255f):Int {
        fun c(f:Float)=f.toInt().coerceIn(0,255)
        return (c(a) shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }
    fun color(dirt:Dirt,x:Float,y:Float):Int {
        val broad=field(x*3f+11,y*3f)
        val detail=field(x*16f,y*16f)
        val fleck=field(x*78f,y*78f)
        val n=detail*.35f+broad*.48f+fleck*.17f
        return when(dirt) {
            Dirt.LAVA -> {
                val crack=abs(field(x*6+detail*.69f+fleck*.12f,y*6+broad*.83f)-.5f)
                val h=(1-crack*3.5f).coerceIn(0f,1f)
                val glow=h*h*h
                rgb(20+39*n+490*glow,14+29*n+196*glow*glow,24+24*n+64*glow*glow*glow)
            }
            Dirt.MUD -> {
                val sheen=max(0f,n-.61f)*235
                rgb(55+90*n+sheen,24+56*n+sheen,13+31*n+sheen,226+30*detail)
            }
            Dirt.WATER -> {
                val shine=max(0f,1-abs(n-.64f)*22)
                rgb(49+177*shine,137+113*shine,193+60*shine,56+79*n+105*shine)
            }
            else -> {
                val grain=if(fleck>.78f) 74f else 0f
                rgb(112+85*n+grain,86+74*n+grain,69+62*n+grain,152+71*n)
            }
        }
    }
}

internal class PigmentLayer(private val m:Mask) {
    private val scale=5
    private val width=m.cols*scale
    private val height=m.rows*scale
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val bitmap=createBitmap(width,height)
    private val visible=ByteArray(m.cells.size)
    private val data=IntArray(width*height)
    private var count=-1

    suspend fun prepare(cells:ByteArray) = withContext(Dispatchers.Default) {
        for(i in cells.indices) {
            if(i%m.cols==0) ensureActive()
            if(cells[i].toInt()==0) continue
            val x=i%m.cols*scale; val y=i/m.cols*scale
            val col=i%m.cols
            val row=i/m.cols
            fun present(dx:Int,dy:Int):Float {
                if(col+dx !in 0 until m.cols || row+dy !in 0 until m.rows) return 0f
                return if(cells[i+dx+dy*m.cols].toInt()>0) 1f else 0f
            }
            for(j in y until y+scale) for(k in x until x+scale) {
                val dx=(k-x+.5f)/scale-.5f
                val dy=(j-y+.5f)/scale-.5f
                val u=abs(dx)
                val v=abs(dy)
                val sx=if(dx<0) -1 else 1
                val sy=if(dy<0) -1 else 1
                val fill=(1-u)*(1-v)+present(sx,0)*u*(1-v)+present(0,sy)*(1-u)*v+present(sx,sy)*u*v
                val color=Pigment.color(m.dirt,k*m.surface.width/width,j*m.surface.depth/height)
                val opacity=((fill-.43f)*2.6f).coerceIn(0f,1f)
                val alpha=((color ushr 24)*opacity).roundToInt()
                data[j*width+k]=(color and 0xffffff) or (alpha shl 24)
            }
            visible[i]=1
        }
        bitmap.setPixels(data,0,width,0,0,width,height)
    }

    fun draw(scope:DrawScope) {
        if(count!=m.left) {
            var l=width; var t=height; var r=0; var b=0
            for(i in visible.indices) if(visible[i].toInt()!=0 && m.cells[i].toInt()==0) {
                visible[i]=0
                val x=i%m.cols*scale; val y=i/m.cols*scale
                for(j in y until y+scale) data.fill(0,j*width+x,j*width+x+scale)
                l=min(l,x); t=min(t,y); r=max(r,x+scale); b=max(b,y+scale)
            }
            if(r>l) bitmap.setPixels(data,t*width+l,width,l,t,r-l,b-t)
            count=m.left
        }
        scope.drawIntoCanvas {
            it.nativeCanvas.drawBitmap(bitmap,null,RectF(0f,0f,scope.size.width,scope.size.height),paint)
        }
    }
}

@Composable
internal fun rememberPigment(mask:Mask?):PigmentLayer? {
    if(mask==null || mask.dirt !in setOf(Dirt.MUD,Dirt.DUST,Dirt.LAVA,Dirt.WATER)) return null
    var ready by remember(mask) { mutableStateOf<PigmentLayer?>(null) }
    LaunchedEffect(mask) {
        val layer=PigmentLayer(mask)
        layer.prepare(mask.cells.copyOf())
        ready=layer
    }
    return ready
}
