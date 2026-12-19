package com.hh.sweepscape.content

import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlinx.coroutines.*
import kotlin.math.*
import kotlin.random.Random

// Batches of world-space triangles. No panorama, camera images or texture maps.
// One mesh per finish rather than one entity per window, tree or plank.
private const val PLANET=0x339EC4
private const val SKY=0x71CBFB

class Architecture {
    val parts=linkedMapOf<Int,MutableList<Vertex>>()
    private fun tri(c:Int,a:Vertex,b:Vertex,d:Vertex) {
        parts.getOrPut(c) { ArrayList() }.apply { add(a);add(b);add(d) }
    }
    private fun quad(c:Int,a:Vertex,b:Vertex,d:Vertex,e:Vertex) {
        tri(c,a,b,d); tri(c,d,e,a)
    }
    private fun Int.tone(k:Float):Int {
        fun channel(s:Int)=(((this shr s) and 255)*k).toInt().coerceIn(0,255) shl s
        return channel(16) or channel(8) or channel(0)
    }
    fun box(c:Int,x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,yaw:Float=0f) {
        val ca=cos(yaw); val sa=sin(yaw)
        fun v(i:Int,j:Int,k:Int)=Vertex(x+(w*i*ca+d*k*sa)/2,y+j*h/2,z+(d*k*ca-w*i*sa)/2)
        val side=c.tone(.70f)
        for(i in listOf(-1,1)) {
            quad(if(i==1) c else side,v(-1,i,-1),v(-1,i,1),v(1,i,1),v(1,i,-1))
            quad(side,v(i,-1,-1),v(i,1,-1),v(i,1,1),v(i,-1,1))
            quad(c,v(-1,-1,i),v(-1,1,i),v(1,1,i),v(1,-1,i))
        }
    }
    fun globe(c:Int,x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,n:Int=12) {
        fun point(i:Int,j:Int):Vertex {
            val a=(i*2*PI/n).toFloat()
            val b=((j*2.0/n-.5)*PI).toFloat()
            return Vertex(x+rx*cos(b)*sin(a),y+ry*sin(b),z+rz*cos(b)*cos(a))
        }
        for(j in 0 until n/2) for(i in 0 until n) {
            val shade=when {
                j<n/6 -> .53f
                j<n/3 -> .76f
                else -> 1f
            }
            quad(if(c==PLANET || c==SKY) c else c.tone(shade),point(i,j),point(i,j+1),point(i+1,j+1),point(i+1,j))
        }
    }
    fun ring(c:Int,x:Float,y:Float,z:Float,r:Float,width:Float,tilt:Float=0f) {
        fun v(i:Int,t:Float):Vertex {
            val a=i*PI.toFloat()/32
            return Vertex(x+t*sin(a),y+sin(tilt)*t*cos(a),z+cos(tilt)*t*cos(a))
        }
        for(i in 0 until 64) quad(c,v(i,r),v(i+1,r),v(i+1,r+width),v(i,r+width))
    }
}

// During chores, keep all virtual architecture above the working area.
fun overhead(theme:Realm,f:Surface):Architecture=Architecture().apply {
    val w=max(2.15f,f.width*.5f)
    val d=max(2.15f,f.depth*.5f)
    for(i in 0..3) {
        val angle=i*PI.toFloat()/2
        val x=sin(angle)*w
        val z=-cos(angle)*d
        fun detail(color:Int,offset:Float,y:Float,width:Float,height:Float) {
            box(color,x+cos(angle)*offset,y,z+sin(angle)*offset,width,height,.07f,-angle)
        }
        when(theme) {
            Realm.ASTRAL -> {
                globe(0x6A9CDE,x,2.72f,z,.285f,.285f,.285f,20)
                ring(0xBDF1FF,x,2.72f,z,.38f,.093f,.55f)
                ring(0x4976C1,x,2.72f,z,.51f,.024f,.55f)
                for(j in -5..5) if(abs(j)>1) detail(0xD9F4FF,j*.32f,2.48f+.28f*cos(j*7f),.036f,.036f)
            }
            Realm.NEON -> {
                detail(0x302957,0f,2.65f,3.8f,.14f)
                for(j in -8..8) {
                    detail(if(j%3==0) 0xFC308C else 0x43EFFF,j*.22f,2.52f,.18f,.033f)
                    detail(0x8734E5,j*.22f,2.79f,.15f,.14f+.12f*cos(j*1.3f))
                }
            }
            Realm.VILLA -> {
                detail(0xB07743,0f,2.91f,3.4f,.095f)
                for(j in -2..2) {
                    detail(0xB07743,j*.49f,2.77f,.018f,.33f)
                    globe(0xFFF3C7,x+cos(angle)*j*.49f,2.53f,z+sin(angle)*j*.49f,.128f,.09f,.128f)
                }
            }
            Realm.GROVE -> {
                detail(0x7F5733,0f,2.72f,3.75f,.062f)
                for(j in -7..7) {
                    val dx=x+cos(angle)*j*.25f
                    val dz=z+sin(angle)*j*.25f
                    globe(if(j%2==0) 0x418565 else 0x82C064,dx,2.67f+.09f*cos(j*2f),dz,.24f,.16f,.24f,8)
                    if(j%3==0) globe(0xFFD469,dx,2.41f,dz,.057f,.072f,.057f,8)
                }
            }
        }
    }
}

