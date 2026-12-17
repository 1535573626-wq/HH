package com.hh.sweepscape.content

import kotlin.math.*

// Group nearby semantic vertices before fitting a box. Otherwise two tables
// on opposite sides of a room could mask the entire free space in between.
data class Vertex(val x:Float, val y:Float, val z:Float)
fun furnitureFromMesh(area:Area, points:List<Vertex>, floor:Surface):Surface? =
    clustersFromMesh(area,points,floor).firstOrNull()

fun clustersFromMesh(area:Area, points:List<Vertex>, floor:Surface):List<Surface> {
    val buckets=points.filter { it.y-floor.y in .08f..1.55f && floor.contains(Point(it.x,it.z)) }
        .groupBy { floor(it.x*5).toInt() to floor(it.z*5).toInt() }.toMutableMap()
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
        if(cluster.size>=10) groups.add(cluster)
    }
    return groups.sortedByDescending { it.size }.mapNotNull { fitCluster(area,it) }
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
    val pieces=surfaces.filter { it.area==Area.TABLE || it.area==Area.SOFA }.toMutableList()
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
