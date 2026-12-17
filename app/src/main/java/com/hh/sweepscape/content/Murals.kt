package com.hh.sweepscape.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

data class Palette(val night: Color, val horizon: Color, val ink: Color, val trim: Color, val light: Color)
val Realm.colors get()=when(this) {
    Realm.ASTRAL -> Palette(Color(0xFF171441),Color(0xFF927ACB),Color(0xFF201632),Color(0xFFC9844E),Color(0xFFFFE29C))
    Realm.TIDE -> Palette(Color(0xFF28B8BE),Color(0xFF002A45),Color(0xFF042739),Color(0xFF18858C),Color(0xFF86FFF3))
    Realm.NEON -> Palette(Color(0xFF0F063A),Color(0xFFFF407D),Color(0xFF170E34),Color(0xFFAB3AFF),Color(0xFF40FFEB))
    Realm.GROVE -> Palette(Color(0xFF488DB4),Color(0xFFFFECB7),Color(0xFF173E39),Color(0xFF789748),Color(0xFFFFDF95))
    Realm.CLEAR -> Palette(Color.Transparent,Color.Transparent,Color(0xFF162336),Color(0xFF326C73),Color(0xFF61FBD5))
}

private fun DrawScope.box(x:Float,y:Float,w:Float,h:Float,c:Color)=drawRect(c,Offset(x,y),Size(w,h))
private fun DrawScope.glow(x:Float,y:Float,r:Float,c:Color) {
    val pt=Offset(x,y)
    drawCircle(Brush.radialGradient(listOf(c,c.copy(alpha=0f)),pt,r),r,pt)
}
private fun DrawScope.arch(x:Float,top:Float,base:Float,r:Float,c:Color,w:Float) {
    val path=Path().apply {
        moveTo(x-r,base)
        lineTo(x-r,top+r*1.6f)
        cubicTo(x-r,top+r*.62f,x-.3f*r,top+.38f*r,x,top)
        cubicTo(x+.3f*r,top+.38f*r,x+r,top+r*.62f,x+r,top+r*1.6f)
        lineTo(x+r,base)
    }
    drawPath(path,c,style=Stroke(w))
}
private fun DrawScope.sky(realm: Realm, rng:Random) {
    val p=realm.colors
    drawRect(Brush.verticalGradient(listOf(p.night,p.horizon),0f,610f),size=Size(1200f,720f))
    if(realm!=Realm.TIDE) {
        glow(625f,219f,205f,p.light.copy(.45f))
        drawCircle(Color(0xFFFFF4D4),64f,Offset(625f,219f))
        if(realm==Realm.ASTRAL) drawCircle(Color(0xFF51447F),58f,Offset(602f,203f))
    } else repeat(8) {
        val x=rng.nextFloat()*1250
        drawPath(Path().apply { moveTo(x,0f); lineTo(x+50,0f); lineTo(x-200,650f); close() },Color.White.copy(.075f))
    }
    repeat(290) {
        val x=rng.nextFloat()*1200; val y=rng.nextFloat()*520
        drawCircle(Color.White.copy(.25f+rng.nextFloat()*.72f),.5f+rng.nextFloat()*1.6f,Offset(x,y))
        if(it%17==0) glow(x,y,16f,p.light.copy(.55f))
    }
    repeat(3) { layer ->
        var x=-35f
        while(x<1210) {
            val h=rng.nextFloat()*190+165-layer*49
            val w=15+rng.nextFloat()*55
            val y=610-h
            val c=lerp(p.ink,p.horizon,.48f-layer*.18f)
            if(realm==Realm.GROVE) {
                drawCircle(c,w*1.8f,Offset(x,y+70))
                box(x-5,y+70,10f,h,c)
            } else {
                box(x,y,w,h+115,c)
                if(realm==Realm.NEON) {
                    box(x+3,y+2,w-5,2f,p.light)
                    if(rng.nextBoolean()) box(x+6,y-58,2f,84f,p.trim)
                } else drawPath(Path().apply { moveTo(x-4,y); lineTo(x+w*.5f,y-w*1.7f); lineTo(x+w+4,y); close() },c)
                repeat(12) { j -> if(rng.nextBoolean()) box(x+7+(j%2)*w*.4f,y+8+(j/2)*18,4f,8f,p.light.copy(.74f)) }
            }
            x+=w+4
        }
    }
    if(realm==Realm.TIDE) repeat(27) {
        val x=rng.nextFloat()*1200; val y=rng.nextFloat()*300+96
        drawOval(p.ink.copy(.65f),Offset(x-14,y-5),Size(28f,10f))
        drawPath(Path().apply { moveTo(x-8,y); lineTo(x-22,y-8); lineTo(x-22,y+8); close() },p.ink)
    }
}