fun architecture(theme:Realm,f:Surface):Architecture=Architecture().apply {
    val random=Random(71)
    val station=theme==Realm.ASTRAL
    val neon=theme==Realm.NEON
    val villa=theme==Realm.VILLA
    val garden=theme==Realm.GROVE
    val tech=neon || station
    val frame=when(theme) { Realm.ASTRAL->0x496581; Realm.NEON->0x292240; Realm.VILLA->0xBD8359; Realm.GROVE->0x986D3F }
    val light=when(theme) { Realm.ASTRAL->0x9BF9FF; Realm.NEON->0xFF287B; Realm.VILLA->0xFFF4CC; Realm.GROVE->0xFFD151 }
    val w=max(2.35f,f.width*.5f+.16f)
    val d=max(2.35f,f.depth*.5f+.16f)
    val r=hypot(w,d)
    // The local origin is the centre of the measured floor.
    globe(SKY,0f,1.5f,0f,r*4.6f,r*3f,r*4.6f,48)
    box(if(villa) 0x208EAE else if(garden) 0x63996C else 0x111634,0f,-.67f,0f,r*8,1f,r*8)
    val count=(d*6).toInt().coerceIn(12,62)
    for(i in 0 until count) {
        val color=when {
            neon -> if(i%2==0) 0x1C193B else 0x211D3C
            station -> if(i%2==0) 0x526882 else 0x60758A
            villa -> if(i%3==0) 0xC7986C else 0xD9B088
            else -> if(i%2==0) 0x878557 else 0x879662
        }
        box(color,0f,-.052f,((i+.5f)/count*2-1)*d,w*2,.08f,2*d/count-.008f)
    }
    for(i in -1..1 step 2) {
        for(j in -1..1 step 2) box(frame,w*i,1.52f,d*j,.14f,3.12f,.14f)
        for(y in listOf(.04f,2.84f,3.03f)) {
            box(frame,w*i,y,0f,.15f,.105f,d*2)
            box(frame,0f,y,d*i,w*2,.105f,.15f)
            box(light,(w-.085f)*i,y,0f,.015f,.021f,d*2)
            box(light,0f,y,(d-.085f)*i,w*2,.021f,.015f)
        }
        for(j in -2..2) {
            box(frame,j*w/3,1.46f,d*i,.055f,2.93f,.12f)
            box(frame,w*i,1.46f,j*d/3,.12f,2.93f,.055f)
            if(tech) {
                box(0x39E9FF,j*w/3,1.8f,(d-.07f)*i,.015f,1.23f,.012f)
                box(0x39E9FF,(w-.07f)*i,1.8f,j*d/3,.012f,1.23f,.015f)
            }
        }
        if(villa || garden) {
            for(j in -6..6) box(frame,i*w*.93f,2.2f,j*.075f,.10f,1.52f,.036f)
            box(frame,i*w*.84f,2.7f,0f,.03f,.58f,.03f)
            globe(light,i*w*.84f,2.4f,0f,.19f,.12f,.19f)
        }
    }
    if(!garden) {
        box(if(villa) 0xF9E1BA else frame,0f,3.13f,0f,2*w,.11f,2*d)
        for(i in -2..2) box(light,w*i/3,3.053f,0f,.048f,.022f,1.76f*d)
        ring(light,0f,2.98f,0f,1.05f,.065f)
        ring(light,0f,2.99f,0f,1.29f,.016f)
    }
    if(station) {
        // A layered orbital horizon and visible docking hardware.
        globe(PLANET,-.52f*r,1.1f,-r*2.4f,r*.58f,r*.58f,r*.58f,96)
        for(j in -3..3) {
            val x=w*j*.29f
            box(0x344C63,x,.37f,-d+.09f,w*.26f,.65f,.28f)
            box(0x81A7BB,x,.67f,-d+.11f,w*.26f,.06f,.35f)
            for(i in -2..2) box(if(i==0) light else 0x132737,x+i*.053f,.39f,-d+.241f,.025f,.25f,.015f)
        }
        for(i in -3..3) {
            box(0x344C63,0f,3.012f,d*i*.31f,w*2,.09f,.095f)
            box(0xD7F4FF,0f,2.956f,d*i*.31f,w*.58f,.019f,.05f)
        }
        for(i in 0..10) ring(if(i%3==0) 0x6688B1 else 0xC8D9E8,-.52f*r,1.1f,
            -r*2.4f,r*(.68f+i*.014f),r*(if(i==6) .002f else .012f),.36f)
        ring(0x78B3D0,-.52f*r,1.1f,-r*2.4f,r*.85f,r*.02f,.36f)
        repeat(245) {
            val a=random.nextFloat()*6.2832f
            box(0xDFEEFF,r*3*cos(a),random.nextFloat()*r*4-r,r*3*sin(a),.029f,.029f,.029f)
        }
    }
    if(neon) repeat(40) { i->
        val a=i*.15708f
        val x=cos(a)*r*2.15f
        val z=sin(a)*r*2.15f
        val top=random.nextFloat()*6+.8f
        box(0x15172F,x,top/2,z,r*.27f,top,r*.25f,-a)
        for(j in 1..(top*3).toInt()) {
            val paint=if((i+j)%3==0) 0x2BDEFF else light
            box(paint,x,j*.31f,z,r*.275f,.033f,r*.255f,-a)
        }
    }
    if(villa || garden) {
        // Layered islands at different depths keep the horizon moving with the head.
        for(j in 0 until 13) {
            val a=j*.48f+.32f
            val distance=r*(2.85f+.36f*sin(7*a))
            val h=(.12f+.19f*cos(a*3f).pow(2))*r
            globe(if(j%2==0) 0x599899 else 0x407785,cos(a)*distance,-.18f,sin(a)*distance,
                r*.83f,h,r*.38f,12)
        }
        for(i in -1..1 step 2) {
            for(j in 0..4) {
                // Deep window reveals, fine brass hardware and inset ceiling fins.
                box(frame,i*(w-.46f+j*.083f),2.972f,0f,.045f,.16f,1.98f*d)
                box(light,i*(w-.46f+j*.083f),2.89f,0f,.018f,.008f,1.96f*d)
            }
        }
    }
    if(villa) {
        for(i in -1..1 step 2) {
            val x=i*w*.62f
            box(frame,x,2.65f,-d*.77f,.016f,.86f,.016f)
            for(j in 0..3) globe(if(j%2==0) light else frame,x,2.24f+j*.036f,-d*.77f,.177f-j*.017f,.037f,.177f-j*.017f,12)
            globe(light,x,2.188f,-d*.77f,.085f,.087f,.085f)
        }
        for(j in 0 until 20) {
            val a=j/19f
            val c=if(j<8) 0x369DA9 else 0x2C859E
            box(c,0f,-.192f,-d-r*a*3f,r*6,.092f,r*.165f)
        }
        for(j in 0..62) {
            val dist=d+j*.14f
            val x=dist/3+random.nextFloat()*.5f-.25f
            box(if(j%3==0) 0xFFD681 else light,x,-.131f,-dist,.06f+random.nextFloat()*.56f,.015f,.036f)
        }
        globe(0xFFEBB2,r,2.87f,-r*3,.86f,.86f,.86f,24)
        for(i in 1..38) box(0x77E3EA,random.nextFloat()*r*3-r,-.15f,-d-i*.24f,
            .45f+random.nextFloat()*1.3f,.035f,.034f)
    }
    if(garden || villa) repeat(if(garden) 26 else 10) { i->
        val a=i*2.4f
        val dist=r*(1.1f+random.nextFloat()*.57f)
        val x=dist*sin(a); val z=dist*cos(a)
        val h=.75f+random.nextFloat()*2.1f
        if(garden || z>0f) {
            box(0x664733,x,h*.5f,z,.17f,h,.17f)
            for(j in 0..2) globe(if((i+j)%2==0) 0x417853 else 0x80B951,
                x+sin(2f*j)*.47f,h+j*.24f,z+cos(2f*j)*.41f,.78f,.86f,.72f,10)
        }
    }
}

