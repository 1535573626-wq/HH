package com.hh.sweepscape.content

import kotlin.math.*

// One large floor quad would cover the gaps between the captured islands. Keep
// the measured triangles for cleaning, but give the map room for nearby furniture.
fun capturedFloor(planes:List<Surface>,nearby:List<Surface> = emptyList()):Surface? {
    val floors=planes.filter { it.area==Area.FLOOR }
    val base=floors.maxByOrNull { it.width*it.depth } ?: return null
    fun Surface.closeTo(f:Surface,gap:Float)=
        abs(x-f.x)<(width+f.width)/2+gap && abs(z-f.z)<(depth+f.depth)/2+gap
    val patches=floors.filter { abs(it.y-base.y)<.065f && it.closeTo(base,2.1f) }
    val bounds=patches+nearby.filter { obj->obj.area.movable && patches.any { obj.closeTo(it,1.6f) } }
    if(bounds.size==1) return base
    fun extent(s:Surface):List<Point> {
        val a=s.world(0f,0f); val b=s.world(1f,0f)
        val c=s.world(1f,1f); val d=s.world(0f,1f)
        return listOf(a,b,c,a,c,d)
    }
    val xmin=bounds.minOf { it.x-it.width/2 }
    val xmax=bounds.maxOf { it.x+it.width/2 }
    val zmin=bounds.minOf { it.z-it.depth/2 }
    val zmax=bounds.maxOf { it.z+it.depth/2 }
    return base.copy(x=(xmin+xmax)/2,z=(zmin+zmax)/2,width=xmax-xmin,depth=zmax-zmin,
        triangles=patches.flatMap { s->s.triangles.ifEmpty { extent(s) } })
}

// Group nearby semantic vertices before fitting a box. Otherwise two tables
// on opposite sides of a room could mask the entire free space in between.
data class Vertex(val x:Float, val y:Float, val z:Float)
fun furnitureFromMesh(area:Area, points:List<Vertex>, floor:Surface):Surface? =
    clustersFromMesh(area,points,floor).firstOrNull()

fun clustersFromMesh(area:Area, points:List<Vertex>, floor:Surface):List<Surface> {
    val buckets=points.filter { it.y-floor.y in .08f..1.65f && floor.contains(Point(it.x,it.z),1.5f) }
        .groupBy { floor(it.x*4).toInt() to floor(it.z*4).toInt() }.toMutableMap()
    val groups=mutableListOf<List<Vertex>>()
    while(buckets.isNotEmpty()) {
        val queue=ArrayDeque<Pair<Int,Int>>()
        val cluster=mutableListOf<Vertex>()
        val first=buckets.keys.first()
        queue.add(first)
        cluster.addAll(buckets.remove(first)!!)
        while(queue.isNotEmpty()) {
            val (x,z)=queue.removeFirst()
            for(i in x-1..x+1) for(j in z-1..z+1) {
                val cell=buckets.remove(i to j) ?: continue
                cluster.addAll(cell)
                queue.add(i to j)
            }
        }
        if(cluster.size>=6) groups.add(cluster)
    }
    return groups.sortedByDescending { it.size }.flatMap {
        if(area==Area.CHAIR) separateChairs(it) else listOfNotNull(fitCluster(area,it))
    }
}

