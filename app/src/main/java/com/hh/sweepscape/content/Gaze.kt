package com.hh.sweepscape.content

import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.*
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.eye.EyeTrackingProvider
import kotlinx.coroutines.*
import kotlin.math.*

const val EYE="com.picovr.permission.EYE_TRACKING"

// Distances along the ray, in metres. Pass through the open area under a table.
fun gazeHit(items:List<Surface>,floorY:Float,o:Vertex,r:Vertex):Int {
    var best=10f
    var hit=-1
    for((i,item) in items.withIndex()) {
        val top=(item.y-floorY).coerceIn(.28f,1.4f)
        val chair=item.area==Area.CHAIR
        val h=if(chair) min(.46f,top*.65f) else top
        val w=item.width
        val d=item.depth
        fun test(x:Float,y:Float,z:Float,width:Float,height:Float,depth:Float) {
            var near=.05f
            var far=best
            fun axis(pos:Float,dir:Float,extent:Float):Boolean {
                val a=extent*.5f+.022f
                if(abs(dir)<1e-6f) return abs(pos)<=a
                val p=(-a-pos)/dir
                val q=(a-pos)/dir
                near=max(near,min(p,q))
                far=min(far,max(p,q))
                return far>=near
            }
            if(axis(o.x-item.x-x,r.x,width) && axis(o.y-floorY-y,r.y,height) &&
                axis(o.z-item.z-z,r.z,depth) && near<best) { best=near; hit=i }
        }
        if(item.area==Area.SOFA) test(0f,(h+.38f)*.5f,0f,w,h+.38f,d)
        else if(item.area in setOf(Area.BED,Area.CABINET,Area.PLANT)) test(0f,top/2,0f,w,top,d)
        else {
            test(0f,h-.04f,0f,w,.17f,d)
            for(a in listOf(-1,1)) for(b in listOf(-1,1)) test(a*w*.4f,h*.45f,b*d*.4f,.08f,h*.9f,.08f)
            if(chair) {
                val back=(top-h).coerceIn(.22f,.58f)
                val side=abs(sin(item.yaw))>.5f
                test(-sin(item.yaw)*.41f*w,h+back/2,-cos(item.yaw)*.41f*d,
                    if(side) .09f else w,back,if(side) d else .09f)
            }
        }
    }
    return hit
}

class DesignFocus {
    private var lastEye=0L
    private var lastHit=0L
    private var candidate=-1
    private var since=0L
    fun sample(s:Session,origin:Vector3,direction:Vector3,eye:Boolean) {
        val now=SystemClock.elapsedRealtime()
        if(eye) lastEye=now
        if(!eye && now-lastEye<350) return
        s.eyeActive=eye
        if(!s.design || !s.compact || s.dialog!=null || s.pick!=null || s.request.isNotEmpty()) {
            s.gaze=-1
            candidate=-1
            return
        }
        val hit=gazeHit(s.layout,s.room.floor.y,Vertex(origin.x,origin.y,origin.z),
            Vertex(direction.x,direction.y,direction.z))
        if(hit!=candidate) { candidate=hit; since=now }
        if(hit>=0 && now-since>=55) { s.gaze=hit; lastHit=now }
        if(now-lastHit>105) s.gaze=-1
    }
}

@Composable
fun Eyes(s:Session,focus:DesignFocus) {
    val activity=LocalActivity.current
    if(!s.design || !s.compact) return
    LaunchedEffect(activity,focus) {
        s.eyeAllowed=activity?.checkSelfPermission(EYE)==PackageManager.PERMISSION_GRANTED
    }
    if(!s.eyeAllowed) return
    LaunchedEffect(focus,activity) {
        val tracker=EyeTrackingProvider()
        try {
            tracker.start()
            tracker.dataFlow.collect { frame ->
                val p=frame.eyePose
                focus.sample(s,p.position,p.rotation.rotateVector(Vector3(0f,0f,-1f)),true)
            }
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) { android.util.Log.w("SweepScape","Eye tracking unavailable",e) }
        finally { s.eyeActive=false; runCatching { tracker.stop() } }
    }
}