// Per-vertex gradients on a surrounding dome, with a local highlight toward the sun.
private fun skyLight(p:Vertex,r:Float,theme:Realm):Color4 {
    val h=((p.y-1.5f)/(3*r)).coerceIn(0f,1f)
    val t=sqrt(h)
    val (horizon,zenith)=when(theme) {
        Realm.VILLA -> 0xFFCE94 to 0x1664BC
        Realm.GROVE -> 0xFFF8C4 to 0x43B6DD
        Realm.ASTRAL -> 0x18285D to 0x030419
        Realm.NEON -> 0xD42087 to 0x110536
    }
    val glare=if(theme==Realm.VILLA) (.32f*p.x-.948f*p.z).div(4.6f*r).coerceIn(0f,1f).pow(28)*.42f else 0f
    fun channel(shift:Int):Float {
        val a=(horizon shr shift) and 255
        val b=(zenith shr shift) and 255
        return ((a+(b-a)*t)/255f+glare).coerceAtMost(1f)
    }
    return Color4(channel(16),channel(8),channel(0),1f)
}

// Banded atmosphere with a sunward highlight. All colours are computed
// on the sphere itself, so the horizon has parallax through the windows.
private fun atmosphere(p:Vertex,r:Float):Color4 {
    val x=(p.x+.52f*r)/(.58f*r)
    val y=(p.y-1.1f)/(.58f*r)
    val z=(p.z+2.4f*r)/(.58f*r)
    val sun=(.48f-.49f*x+.5f*y+.32f*z).coerceIn(.07f,1f)
    val u=y+.045f*sin(7*x+3*z)+.012f*cos(13*z+19*y)
    val gas=.63f+.22f*sin(18*u)+.11f*sin(57*u)+.04f*sin(106*u)
    val rim=(1f-max(0f,z*.98f+x*.2f)).pow(4)
    return Color4(.05f+.21f*sun*gas+.18f*rim,.09f+.58f*sun*gas+.24f*rim,.2f+.71f*sun*gas+.19f*rim,1f)
}

