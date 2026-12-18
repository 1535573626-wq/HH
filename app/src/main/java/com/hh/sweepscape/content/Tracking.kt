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
import com.pico.spatial.tracking.hand.HandPose
import com.pico.spatial.tracking.hand.HandJoint.Index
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
        session.scanFloor=null
        session.finishRequested=false
        session.scanTicks=0
        val samples=ArrayDeque<List<MeshAnchor>>()
        for(t in 0 until session.scanDuration*4) {
            if(session.finishRequested && t>=32 && session.scanFloor!=null) break
            session.scanTicks=t
            if(t%2==0) session.scanMeshes=synchronized(meshes) { meshes.values.toList() }
            if(t%4==2) {
                val updates=synchronized(planes) { planes.values.toList() }
                val current=if(t%12==6 && session.scanFloor==null) {
                    try { withTimeoutOrNull(320) { PlaneTrackingManager.loadAllAnchors().toList() }.orEmpty() }
                    catch(e:CancellationException) { throw e }
                    catch(e:Exception) { emptyList() }
                } else emptyList()
                val patches=(updates+current).distinctBy { it.anchorUUID }
                    .filter { it.semantics==SemanticLabelType.FLOOR }.mapNotNull { it.surface() }
                if(patches.isNotEmpty()) session.scanFloor=capturedFloor(patches)
            }
            if(t%10==8 && session.scanFloor!=null) {
                samples.addLast(session.scanMeshes)
                if(samples.size>5) samples.removeFirst()
            }
            session.message=when {
                t<16 -> "先低头看脚边和远处的地面"
                t<32 || session.scanFloor==null -> "沿墙脚缓慢环视，先补齐房间轮廓"
                t<72 -> "轮廓已建立，接着看向桌椅的侧面与椅背"
                else -> "扫过遮挡处、门窗和墙角，补齐缺口"
            }
            delay(250)
        }
        session.message="正在合并地面与家具"
        session.scanTicks=session.scanDuration*4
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
        val floor=checkNotNull(capturedFloor(measured))
        session.scanFloor=floor
        val loaded=if(meshEvents!=null) try {
            withTimeoutOrNull(1300) { MeshTrackingManager.loadAllAnchors().toList() }.orEmpty()
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) { emptyList() } else emptyList()
        val anchors=(loaded+synchronized(meshes) { meshes.values.toList() }).distinctBy { it.anchorUUID }
        val fragments=mutableMapOf<Area,MutableList<Vertex>>()
        val (extra,shell)=withContext(Dispatchers.Default) {
            val points=mutableMapOf<Area,MutableList<Vertex>>()
            val faces=mutableListOf<Facet>()
            val counts=mutableMapOf<SemanticLabelType,Int>()
            for(mesh in anchors) {
                val rotation=mesh.transform.rotation.toQuat()
                val vertices=mesh.vertices
                val semantics=mesh.semantics
                val transformed=vertices.map { v->
                    val pos=mesh.transform.position+rotation.rotateVector(v)
                    Vertex(pos.x,pos.y,pos.z)
                }
                val indices=mesh.indices
                for(i in 0..indices.size-3 step 3) {
                    val a=indices[i]; val b=indices[i+1]; val c=indices[i+2]
                    val label=semantics.getOrNull(a) ?: continue
                    if(label!=semantics.getOrNull(b) || label!=semantics.getOrNull(c)) continue
                    val piece=when(label) {
                        SemanticLabelType.CHAIR -> Area.CHAIR
                        SemanticLabelType.TABLE -> Area.TABLE
                        SemanticLabelType.SOFA -> Area.SOFA
                        SemanticLabelType.CABINET -> Area.CABINET
                        SemanticLabelType.BED -> Area.BED
                        SemanticLabelType.PLANT -> Area.PLANT
                        else -> null
                    }
                    if(piece!=null) {
                        if(a in transformed.indices && b in transformed.indices && c in transformed.indices) {
                            val dst=fragments.getOrPut(piece) { ArrayList() }
                            if(dst.size<60000) { dst.add(transformed[a]); dst.add(transformed[b]); dst.add(transformed[c]) }
                        }
                        continue
                    }
                    val part=when(label) {
                        SemanticLabelType.FLOOR -> ShellPart.FLOOR
                        SemanticLabelType.WALL -> ShellPart.WALL
                        SemanticLabelType.CEILING -> ShellPart.CEILING
                        SemanticLabelType.COLUMN,SemanticLabelType.BEAM -> ShellPart.FRAME
                        else -> continue
                    }
                    if(a in transformed.indices && b in transformed.indices && c in transformed.indices && faces.size<32000)
                        faces.add(Facet(transformed[a],transformed[b],transformed[c],part))
                }
                for((i,semantic) in semantics.withIndex()) {
                    counts[semantic]=(counts[semantic] ?: 0)+1
                    val area=when(semantic) {
                        SemanticLabelType.SOFA -> Area.SOFA
                        SemanticLabelType.TABLE -> Area.TABLE
                        SemanticLabelType.CHAIR -> Area.CHAIR
                        SemanticLabelType.CABINET -> Area.CABINET
                        SemanticLabelType.BED -> Area.BED
                        SemanticLabelType.PLANT -> Area.PLANT
                        else -> continue
                    }
                    val v=transformed.getOrNull(i) ?: continue
                    points.getOrPut(area) { mutableListOf() }.add(v)
                }
            }
            // Supplement sparse chair backs with repeated observations, never
            // with a single fleeting label or a sample from another scan.
            val votes=mutableMapOf<Triple<Int,Int,Int>,Pair<Int,Vertex>>()
            for(frame in samples) {
                val seen=mutableSetOf<Triple<Int,Int,Int>>()
                for(mesh in frame) {
                    val rotation=mesh.transform.rotation.toQuat()
                    val vertices=mesh.vertices
                    for((i,label) in mesh.semantics.withIndex()) {
                        if(label!=SemanticLabelType.CHAIR) continue
                        val v=mesh.transform.position+rotation.rotateVector(vertices.getOrNull(i) ?: continue)
                        val key=Triple((v.x*20).roundToInt(),(v.y*20).roundToInt(),(v.z*20).roundToInt())
                        if(seen.add(key)) votes[key]=((votes[key]?.first ?: 0)+1) to Vertex(v.x,v.y,v.z)
                    }
                }
            }
            val seats=points.getOrPut(Area.CHAIR) { mutableListOf() }
            val present=seats.mapTo(mutableSetOf()) { Triple((it.x*20).roundToInt(),(it.y*20).roundToInt(),(it.z*20).roundToInt()) }
            for((cell,counted) in votes) if(counted.first>=2 && cell !in present) seats.add(counted.second)
            android.util.Log.i("SweepScape","Scan labels: $counts, vertices=${anchors.sumOf { it.vertices.size }}")
            points.flatMap { (area,vertices)-> clustersFromMesh(area,vertices,floor) } to RoomShell.build(faces)
        }
        android.util.Log.i("SweepScape","Scan: ${anchors.size} meshes, ${extra.size} mesh objects, ${surfaces.size} planes")
        val candidates=extra.filter { it.area==Area.CHAIR }+
            measured.filter { it.area.movable && (it.area!=Area.CHAIR || max(it.width,it.depth)<1.25f) }
                .sortedByDescending { it.width*it.depth }+extra.filterNot { it.area==Area.CHAIR }
        val mapFloor=checkNotNull(capturedFloor(measured,candidates))
        val objects=mutableListOf<Surface>()
        for(item in candidates) {
            val point=Point(item.x,item.z)
            // Furniture often hides the floor directly underneath its centre.
            if(!mapFloor.contains(point)) continue
            if(objects.none { it.area==item.area && (it.contains(point,.06f) || item.contains(Point(it.x,it.z),.06f)) })
                objects+=item
        }
        val primary=objects.groupBy { it.area }.map { (_,items)->items.maxBy { it.width*it.depth } }
        android.util.Log.i("SweepScape","Scan planes: ${measured.groupingBy { it.area }.eachCount()}, furniture=${objects.groupingBy { it.area }.eachCount()}")
        android.util.Log.i("SweepScape","Room shell: ${shell?.faces?.size ?: 0} triangles")
        val detail=withContext(Dispatchers.Default) { capturedDetails(objects,fragments,floor.y) }
        return Room((surfaces.filterNot { it.area.movable || it.area==Area.FLOOR }+mapFloor+primary).sortedBy { it.area.ordinal },false,objects,shell,floor,detail)
    } finally {
        session.scanFloor=null
        session.scanMeshes=emptyList()
        meshEvents?.cancel()
        if(meshEvents!=null) runCatching { MeshTrackingManager.stop() }
        subscription.cancel()
        PlaneTrackingManager.stop()
    }
}