// A row of adjacent seat backs is often a single mesh. Split along the long
// principal axis only if both sides have the footprint of a chair.
private fun separateChairs(group:List<Vertex>,depth:Int=0):List<Surface> {
    if(group.size<6) return emptyList()
    val whole=fitCluster(Area.CHAIR,group)
    if(depth<5 && group.size>=12) {
        val cx=group.sumOf { it.x.toDouble() }.toFloat()/group.size
        val cz=group.sumOf { it.z.toDouble() }.toFloat()/group.size
        var xx=0f; var xz=0f; var zz=0f
        for(v in group) {
            xx+=(v.x-cx)*(v.x-cx)
            zz+=(v.z-cz)*(v.z-cz)
            xz+=(v.x-cx)*(v.z-cz)
        }
        val angle=.5f*atan2(2*xz,xx-zz)
        val dx=cos(angle); val dz=sin(angle)
        fun along(v:Vertex)=v.x*dx+v.z*dz
        val row=group.sortedBy(::along)
        val start=along(row[row.size/50])
        val end=along(row[row.lastIndex-row.size/50])
        if(end-start>1.02f) {
            val split=(6..row.size-6).filter { i->
                along(row[i-1])-start>.30f && end-along(row[i])>.30f
            }.sortedByDescending { i->
                val a=along(row[i-1]); val b=along(row[i])
                b-a-.044f*abs((a+b-start-end)/2)
            }.take(10)
            for(i in split) {
                val left=row.subList(0,i)
                val right=row.subList(i,row.size)
                if(fitCluster(Area.CHAIR,left)==null || fitCluster(Area.CHAIR,right)==null) continue
                val a=separateChairs(left,depth+1)
                val b=separateChairs(right,depth+1)
                if(a.isNotEmpty() && b.isNotEmpty()) return a+b
            }
        }
    }
    return listOfNotNull(whole?.takeIf { max(it.width,it.depth)<1.25f })
}

private fun fitCluster(area:Area,largest:List<Vertex>):Surface? {
    val xs=largest.map { it.x }.sorted()
    val zs=largest.map { it.z }.sorted()
    val ys=largest.map { it.y }.sorted()
    val low=xs.size/50
    val high=xs.lastIndex-low
    val w=xs[high]-xs[low]
    val d=zs[high]-zs[low]
    if(w !in .26f..4.5f || d !in .26f..4.5f) return null
    val height=ys[if(area==Area.SOFA) ys.size/2 else high]
    return Surface(area,(xs[low]+xs[high])/2,height,(zs[low]+zs[high])/2,w,d)
}

fun Room.withProxies():List<Surface> {
    val pieces=furniture.filter { it.area==Area.TABLE || it.area==Area.SOFA || it.area==Area.CHAIR }
        .sortedWith(compareBy({ it.area.ordinal },{ it.x },{ it.z })).take(18).toMutableList()
    if(pieces.isNotEmpty()) return pieces
    val f=floor
    for(area in listOf(Area.SOFA,Area.TABLE)) {
        if(pieces.any { it.area==area }) continue
        val sofa=area==Area.SOFA
        val w=min(if(sofa) 1.8f else 1.1f,f.width*.35f)
        val d=min(.75f,f.depth*.26f)
        val target=Surface(area,f.x,f.y+if(sofa) .5f else .74f,f.z,w,d)
        search@ for(j in 2..8) for(i in 2..8) {
            val pt=f.world(if(sofa) i/10f else 1-i/10f,j/10f)
            val option=target.copy(x=pt.x,z=pt.z)
            if(option.fitsInside(f,pieces)) {
                pieces+=option
                break@search
            }
        }
    }
    return pieces
}

// Bind each classified triangle to at most one movable piece. Keep it in
// floor-relative object space so the real surface follows a virtual pickup.
fun capturedDetails(items:List<Surface>,fragments:Map<Area,List<Vertex>>,floor:Float):Map<Surface,List<Vertex>> {
    val result=mutableMapOf<Surface,MutableList<Vertex>>()
    for((area,tris) in fragments) {
        val group=items.filter { it.area==area }
        for(i in 0..tris.size-3 step 3) {
            val a=tris[i]; val b=tris[i+1]; val c=tris[i+2]
            val center=Point((a.x+b.x+c.x)/3,(a.z+b.z+c.z)/3)
            val item=group.filter { it.contains(center,.05f) }.minByOrNull { center.distance(Point(it.x,it.z)) } ?: continue
            val tri=listOf(a,b,c)
            if(tri.any { !item.contains(Point(it.x,it.z),.09f) || it.y-floor !in -.04f..1.9f }) continue
            val list=result.getOrPut(item) { mutableListOf() }
            for(v in tri) list+=Vertex(v.x-item.x,v.y-floor,v.z-item.z)
        }
    }
    return result.filterValues { it.size>=18 }
}
