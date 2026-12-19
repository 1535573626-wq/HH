package com.hh.sweepscape.content

import kotlin.math.*
import kotlin.random.Random

enum class Realm(val title: String, val texture: String) {
    ASTRAL("太空站","orbit"), NEON("霓虹工厂","industrial"),
    VILLA("海景别墅","villa"), GROVE("清新花园","grove")
}
enum class Dirt(val title: String, val floorTool: Implement?) {
    MUD("泥渍",Implement.WASHER), LEAVES("落叶",Implement.VACUUM), DUST("灰尘",Implement.VACUUM),
    WATER("水渍",null), LAVA("岩浆",Implement.WASHER), RIBBON("彩带",Implement.VACUUM), FUR("猫毛",Implement.VACUUM)
}
// A cloth uses palm contact rather than the calibration flow for a shaft tool.
internal fun Area.recommend(dirt:Dirt)=if(this==Area.FLOOR) dirt.floorTool else null
internal fun Implement?.modelFile()=this?.name?.lowercase() ?: "cloth"
internal fun Implement?.modelTitle()=this?.title ?: "抹布"
enum class Area(val title: String, val upright: Boolean = false) {
    FLOOR("地面"), SOFA("沙发"), TABLE("桌面"), WINDOW("窗户玻璃",true), WALL("墙面",true),
    CHAIR("椅子"), CABINET("柜子"), BED("床"), PLANT("盆栽"), DOOR("门",true);
    val movable get()=this in listOf(SOFA,TABLE,CHAIR,CABINET,BED,PLANT)
    val cleanable get() = this == FLOOR || this == TABLE || this == WINDOW
}
data class Point(val x: Float, val z: Float) {
    fun distance(p: Point) = hypot(x-p.x, z-p.z)
}
data class Surface(val area: Area, val x: Float, val y: Float, val z: Float,
                   val width: Float, val depth: Float, val yaw: Float = 0f,
                   val triangles: List<Point> = emptyList()) {
    private val c = cos(yaw)
    private val s = sin(yaw)
    fun uv(px: Float, py: Float, pz: Float) = Point(
        ((px-x)*c-(pz-z)*s)/width+.5f,
        .5f + (if(area.upright) y-py else (px-x)*s+(pz-z)*c)/depth)
    fun world(u: Float,v: Float): Point {
        val dx = (u-.5f)*width
        val dz = if(area.upright) 0f else (v-.5f)*depth
        return Point(x+c*dx+s*dz,z-s*dx+c*dz)
    }
    fun contains(p: Point, margin: Float = 0f) =
        abs(p.x-x) <= width/2+margin && abs(p.z-z) <= depth/2+margin
    fun fitsInside(floor: Surface, others: List<Surface>): Boolean {
        if (abs(x-floor.x)+width/2 > floor.width/2 || abs(z-floor.z)+depth/2 > floor.depth/2) return false
        if (others.any { it !== this && abs(it.x-x)<(width+it.width)/2 && abs(it.z-z)<(depth+it.depth)/2 }) return false
        return (-2..2).all { i -> (-2..2).all { j ->
            floor.inside(Point(x+i*width/4,z+j*depth/4))
        }}
    }
    fun inside(p: Point): Boolean {
        if (triangles.isEmpty()) return true
        fun edge(a: Point,b: Point) = (b.x-a.x)*(p.z-a.z)-(b.z-a.z)*(p.x-a.x)
        for(i in 0..triangles.size-3 step 3) {
            val a = triangles[i]; val b = triangles[i+1]; val c = triangles[i+2]
            val d = edge(a,b); val e = edge(b,c); val f = edge(c,a)
            if (abs(d+e+f)>1e-7f && (minOf(d,e,f)>=-1e-6f || maxOf(d,e,f)<=1e-6f)) return true
        }
        return false
    }
}
data class Room(
    val surfaces:List<Surface>,
    val demo:Boolean,
    val detected:List<Surface> = emptyList(),
    val shell:RoomShell?=null,
    val reference:Surface?=null,
    val details:Map<Surface,List<Vertex>> = emptyMap()
) {
    val openings=surfaces.filter { it.area==Area.DOOR || it.area==Area.WINDOW }
    val floor = surfaces.first { it.area == Area.FLOOR }
    val origin get()=reference ?: floor
    val furniture = detected.ifEmpty { surfaces.filter { it.area.movable } }
    companion object {
        fun studio() = Room(listOf(
            Surface(Area.FLOOR,0f,0f,-1.65f,5.6f,5.2f),
            Surface(Area.SOFA,-1.53f,.52f,-3.37f,1.85f,.83f),
            Surface(Area.TABLE,1.55f,.77f,-2.78f,1.25f,.78f),
            Surface(Area.WINDOW,2.77f,1.58f,-1.75f,1.7f,1.5f,-PI.toFloat()/2),
            Surface(Area.WALL,0f,1.58f,-4.21f,4.9f,2.72f)
        ),true)
    }
}