@Composable
fun Gallery(realm:Realm, side:Int, transparent:Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        if(realm==Realm.CLEAR) return@Canvas
        val p=realm.colors
        val rng=Random(633+side)
        scale(size.width/1200,size.height/720,Offset.Zero) {
            if(!transparent) sky(realm,rng)
            if(realm==Realm.NEON) {
                for(x in 0..1200 step 240) {
                    box(x-6f,0f,12f,720f,p.ink)
                    box(x-1f,0f,2f,720f,p.light)
                    drawLine(p.trim,Offset(x.toFloat(),0f),Offset(x+95f,160f),8f)
                }
                for(y in listOf(64,72,600,611,680)) box(0f,y.toFloat(),1200f,4f,p.light)
            } else {
                for(i in 0..4) {
                    val x=120+i*240f
                    for(j in 0..2) arch(x,40f+j*20,640f,120f-j*10,p.ink,20f)
                    arch(x,40f,640f,120f,p.trim,5f)
                    arch(x,80f,640f,100f,p.light,2f)
                    drawCircle(p.trim,37f,Offset(x,185f),style=Stroke(4f))
                    for(k in 0..7) rotate(k*45f,Offset(x,185f)) {
                        drawOval(p.light,Offset(x-5,150f),Size(10f,34f),style=Stroke(1.5f))
                    }
                    for(sign in listOf(-1,1)) box(x+sign*39,228f,3f,395f,p.ink)
                    box(x-120,0f,240f,27f,p.ink)
                    box(x-120,25f,240f,4f,p.trim)
                }
                for(i in 0..5) {
                    val x=i*240f
                    box(x-17,0f,34f,720f,p.ink)
                    for(t in listOf(-13,-8,8,13)) box(x+t,0f,2f,720f,p.trim)
                    for(y in listOf(60,74,254,267,585,600)) box(x-22,y.toFloat(),44f,5f,p.trim)
                }
            }
            if(!transparent) {
                box(0f,610f,1200f,110f,p.ink)
                for(y in listOf(610,623,697)) box(0f,y.toFloat(),1200f,4f,p.trim)
                if(realm==Realm.ASTRAL) for(x in listOf(20f,980f)) {
                    box(x,288f,200f,414f,p.ink)
                    for(row in 0..6) {
                        val y=337f+row*56
                        for(i in 0..14) {
                            val h=rng.nextFloat()*20+26
                            box(x+6+i*12.7f,y-h,10f,h,listOf(Color(0xFF74364B),Color(0xFF375372),Color(0xFF564271),Color(0xFF8F523E))[rng.nextInt(4)])
                            box(x+6+i*12.7f,y-8,10f,2f,p.trim)
                        }
                        box(x,y,200f,5f,p.trim)
                    }
                }
            }
            if(realm==Realm.GROVE || realm==Realm.TIDE) repeat(145) {
                val x=rng.nextFloat()*1200
                val y=rng.nextFloat()*94
                rotate(rng.nextFloat()*130-65,Offset(x,y)) {
                    drawOval(lerp(p.ink,p.trim,rng.nextFloat()),Offset(x-13,y-23),Size(26f,70f))
                }
            }
            for(i in 0..72) {
                val x=i*1200f/72
                val y=35+abs(sin(i*PI/24)).toFloat()*87
                glow(x,y,15f,p.light.copy(.5f))
                drawCircle(p.light,3f,Offset(x,y))
            }
            for(x in listOf(271f,450f,750f,929f)) {
                val y=128+rng.nextFloat()*134
                box(x,0f,2f,y,p.trim)
                glow(x,y,90f,p.light.copy(.55f))
                rotate(45f,Offset(x,y)) { drawRect(p.light,Offset(x-16,y-16),Size(32f,32f),style=Stroke(3f)) }
                drawCircle(p.light,9f,Offset(x,y))
            }
        }
    }
}