fun triangleMesh(vertices:List<Vertex>,name:String,colors:List<Color4>?=null):MeshResource {
    require(vertices.size in 3..65535 && vertices.size%3==0)
    // Supply every attribute sampled by UnlitMaterial. A position-only stream
    // can expose unrelated vertex memory as tint on the 6.2 emulator.
    val positions=vertices.map { Vector3(it.x,it.y,it.z) }
    val white=Color4(1f,1f,1f,1f)
    val uv=Vector2(0f,0f)
    val normals=ArrayList<Vector3>(positions.size)
    for(i in positions.indices step 3) {
        val a=positions[i+1]-positions[i]
        val b=positions[i+2]-positions[i]
        val x=a.y*b.z-a.z*b.y
        val y=a.z*b.x-a.x*b.z
        val z=a.x*b.y-a.y*b.x
        val n=sqrt(x*x+y*y+z*z)
        val normal=if(n>.000001f) Vector3(x/n,y/n,z/n) else Vector3(0f,1f,0f)
        repeat(3) { normals.add(normal) }
    }
    return MeshResource.createWithMeshModel(MeshModel(positions,positions.indices.toList(),
        normals=normals,uv0=List(vertices.size) { uv },colors=colors ?: List(vertices.size) { white }),name=name)
}

@Composable
fun EnvironmentModel(s:Session,parent:Entity) {
    val theme=s.realm
    val f=s.room.floor
    if(s.coverage==0 || s.scanning || (s.mixed && s.page in listOf(Page.STATS,Page.RESULT))) return
    val working=s.coverage<=50 && s.page in listOf(Page.PLAY,Page.ORGANIZE)
    val frameOpenings=s.shellVisible && s.canPreview && s.room.shell!=null
    LaunchedEffect(parent,theme,working,s.lighting,s.themeFade,frameOpenings) {
        val shapes=mutableListOf<MeshResource>()
        val paints=mutableListOf<UnlitMaterial>()
        val root=Entity()
        parent.addChild(root)
        try {
            root.components[TransformComponent::class.java]!!.setPosition(Vector3(f.x,f.y,f.z))
            val scene=withContext(Dispatchers.Default) {
                if(working) overhead(theme,f) else architecture(theme,f).apply {
                    if(frameOpenings) reveals(theme,f,s.room.openings)
                }
            }
            val colors=mutableListOf<Int>()
            root.enabled=false
            for((color,points) in scene.parts) {
                val material=UnlitMaterial.create()
                paints+=material
                material.setCullingMode(MaterialCullingMode.NONE)
                colors+=if(color==PLANET || color==SKY) 0xffffff else color
                for(chunk in points.chunked(60000)) {
                    val r=hypot(max(2.35f,f.width*.5f+.16f),max(2.35f,f.depth*.5f+.16f))
                    val tint=when(color) {
                        PLANET -> chunk.map { atmosphere(it,r) }
                        SKY -> chunk.map { skyLight(it,r,theme) }
                        else -> null
                    }
                    val mesh=triangleMesh(chunk,"hero_${theme.name}_${shapes.size}",tint)
                    shapes+=mesh
                    root.addChild(ModelEntity(mesh,material))
                }
                yield()
            }
            // Reveal only complete geometry. Animate light, never room scale or floor position.
            for(step in (if(s.themeFade) 0 else 10)..10) {
                val t=(.58f+.42f*sin(step*.15708f))*s.lighting*.01f
                paints.forEachIndexed { i,m ->
                    val c=colors[i]
                    m.setBaseColor(Color4((c shr 16)*t/255f,((c shr 8) and 255)*t/255f,(c and 255)*t/255f,1f))
                }
                if(!root.enabled) root.enabled=true
                delay(26)
            }
            awaitCancellation()
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            android.util.Log.w("SweepScape","Environment mesh unavailable",e)
            s.message="三维场景加载失败，请左旋恢复透视"
        } finally {
            root.destroy()
            paints.forEach { it.close() }
            shapes.forEach { it.close() }
        }
    }
}

