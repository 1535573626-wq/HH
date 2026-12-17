package com.hh.sweepscape.content

import kotlin.math.*

data class ToolPose(val x:Float,val height:Float,val z:Float,val dx:Float,val dz:Float) {
    fun isValid()=height in .02f..1.4f && hypot(dx,dz)>.2f && x.isFinite() && z.isFinite()
}

// A rigid proxy for a single dry, flat floor. Offset follows the right controller's
// horizontal forward direction. Articulated shafts cannot use this model reliably.
data class Tool(val height:Float,val offsetCm:Int,val widthCm:Int) {
    fun contact(p:ToolPose,floor:Surface):Point? {
        if(!p.isValid() || abs(p.height-height)>.045f) return null
        val scale=offsetCm*.01f/hypot(p.dx,p.dz)
        val x=p.x+p.dx*scale
        val z=p.z+p.dz*scale
        if(!floor.inside(Point(x,z))) return null
        return floor.uv(x,floor.y,z).takeIf { it.x in 0f..1f && it.z in 0f..1f }
    }
}
