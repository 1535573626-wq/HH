package com.hh.sweepscape.content

import java.time.LocalDate
import java.util.Locale
import kotlin.math.min

// 2024 Adult Compendium, Home Activities. Approximate gross expenditure.
// Training shots and emulator frames can illustrate the same task, but must
// never enter the user's physical activity history.
enum class Chore(val title:String, val met:Double, val code:String) {
    VACUUM("吸尘",3.0,"05043"), SWEEP("扫地",3.3,"05010"), MOP("拖地",3.5,"05021"),
    TABLE("擦桌",2.5,"05032"), GLASS("擦窗",3.3,"05022"), TIDY("整理",2.8,"05025");

    fun energy(ms:Long,kg:Int)=met*kg*ms.coerceAtLeast(0)/3600000.0

    companion object {
        fun forSurface(area:Area,tool:Implement?)=when(area) {
            Area.WINDOW -> GLASS
            Area.TABLE -> TABLE
            else -> when(tool) {
                Implement.BROOM -> SWEEP
                Implement.WASHER -> MOP
                else -> VACUUM
            }
        }
    }
}

fun decimal(v:Double)=String.format(Locale.ROOT,"%.1f",v)
fun energyText(v:Double)=if(v>0 && v<.05) "<0.1" else decimal(v)

data class ActivityDay(val day:Long, val ms:Long=0, val kcal:Double=0.0, val area:Double=0.0,
                       val sessions:Int=0, val restored:Int=0) {
    fun encode()=listOf(day,ms,kcal,area,sessions,restored).joinToString(",")
    companion object {
        fun read(row:String):ActivityDay?=runCatching {
            val a=row.split(',')
            ActivityDay(a[0].toLong(),a[1].toLong(),a[2].toDouble(),a[3].toDouble(),a[4].toInt(),a[5].toInt())
        }.getOrNull()?.takeIf { it.ms>=0 && it.kcal.isFinite() && it.kcal>=0 &&
            it.area.isFinite() && it.area>=0 && it.sessions>0 && it.restored>=0 }
    }
}

fun Hero.activityWeek(now:LocalDate)=List(7) { i->
    val day=now.toEpochDay()-6+i
    activity.find { it.day==day } ?: ActivityDay(day)
}

fun Hero.logWorkout(date:LocalDate,ms:Long,kcal:Double,area:Double,restored:Int=0):Hero {
    val d=date.toEpochDay()
    val old=activity.singleOrNull { it.day==d } ?: ActivityDay(d)
    val current=ActivityDay(d,old.ms+ms,old.kcal+kcal,old.area+area,old.sessions+1,old.restored+restored)
    return copy(activity=activity.filter { it.day in d-27 until d }+current)
}

// Timestamp and distance checks exclude waiting for a scan, head jitter and
// tracking discontinuities. Count motion during the real-world guide only.
class GuideMotion {
    var ms=0L
        private set
    private var last:Point?=null
    private var tick=0L
    fun sample(p:Point?,now:Long) {
        val dt=now-tick
        val distance=last?.let { p?.distance(it) }
        if(dt in 20..250 && distance!=null && distance in .009f..(.018f+.002f*dt)) ms+=dt
        tick=now
        last=p
    }
}

// A palm within a shallow slab above an identified tabletop or window.
// No remote ray casts. Require three continuous samples in the same plane.
class ClothContact {
    private var last:Point?=null
    private var tick=0L
    private var stable=0
    fun release() { last=null; stable=0 }
    fun sample(f:Surface,p:Vertex?,now:Long):Point? {
        if(p==null || (f.area!=Area.TABLE && f.area!=Area.WINDOW)) { release(); return null }
        val height=if(f.area==Area.WINDOW) (p.x-f.x)*kotlin.math.sin(f.yaw)+(p.z-f.z)*kotlin.math.cos(f.yaw) else p.y-f.y
        val uv=f.uv(p.x,p.y,p.z)
        if(height !in -.018f.. .085f || uv.x !in 0f..1f || uv.z !in 0f..1f) { release(); return null }
        val dt=now-tick
        val prev=last
        tick=now
        last=uv
        val step=prev?.let { kotlin.math.hypot((uv.x-it.x)*f.width,(uv.z-it.z)*f.depth) }
        stable=if(step!=null && dt in 1..160 && step<.04f+.0026f*dt) min(3,stable+1) else 1
        return uv.takeIf { stable>=3 }
    }
}