// Model jambs and illuminated reveals in measured plane coordinates.
internal fun Architecture.reveals(theme:Realm,f:Surface,openings:List<Surface>) {
    val trim=when(theme) {
        Realm.ASTRAL -> 0x82F7FF
        Realm.NEON -> 0xFF3288
        Realm.VILLA -> 0xFFE5AF
        Realm.GROVE -> 0xC3ED88
    }
    val base=if(theme==Realm.VILLA || theme==Realm.GROVE) 0x915640 else 0x263758
    for(o in openings) {
        fun rail(c:Int,u:Float,v:Float,w:Float,h:Float,d:Float,offset:Float) {
            val p=o.world(u,.5f)
            box(c,p.x-f.x+offset*sin(o.yaw),o.y-f.y+v,p.z-f.z+offset*cos(o.yaw),w,h,d,o.yaw)
        }
        for(i in 0..1) {
            rail(base,i.toFloat(),0f,.078f,o.depth,.151f,0f)
            rail(trim,i.toFloat(),0f,.014f,o.depth,.016f,.079f)
            if(i==1 || o.area==Area.WINDOW) {
                val y=(i-.5f)*o.depth
                rail(base,.5f,y,o.width+.10f,.078f,.218f,0f)
                rail(trim,.5f,y,o.width,.018f,.01f,.113f)
            }
        }
        if(o.area==Area.WINDOW && o.width>1.35f) rail(base,.5f,0f,.026f,o.depth,.054f,0f)
    }
}