// The mask lives in surface coordinates. A theme has no access to the remaining dirt.
class Mask(val surface: Surface, val dirt: Dirt, obstacles: List<Surface>, seed: Int) {
    val cols = (surface.width*28).roundToInt().coerceIn(16,180)
    val rows = (surface.depth*28).roundToInt().coerceIn(16,180)
    val cells = ByteArray(cols*rows)
    // Coverage is independent of particle density. Holes, furniture and
    // manual exclusions never enter the set of available cells.
    private val unswept=BooleanArray(cells.size)
    var sweptCells=0
        private set
    val sweptArea get()=surface.width.toDouble()*surface.depth*sweptCells/cells.size
    var gap:Point?=null
        private set
    val total: Int
    var left: Int
        private set
    init {
        val rng = Random(seed+surface.area.ordinal*139)
        val scatter = dirt == Dirt.LEAVES || dirt == Dirt.RIBBON || dirt == Dirt.FUR
        val clusters = List((surface.width*surface.depth*1.65f).toInt().coerceIn(5,70)) {
            Point(.08f+.84f*rng.nextFloat(),.08f+.84f*rng.nextFloat())
        }
        for (i in cells.indices) {
            val u = (i%cols+.5f)/cols
            val v = (i/cols+.5f)/rows
            val p = surface.world(u,v)
            if (surface.area == Area.FLOOR && (obstacles.any { it.contains(p,.06f) } || !surface.inside(p))) continue
            unswept[i]=true
            if(dirt==Dirt.LEAVES || dirt==Dirt.RIBBON || dirt==Dirt.FUR) {
                // Cover the accessible floor with a jittered layer, even in large spaces.
                val count=if(dirt==Dirt.LEAVES) 100f else if(dirt==Dirt.RIBBON) 30f else 18f
                val density=(surface.width*surface.depth*count/cells.size).coerceIn(.015f,.92f)
                if(rng.nextFloat()<density) cells[i]=3
                continue
            }
            if (dirt == Dirt.DUST) { cells[i]=4; continue }
            val dist = clusters.minOf { hypot((it.x-u)*surface.width,(it.z-v)*surface.depth) }
            val amount = .34f + .09f*sin(u*49)*cos(v*61) + .07f*rng.nextFloat()-dist
            if(amount>0f) cells[i]=(amount*11+1).toInt().coerceAtMost(4).toByte()
        }
        if(scatter && cells.none { it>0 }) {
            val i=cells.indices.firstOrNull { index ->
                val p=surface.world((index%cols+.5f)/cols,(index/cols+.5f)/rows)
                surface.area!=Area.FLOOR || (obstacles.none { it.contains(p,.06f) } && surface.inside(p))
            }
            if(i!=null) cells[i]=3
        }
        if (scatter && dirt!=Dirt.LEAVES && !surface.area.upright) {
            val limit = if (surface.area==Area.FLOOR) 152 else 34
            val kept = mutableListOf<Int>()
            for(i in cells.indices.filter { cells[it]>0 }.shuffled(rng)) {
                if (kept.size>=limit || kept.any { j ->
                    val x=i%cols-j%cols
                    val z=i/cols-j/cols
                    x*x+z*z<16
                }) cells[i]=0 else kept+=i
            }
        }
        total = cells.count { it>0 }
        left = total
    }

