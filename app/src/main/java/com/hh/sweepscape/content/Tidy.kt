package com.hh.sweepscape.content

import kotlin.math.*

// Propose a one-session reference from the scanned room. With no personal
// baseline, require a consistent row beside a table or a single empty seat in a regular row.
fun Blueprint.suggestTidy(floor:Surface):Blueprint? {
    val seats=items.filter { it.area==Area.CHAIR }
    val options=mutableMapOf<Footprint,MutableList<Footprint>>()
    for(table in items.filter { it.area==Area.TABLE }) {
        for(across in listOf(true,false)) for(side in listOf(-1,1)) {
            fun gap(a:Footprint)=if(across) side*(a.z-table.z)-(a.d+table.d)/2
                else side*(a.x-table.x)-(a.w+table.w)/2
            fun along(a:Footprint)=if(across) a.x-table.x else a.z-table.z
            val span=if(across) table.w else table.d
            val row=seats.filter { abs(along(it))<=span/2+.14f && gap(it) in -.12f..1.42f }
            val tucked=row.filter { gap(it) in -.12f.. .29f }
            if(tucked.size<2 || tucked.maxOf(::gap)-tucked.minOf(::gap)>.21f) continue
            val normal=max(.06f,tucked.map(::gap).sorted()[tucked.size/2])
            for(seat in row) {
                val distance=gap(seat)-normal
                if(distance !in .32f..1.28f || tucked.count { it.compatible(seat) }<2) continue
                val goal=if(across) seat.copy(z=seat.z-side*distance) else seat.copy(x=seat.x-side*distance)
                val shift=Change(Difference.MOVED,0,goal,seat)
                if(shift.guideProblem(floor,items)==null) options.getOrPut(seat) { mutableListOf() }+=goal
            }
        }
    }
    // A meeting room may have no labelled table. Require a complete pattern
    // A B _ D (or A _ C D), even on a diagonal, before suggesting the gap.
    if(items.none { it.area==Area.TABLE } && seats.size in 4..32) {
        for((i,a) in seats.withIndex()) for(b in seats.drop(i+1)) {
            if(!a.compatible(b)) continue
            val spacing=a.center.distance(b.center)/3
            if(spacing !in .55f..1.25f) continue
            val dx=(b.x-a.x)/3
            val dz=(b.z-a.z)/3
            val slots=(1..2).map { j->Point(a.x+dx*j,a.z+dz*j) }
            val gap=slots.singleOrNull { p->seats.none { p.distance(it.center)<.14f } } ?: continue
            val other=slots.first { it!=gap }
            val middle=seats.singleOrNull { other.distance(it.center)<.14f } ?: continue
            if(!middle.compatible(a)) continue
            val seat=seats.singleOrNull {
                val x=it.x-gap.x
                val z=it.z-gap.z
                a.compatible(it) && abs(x*dx+z*dz)/spacing<.14f &&
                    abs(x*dz-z*dx)/spacing in .35f.. .96f
            } ?: continue
            val goal=seat.copy(x=gap.x,z=gap.z)
            if(Change(Difference.MOVED,0,goal,seat).guideProblem(floor,items)==null)
                options.getOrPut(seat) { mutableListOf() }+=goal
        }
    }
    val next=items.toMutableList()
    for((seat,possible) in options) {
        val goal=possible.singleOrNull() ?: continue
        if(Change(Difference.MOVED,0,goal,seat).guideProblem(floor,next)!=null) continue
        next[items.indexOf(seat)]=goal
    }
    if(next==items) return null
    val plan=copy(items=next)
    val changes=compareRoom(plan,this).changes
    return plan.takeIf { changes.isNotEmpty() && changes.all { it.kind==Difference.MOVED } }
}
