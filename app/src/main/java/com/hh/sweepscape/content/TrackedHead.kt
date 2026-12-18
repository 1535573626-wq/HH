package com.hh.sweepscape.content

import android.os.SystemClock
import androidx.compose.runtime.*
import com.pico.spatial.tracking.motion.MotionTrackingProvider
import kotlinx.coroutines.*
import kotlin.math.abs

data class HeadPose(val id:Long,val p:Point,val height:Float,val time:Long)
class HeadLock {
    private var reference:HeadPose?=null
    private var previous:HeadPose?=null
    private var count=0
    fun calibrate(p:HeadPose,f:Surface):Boolean {
        if(p.height !in .012f.. .38f || !f.contains(p.p) || !f.inside(p.p)) return false
        reference=p
        breakStroke()
        return true
    }
    fun breakStroke() { previous=null; count=0 }
    fun contact(p:HeadPose,f:Surface):Point? {
        val anchor=reference ?: return null
        if(p.id!=anchor.id || !p.height.isFinite() || abs(p.height-anchor.height)>.04f ||
            !f.contains(p.p) || !f.inside(p.p)) {
            breakStroke()
            return null
        }
        val old=previous
        previous=p
        if(old==null || p.time-old.time !in 1..160 ||
            p.p.distance(old.p)>.05f+.003f*(p.time-old.time)) {
            count=1
            return null
        }
        if(++count<3) return null
        return f.uv(p.p.x,f.y,p.p.z)
    }
}

fun Session.startTracker() {
    grip(false)
    trackerLock=HeadLock()
    trackerPose=null
    trackerCalibrated=false
    useTracker=true
    trackerHint="请将一枚追踪器设为物体模式并固定在扫头中央"
}
fun Session.calibrateTracker() {
    val p=trackerPose
    if(p!=null && SystemClock.elapsedRealtime()-p.time in 0..160 && trackerLock.calibrate(p,room.floor)) {
        trackerCalibrated=true
        trackerHint="扫头已锁定，贴地直推"
        lift()
    } else trackerHint="请把扫头放在已扫描的空地，保持追踪器可见"
}

@Composable
fun TrackedHead(s:Session) {
    if(s.page!=Page.PLAY || !s.useTracker || !s.compact || !s.playing) return
    LaunchedEffect(s) {
        val provider=MotionTrackingProvider
        var lastFrame=Long.MIN_VALUE
        fun stopStroke() {
            s.trackerPose=null
            s.trackerLock.breakStroke()
            s.lift()
        }
        var watchdog:Job?=null
        try {
            provider.start()
            watchdog=launch {
                while(isActive) {
                    delay(100)
                    val last=s.trackerPose ?: continue
                    if(SystemClock.elapsedRealtime()-last.time>160) {
                        stopStroke()
                        s.trackerHint="追踪中断，清扫已停止"
                    }
                }
            }
            provider.dataFlow.collect { frame->
                if(lastFrame==frame.timestamp) return@collect
                lastFrame=frame.timestamp
                val pose=frame.poses.singleOrNull()
                if(pose==null || s.coverage !in 1..50) {
                    stopStroke()
                    s.trackerHint="请保持一枚追踪器在线，旋钮调到 1–50%"
                    return@collect
                }
                val v=pose.position
                val f=s.room.floor
                val p=HeadPose(pose.id,Point(v.x,v.z),v.y-f.y,SystemClock.elapsedRealtime())
                s.trackerPose=p
                if(!s.trackerCalibrated) {
                    s.trackerHint="检测到追踪器，扫头放平后选择贴地校准"
                    return@collect
                }
                val uv=s.trackerLock.contact(p,f)
                if(uv==null) {
                    s.lift()
                    s.trackerHint="检查扫头是否贴地、位于已扫范围内"
                } else {
                    s.trackerHint="已锁定扫头   ·   ${s.widthCm} cm"
                    s.sweep(uv,physical=true)
                }
            }
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) { s.trackerHint="追踪器不可用，请改用徒手练习" }
        finally {
            watchdog?.cancel()
            stopStroke()
            runCatching { provider.stop() }
        }
    }
}