private fun HandPose.gripPose():Palm? {
    if(handJoints.size<26) return null
    val palm=this[Index.PALM].position
    fun distance(index:Index):Float {
        val v=this[index].position-palm
        return sqrt(v.x*v.x+v.y*v.y+v.z*v.z)
    }
    val limit=(distance(Index.WRIST)*1.65f).coerceIn(.068f,.1f)
    return Palm(palm.x,palm.y,palm.z,distance(Index.MIDDLE_TIP)<limit || distance(Index.RING_TIP)<limit)
}

fun Surface.ray(origin: Vector3, dir: Vector3): Point? {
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
    TrackedHead(session)
    LaunchedEffect(session.hero.id,session.page==Page.ROLES) {
        if(session.page!=Page.ROLES && session.hero.id>=0 &&
            activity?.checkSelfPermission(HAND)==PackageManager.PERMISSION_GRANTED) session.tracked=true
    }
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
            else if(permission==CAMERA) {
                session.message="保持工具居中，正在本机识别…"
                val device=withTimeoutOrNull(7500) { classifyImplement(activity) }
                if(session.request!=CAMERA) return@LaunchedEffect
                if(device==null) session.message="未能可靠辨认，请手选工具"
                else {
                    session.chooseImplement(device)
                    session.message="识别为${device.title}，请核对后开始"
                }
            }
            else if(permission==EYE) session.eyeAllowed=true
            else if(permission==HAND) {
                session.tracked=true
                session.message="左手捏合右拉换景  ·  右手捏合清扫或试摆"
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
            session.message=if(permission==CAMERA) "本机分类暂不可用，请手选工具" else "空间数据不可用  ·  已保留原房间"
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
        val listener=ControllerTrackingProvider.ControllerActionListener {
            grip.set(it.right.gripPressed)
            back.set(it.right.bButtonPressed)
        }
        try {
            provider.addControllerActionListener(listener)
            provider.start()
            var down=false
            var last=0L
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
                if(!session.useTracker && !session.cloth && pose!=null && grip.get() && session.playing && !session.preview && !session.holding) {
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
    if(session.pick!=null) LaunchedEffect(session) {
        while(session.pick!=null) {
            delay(90)
            if(SystemClock.elapsedRealtime()-session.heldFrameTime>190) session.drop(false)
        }
    }
    if(session.tracked) LaunchedEffect(session) {
        val hands=HandTrackingProvider()
        try {
            hands.start()
            var start: Float?=null
            var swipeBegin=0L
            var switched=false
            var pickupReady=false
            var from=Vector3.ZERO
            var reach=1f
            var turnReady=false
            var lastValid=0L
            var brushing=false
            var armed=false
            var lastSample=0L
            hands.dataFlow.collect { data ->
                session.hands.sample(data.left,data.right)
                val left=data.leftPinch
                if(session.holding) {
                    if(session.coverage !in 1..50) { session.lift(); return@collect }
                    brushing=false
                    armed=false
                    val palm=if(session.rightGrip) data.right else data.left
                    val free=if(session.rightGrip) left else data.rightPinch
                    session.gripFrame(palm?.gripPose(),free?.takeIf { it.isReady }?.pinchValue,
                        SystemClock.elapsedRealtime())
                    return@collect
                }
                if(left==null || !left.isReady || left.pinchValue<.55f || session.design || !session.themeSwipe) {
                    start=null; switched=false
                } else if(left.pinchValue>.82f && !switched) {
                    val x=left.pinchPose.position.x
                    val stamp=SystemClock.elapsedRealtime()
                    if(start==null) { start=x; swipeBegin=stamp }
                    val duration=stamp-swipeBegin
                    if(duration>950) switched=true
                    else if(duration>=100 && x-start!!>.12f) { session.nextTheme(); switched=true }
                }
                val right=data.rightPinch
                val aim=data.rightAim
                val now=SystemClock.elapsedRealtime()
                session.handReady=aim?.isReady==true
                if(session.cloth && session.playing && session.compact && session.coverage in 1..50) {
                    val palm=data.right?.gripPose()?.takeIf { !it.bent }
                    val uv=session.clothFilter.sample(session.mask.surface,palm?.let { Vertex(it.x,it.y,it.z) },now)
                    if(uv==null) session.lift() else session.sweep(uv,physical=true)
                    return@collect
                }
                if(!session.cloth && !session.useTracker && session.playing && session.coverage in 1..50 && session.compact && session.tool==null && !session.preview) {
                    val ray=aim?.takeIf { it.isReady }?.aimPose
                    val uv=ray?.let { session.mask.surface.ray(it.position,it.rotation.rotateVector(Vector3(0f,0f,-1f))) }
                    if(right==null || !right.isReady || uv==null || now-lastSample>200) {
                        if(brushing) session.lift()
                        armed=false
                        brushing=false
                    }
                    lastSample=now
                    session.handAim=uv
                    if(right!=null && right.isReady && uv!=null) {
                        if(right.pinchValue<.5f) {
                            if(brushing) session.lift()
                            brushing=false
                            armed=true
                        } else if(armed && (brushing || right.pinchValue>.82f)) {
                            if(!brushing) session.lift()
                            brushing=true
                            session.sweep(uv)
                        }
                    }
                } else {
                    if(brushing) session.lift()
                    brushing=false
                    armed=false
                    session.handAim=null
                }
                if(!session.design || !session.compact ||
                    session.request.isNotEmpty() || session.dialog!=null) {
                    pickupReady=false
                    session.drop(false)
                    return@collect
                }
                if(now-lastValid>160) {
                    session.drop(false)
                    pickupReady=false
                }
                if(right==null || !right.isReady) return@collect
                session.heldFrameTime=now
                lastValid=now
                if(right.pinchValue<.48f) {
                    session.drop(true)
                    pickupReady=true
                    return@collect
                }
                val hand=right.pinchPose.position
                if(session.pick==null) {
                    if(!pickupReady || right.pinchValue<.8f) return@collect
                    pickupReady=false
                    // Lock the highlighted object on this pinch edge. Looking elsewhere cannot retarget it.
                    val index=session.gaze
                    val item=session.layout.getOrNull(index) ?: return@collect
                    from=hand
                    reach=(session.user.distance(Point(item.x,item.z))*1.6f).coerceIn(1.8f,6f)
                    turnReady=false
                    session.preview(index,Point(item.x,item.z))
                }
                val held=session.pick ?: return@collect
                if(left!=null && left.isReady && left.pinchValue<.45f) turnReady=true
                val turn=turnReady && left!=null && left.isReady && left.pinchValue>.82f
                if(turn) turnReady=false
                val item=session.layout[held.index]
                val delta=hand-from
                val p=Point(item.x+delta.x*reach,item.z+delta.z*reach)
                if(p.distance(Point(held.x,held.z))>.012f || turn) session.preview(held.index,p,turn)
            }
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            android.util.Log.w("SweepScape","Hand tracking unavailable",e)
            session.tracked=false
            session.message="手势追踪不可用，可以展开地图拖动清扫"
        } finally {
            session.hands.sample(null,null)
            session.handReady=false
            session.drop(false)
            session.lift()
            runCatching { hands.stop() }
        }
    }
}
