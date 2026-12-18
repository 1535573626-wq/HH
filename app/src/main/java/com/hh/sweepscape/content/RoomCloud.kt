package com.hh.sweepscape.content

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

// A local, untextured reconstruction. Only permanent architecture is kept.
// A real window is an opening onto the panorama, and movable objects stay separate.
enum class ShellPart { FLOOR, WALL, CEILING, FRAME }
data class Facet(val a:Vertex,val b:Vertex,val c:Vertex,val part:ShellPart) {
    private fun Vertex.minusV(v:Vertex)=Vertex(x-v.x,y-v.y,z-v.z)
    val u=b.minusV(a)
    val v=c.minusV(a)
    val area:Float
    init {
        val x=u.y*v.z-u.z*v.y
        val y=u.z*v.x-u.x*v.z
        val z=u.x*v.y-u.y*v.x
        area=.5f*sqrt(x*x+y*y+z*z)
    }
    fun at(s:Float,t:Float)=Vertex(a.x+s*u.x+t*v.x,a.y+s*u.y+t*v.y,a.z+s*u.z+t*v.z)
}

class RoomShell(val faces:List<Facet>) {
    companion object {
        const val MAX_POINTS=42000
        const val STRIDE=62*4
        val fields=listOf("x","y","z","nx","ny","nz","f_dc_0","f_dc_1","f_dc_2")+
            List(45) { "f_rest_$it" }+listOf("opacity","scale_0","scale_1","scale_2","rot_0","rot_1","rot_2","rot_3")
        fun build(triangles:List<Facet>):RoomShell? {
            val good=triangles.filter { it.area in .00001f..45f }.take(32000)
            return if(good.isEmpty()) null else RoomShell(good)
        }
    }
    fun ply(realm:Realm,floorY:Float):ByteBuffer {
        val area=faces.sumOf { it.area.toDouble() }.toFloat()
        val count=(area*540).roundToInt().coerceIn(512,MAX_POINTS)
        val header=buildString {
            append("ply\nformat binary_little_endian 1.0\nelement vertex $count\n")
            fields.forEach { append("property float $it\n") }
            append("end_header\n")
        }.toByteArray(Charsets.US_ASCII)
        val out=ByteBuffer.allocateDirect(header.size+count*STRIDE).order(ByteOrder.LITTLE_ENDIAN)
        out.put(header)
        val scale=ln((sqrt(area/count)*.86f).coerceIn(.008f,.17f))
        val colors=when(realm) {
            Realm.ASTRAL -> intArrayOf(0x344866,0xCBDFF0,0x6686A7,0x8BE8FF)
            Realm.NEON -> intArrayOf(0x1C1639,0x433263,0x221935,0x1BE9FF)
            Realm.VILLA -> intArrayOf(0xBE9268,0xF4DFBC,0xFFEFCF,0xFFF2DA)
            Realm.GROVE -> intArrayOf(0x527962,0x94BA8F,0xD4DAB5,0xFFE28A)
        }
        val blank=ByteArray(45*4)
        // Stratify by triangle area so small scan patches do not consume the budget.
        var j=0
        var cumulative=faces[0].area
        repeat(count) { i->
            val sample=area*(i+.5f)/count
            while(sample>cumulative && j<faces.lastIndex) cumulative+=faces[++j].area
            val face=faces[j]
            val p=sqrt(((i+.5)*.754877666%1.0).toFloat())
            val q=((i+.5)*.569840291%1.0).toFloat()
            val point=face.at(p*(1-q),p*q)
            val x=point.x; val y=point.y-floorY; val z=point.z
            val wall=face.part==ShellPart.WALL
            val floor=face.part==ShellPart.FLOOR
            val tech=realm==Realm.NEON || realm==Realm.ASTRAL
            val seam=wall && (abs(y-.14f)<.05f || abs(y-2.24f)<.055f)
            val panel=floor && min(abs(x-round(x)),abs(z-round(z)))<.023f
            val color=when {
                seam && realm==Realm.NEON && y>1 -> 0xFF478D
                seam || (tech && panel) -> colors[3]
                else -> colors[face.part.ordinal]
            }
            val light=when {
                seam -> 1f
                realm==Realm.VILLA && floor -> .94f+.055f*sin(z*18f+x*.42f)
                realm==Realm.GROVE -> .9f+.09f*sin(x*4+y)*cos(z*5+y)
                wall -> .74f+.23f*y.coerceIn(0f,2.4f)/2.4f
                else -> .97f
            }
            out.putFloat(x).putFloat(point.y).putFloat(z)
            repeat(3) { out.putFloat(0f) }
            for(shift in 16 downTo 0 step 8) {
                val value=((color shr shift) and 255)/255f*light
                out.putFloat((value-.5f)/.2820948f)
            }
            out.put(blank)
            out.putFloat(if(seam) 3f else 1.15f)
            repeat(3) { out.putFloat(scale) }
            out.putFloat(1f).putFloat(0f).putFloat(0f).putFloat(0f)
        }
        out.flip()
        return out
    }
}
