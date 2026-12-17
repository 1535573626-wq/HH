package com.hh.sweepscape.content

import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.*
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.plane.*
import com.pico.spatial.sense.mesh.MeshAnchor
import com.pico.spatial.sense.mesh.MeshTrackingManager
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.tracking.controller.ControllerTrackingProvider
import com.pico.spatial.tracking.hand.HandTrackingProvider
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

const val SPACE = "com.picovr.permission.SPATIAL_DATA"
const val HAND = "com.picovr.permission.HAND_TRACKING"

private fun PlaneAnchor.surface(): Surface? {
    val kind=Area.entries.firstOrNull { it.name==semantics.name } ?: return null
    if(kind.upright != (planeOrientation==PlaneOrientation.VERTICAL)) return null
    if(!kind.upright && planeOrientation!=PlaneOrientation.HORIZONTAL_UPWARD) return null
    val rotation=transform.rotation.toQuat()
    val pts=vertices.map { transform.position+rotation.rotateVector(it) }
    if(pts.size<3) return null
    val x=(pts.minOf { it.x }+pts.maxOf { it.x })/2
    val z=(pts.minOf { it.z }+pts.maxOf { it.z })/2
    val y=(pts.maxOf { it.y }+pts.minOf { it.y })/2
    val edge=if(kind.upright) pts.maxBy { hypot(it.x-x,it.z-z) } else null
    var yaw=if(edge!=null) atan2(z-edge.z,edge.x-x) else 0f
    if(kind.upright && x*sin(yaw)+z*cos(yaw)>0f) yaw+=PI.toFloat()
    val w=2*pts.maxOf { abs((it.x-x)*cos(yaw)-(it.z-z)*sin(yaw)) }
    val d=2*pts.maxOf { if(kind.upright) abs(it.y-y) else abs(it.z-z) }
    if(w !in .25f..18f || d !in .25f..18f) return null
    val tris=if(kind==Area.FLOOR) indices.map { i -> val p=pts.getOrNull(i) ?: return null; Point(p.x,p.z) } else emptyList()
    return Surface(kind,x,y,z,w,d,yaw,tris)
}

private suspend fun scan(session: Session): Room? {
    val planes=mutableMapOf<String,PlaneAnchor>()
    val subscription=PlaneTrackingManager.subscribeAnchorUpdate { update ->
        synchronized(planes) {
            val key=update.anchor.anchorUUID.toString()
            if(update.event==AnchorUpdate.Event.REMOVED) planes.remove(key) else planes[key]=update.anchor
        }
    }
    val meshes=mutableMapOf<String,MeshAnchor>()
    val meshEvents=runCatching {
        MeshTrackingManager.subscribeAnchorUpdate { update ->
            synchronized(meshes) {
                val id=update.anchor.anchorUUID.toString()
                if(update.event==AnchorUpdate.Event.REMOVED) meshes.remove(id) else meshes[id]=update.anchor
            }
        }
    }.getOrNull()
    try {
        PlaneTrackingManager.start()
        if(meshEvents!=null) runCatching { MeshTrackingManager.start() }
        for(t in 7 downTo 1) {
            session.message="请环顾四周，保持原地  ·  正在识别平面  $t s"
            delay(1000)
        }
        val snapshot=withTimeoutOrNull(2000) { PlaneTrackingManager.loadAllAnchors().toList() }.orEmpty()
        val all=(snapshot+synchronized(planes) { planes.values.toList() }).distinctBy { it.anchorUUID }
        val measured=all.mapNotNull { it.surface() }
        val surfaces=measured.groupBy { it.area }
            .map { (_,list)-> list.maxBy { it.width*it.depth } }.sortedBy { it.area.ordinal }
        if(surfaces.none { it.area==Area.FLOOR }) {
            session.message=if(session.simulatedDevice) "未找到地面，请在模拟器选择日间客厅后重试"
                else "未找到地面  ·  请检查权限及空间扫描，已保留原房间"
            return null
        }
        val floor=surfaces.first { it.area==Area.FLOOR }
        val anchors=synchronized(meshes) { meshes.values.toList() }
        val extra=withContext(Dispatchers.Default) {
            val points=mutableMapOf<Area,MutableList<Vertex>>()
            for(mesh in anchors) {
                val rotation=mesh.transform.rotation.toQuat()
                val vertices=mesh.vertices
                for((i,semantic) in mesh.semantics.withIndex()) {
                    val area=when(semantic) {
                        SemanticLabelType.SOFA -> Area.SOFA
                        SemanticLabelType.TABLE -> Area.TABLE
                        SemanticLabelType.CHAIR -> Area.CHAIR
                        SemanticLabelType.CABINET -> Area.CABINET
                        SemanticLabelType.BED -> Area.BED
                        SemanticLabelType.PLANT -> Area.PLANT
                        else -> continue
                    }
                    val v=vertices.getOrNull(i) ?: continue
                    val pos=mesh.transform.position+rotation.rotateVector(v)
                    points.getOrPut(area) { mutableListOf() }.add(Vertex(pos.x,pos.y,pos.z))
                }
            }
            points.flatMap { (area,vertices)-> clustersFromMesh(area,vertices,floor) }
        }
        android.util.Log.i("SweepScape","Scan: ${anchors.size} meshes, ${extra.size} mesh objects, ${surfaces.size} planes")
        val objects=mutableListOf<Surface>()
        for(item in measured.filter { it.area.movable }.sortedByDescending { it.width*it.depth } + extra) {
            val point=Point(item.x,item.z)
            // Furniture often hides the floor directly underneath its centre.
            if(!floor.contains(point)) continue
            if(objects.none { it.area==item.area && (it.contains(point,.06f) || item.contains(Point(it.x,it.z),.06f)) })
                objects+=item
        }
        val primary=objects.groupBy { it.area }.map { (_,items)->items.maxBy { it.width*it.depth } }
        return Room((surfaces.filterNot { it.area.movable }+primary).sortedBy { it.area.ordinal },false,objects)
    } finally {
        meshEvents?.cancel()
        if(meshEvents!=null) runCatching { MeshTrackingManager.stop() }
        subscription.cancel()
        PlaneTrackingManager.stop()
    }
}

