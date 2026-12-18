package com.hh.sweepscape.content

import kotlin.math.*

data class Palm(val x:Float,val y:Float,val z:Float,val bent:Boolean) {
    val point get()=Point(x,z)
}

enum class GripStage { OFF, AIM, CHECK, SWEEP }

// A short straight pass with a nearly fixed shaft angle. This is not object tracking.
data class GripOffset(val palm:Palm,val dx:Float,val dz:Float) {
    companion object {
        fun fit(palm:Palm,target:Point,f:Surface):GripOffset? {
            if(!palm.bent || palm.y-f.y !in .28f..1.48f || !f.contains(target) || !f.inside(target)) return null
            val length=hypot(palm.point.distance(target),palm.y-f.y)
            if(length !in .45f..1.85f) return null
            return GripOffset(palm,target.x-palm.x,target.z-palm.z)
        }
    }
    fun estimate(hand:Palm,f:Surface):Point? {
        if(!hand.bent || abs(hand.y-palm.y)>.095f || palm.point.distance(hand.point)>1.15f) return null
        return Point(hand.x+dx,hand.z+dz).takeIf { f.contains(it) && f.inside(it) }
    }
}

class GripFilter {
    private var last:Point?=null
    private var time=0L
    private var stable=0
    fun reset() { last=null; stable=0; time=0L }
    fun update(p:Point?,now:Long):Point? {
        if(p==null) { reset(); return null }
        val old=last
        val dt=now-time
        time=now
        if(old==null || dt !in 1..170 || old.distance(p)>.09f+.0035f*dt) {
            last=p
            stable=1
            return null
        }
        val a=(1f-exp(-dt/35f)).coerceIn(.15f,1f)
        if(old.distance(p)>.003f) last=Point(old.x+(p.x-old.x)*a,old.z+(p.z-old.z)*a)
        stable++
        return last.takeIf { stable>=4 }
    }
}
