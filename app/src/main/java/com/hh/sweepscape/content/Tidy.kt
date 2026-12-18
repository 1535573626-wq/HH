package com.hh.sweepscape.content

import kotlin.math.*

// Propose a one-session reference from the scanned room. With no personal
// baseline, only infer an outlier relative to a consistent row beside a table.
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