private fun Surface.ray(origin: Vector3, dir: Vector3): Point? {
    val normal=if(area.upright) Vector3(sin(yaw),0f,cos(yaw)) else Vector3(0f,1f,0f)
    val dot=dir.x*normal.x+dir.y*normal.y+dir.z*normal.z
    if(abs(dot)<.08f) return null
    val t=((x-origin.x)*normal.x+(y-origin.y)*normal.y+(z-origin.z)*normal.z)/dot
    if(t !in .05f..7f) return null
    val p=origin+dir*t
    return uv(p.x,p.y,p.z).takeIf { it.x in 0f..1f && it.z in 0f..1f }
}

@Composable
fun Tracking(session: Session) {
    val activity=LocalActivity.current
    val permission=session.request
    LaunchedEffect(permission) {
        if(permission.isEmpty()) return@LaunchedEffect
        try {
            checkNotNull(activity)
            fun granted()=activity.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
            if(!granted()) {
                activity.requestPermissions(arrayOf(permission),704)
                withTimeoutOrNull(45000) { while(!granted()) delay(250) }
            }
            if(session.request!=permission) return@LaunchedEffect
            if(!granted()) session.message="请在系统设置中允许访问，再重试"
            else if(permission==HAND) {
                session.tracked=true
                session.message="左手捏合向右拉动换景  ·  右手捏合试摆"
            } else {
                session.preview=false
                session.lift()
                session.scanFailed=false
                session.scanning=true
                val result=scan(session)
                if(result!=null && session.request==permission) {
                    session.scanning=false
                    session.request=""
                    session.scanned(result)
                }
            }
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            android.util.Log.w("SweepScape","Spatial request",e)
            session.message="空间数据不可用  ·  已保留原房间"
        } finally {
            if(session.request==permission) {
                if(permission==SPACE && session.page==Page.SCAN) session.scanFailed=true
                session.scanning=false
                session.request=""
            }
        }
    }
    LaunchedEffect(session) {
        val provider=ControllerTrackingProvider()
        val grip=AtomicBoolean()
        val back=AtomicBoolean()
        val stick=java.util.concurrent.atomic.AtomicInteger()
        val listener=ControllerTrackingProvider.ControllerActionListener {
            grip.set(it.right.gripPressed)
            back.set(it.right.bButtonPressed)
            stick.set((it.right.thumbstickValue.x*100).toInt())
        }
        try {
            provider.addControllerActionListener(listener)
            provider.start()
            var down=false
            var last=0L
            var adjusted=0L
            var backWasDown=false
            provider.dataFlow.collect { frame ->
                val pose=frame.right
                session.controller=pose!=null
                val now=SystemClock.elapsedRealtime()
                if(now-last<22) return@collect
                last=now
                val pressed=back.get()
                if(pressed && !backWasDown) session.back()
                backWasDown=pressed
                val sample=pose?.let {
                    val p=it.position
                    val dir=it.rotation.rotateVector(Vector3(0f,0f,-1f))
                    ToolPose(p.x,p.y-session.room.floor.y,p.z,dir.x,dir.z)
                }
                session.latest=sample
                session.poseTime=now
                val axis=stick.get()
                if(session.canPreview && session.dialog==null && abs(axis)>60 && now-adjusted>100) {
                    session.turn(session.coverage+if(axis>0) 5 else -5)
                    adjusted=now
                }
                if(pose!=null && grip.get() && session.playing && !session.preview) {
                    val s=session.mask.surface
                    val p=pose.position
                    val tool=session.tool
                    val uv=if(tool!=null && sample!=null) tool.contact(sample,s)
                    else s.ray(p,pose.rotation.rotateVector(Vector3(0f,0f,-1f)))
                    if(uv!=null) { session.sweep(uv,true); down=true }
                    else session.lift()
                } else if(down) { session.lift(); down=false }
            }
        } finally {
            provider.removeControllerActionListener(listener)
            provider.stop()
        }
    }
    if(session.tracked) LaunchedEffect(session) {
        val hands=HandTrackingProvider()
        try {
            hands.start()
            var start: Float?=null
            var switched=false
            var held=false
            hands.dataFlow.collect { data ->
                val left=data.leftPinch
                if(left==null || !left.isReady || left.pinchValue<.55f) { start=null; switched=false }
                else if(left.pinchValue>.82f && !switched) {
                    val x=left.pinchPose.position.x
                    if(start==null) start=x
                    if(x-start!!>.12f) { session.nextTheme(); switched=true }
                }
                val right=data.rightPinch
                val aim=data.rightAim
                if(!session.design || right==null || !right.isReady || right.pinchValue<.55f) held=false
                else if(aim!=null && aim.isReady && right.pinchValue>.8f) {
                    val ray=aim.aimPose
                    val f=session.room.floor
                    val p=f.ray(ray.position,ray.rotation.rotateVector(Vector3(0f,0f,-1f))) ?: return@collect
                    if(!held) {
                        val index=session.layout.indexOfFirst { it.contains(f.world(p.x,p.z),.12f) }
                        if(index>=0) { session.selected=index; held=true }
                    }
                    if(held) session.move(p.x,p.z)
                }
            }
        } finally { hands.stop() }
    }
}