    // Sweep a capsule along the path, avoiding gaps between pose samples.
    fun erase(start: Point, end: Point, radius: Float): Int {
        val w=surface.width; val h=surface.depth
        val dx=(end.x-start.x)*w; val dz=(end.z-start.z)*h
        val len2=dx*dx+dz*dz
        var n=0
        val x0=((min(start.x,end.x)-radius/w)*cols).toInt().coerceAtLeast(0)
        val x1=((max(start.x,end.x)+radius/w)*cols).toInt().coerceAtMost(cols-1)
        val z0=((min(start.z,end.z)-radius/h)*rows).toInt().coerceAtLeast(0)
        val z1=((max(start.z,end.z)+radius/h)*rows).toInt().coerceAtMost(rows-1)
        for (z in z0..z1) for(x in x0..x1) {
            val i=z*cols+x
            if(!unswept[i]) continue
            val a=((x+.5f)/cols-start.x)*w; val b=((z+.5f)/rows-start.z)*h
            val t=if(len2<1e-9f) 0f else ((a*dx+b*dz)/len2).coerceIn(0f,1f)
            if ((a-dx*t).pow(2)+(b-dz*t).pow(2) <= radius*radius) {
                unswept[i]=false
                sweptCells++
                if(cells[i]>0) {
                    cells[i]=0
                    n++
                }
            }
        }
        left-=n
        if(n>0 && left*4<=total) {
            // Keep a stable target until it is cleared. Only choose actual dirt.
            val old=gap
            if(old==null || cells[(old.z*rows).toInt()*cols+(old.x*cols).toInt()].toInt()==0) {
                var nearest=Float.POSITIVE_INFINITY
                gap=null
                if(left>0) for(i in cells.indices) {
                    if(cells[i].toInt()==0) continue
                    val u=(i%cols+.5f)/cols
                    val v=(i/cols+.5f)/rows
                    val dist=((u-end.x)*w).pow(2)+((v-end.z)*h).pow(2)
                    if(dist<nearest) { nearest=dist; gap=Point(u,v) }
                }
            }
        }
        return n
    }
}

class Round(val room: Room, choices: Map<Area,Dirt>, seed: Int, exclusions:List<Surface> = emptyList()) {
    val masks = room.surfaces.filter { it.area.cleanable }.mapNotNull { surface ->
        choices[surface.area]?.let { Mask(surface,it,room.furniture+exclusions,seed) }
    }.filter { it.total>0 }
    var realm = Realm.ASTRAL
    val total = masks.sumOf { it.total }
    val remaining get() = masks.sumOf { it.left }
    val percent get() = if(total==0) 0 else 100*(total-remaining)/total
    var combo=0
    var peak=0
    var score=0
    var motionMs=0L
        private set
    var travelMeters=0.0
        private set
    val work=mutableMapOf<Chore,Long>()
    val reference=mutableMapOf<Chore,Long>()
    var activeMs=0L
    private var previous: Point?=null
    private var lastTick=0L
    private var lastHit=-5000L
    private var previousMask: Mask?=null

    fun lift() { previous=null }
    fun stroke(mask: Mask, uv: Point, ms: Long, physical: Boolean, radius:Float=if(physical) .15f else .28f, chore:Chore=Chore.forSurface(mask.surface.area,null)): Int {
        if(mask !in masks || uv.x !in 0f..1f || uv.z !in 0f..1f) { lift(); return 0 }
        val dt = ms-lastTick
        val old = previous?.takeIf { previousMask==mask && dt in 0..220 }
        val distance = if(old==null) 0f else hypot((old.x-uv.x)*mask.surface.width,(old.z-uv.z)*mask.surface.depth)
        val continuous = old!=null && (!physical || distance<min(.55f,.035f+.003f*dt))
        if(continuous && distance>.002f) {
            motionMs+=dt
            reference[chore]=(reference[chore] ?: 0L)+dt
            travelMeters+=distance
            if(physical) {
                activeMs+=dt
                work[chore]=(work[chore] ?: 0L)+dt
            }
        }
        lastTick=ms
        previous=uv
        previousMask=mask
        val removed=mask.erase(if(continuous) old!! else uv,uv,radius)
        if(removed>0) {
            if(ms-lastHit>1500) combo=0
            val milestones=percent - 100*(total-remaining-removed)/total
            combo+=milestones
            peak=max(peak,combo)
            score+=removed+milestones*min(combo,10)
            lastHit=ms
        }
        return removed
    }
    fun kcal(kg:Int)=work.entries.sumOf { (type,ms)->type.energy(ms,kg) }
}
