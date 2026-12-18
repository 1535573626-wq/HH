package com.hh.sweepscape.content

import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import kotlinx.coroutines.delay
import kotlin.math.*

private val Entity.pose get()=components[TransformComponent::class.java]!!
private fun Entity.place(x:Float,y:Float,z:Float,pitch:Float=0f,yaw:Float=0f) {
    pose.setPosition(Vector3(x,y,z))
    pose.setEulerAngles(EulerAngles(pitch,yaw,0f))
}

private class Decor(val parent:Entity,val s:Session) {
    val furniture=mutableListOf<Entity>()
    private val scanDetails=mutableMapOf<Int,Entity>()
    val halo=Entity()
    val aqua=UnlitMaterial.create().apply { setBaseColor(Color4(.22f,1f,.88f,1f)) }
    val contour=UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
        setPolygonFillMode(PolygonFillMode.LINE)
        setCullingMode(MaterialCullingMode.NONE)
        setOpacity(.56f)
    }
    val surfaces=mutableListOf<MeshResource>()
    fun close() {
        shapes.values.forEach { it.close() }
        surfaces.forEach { it.close() }
        listOf(trim,wood,cloth,edge,shine,aqua,contour).forEach { it.close() }
    }
    val trim=UnlitMaterial.create()
    val wood=UnlitMaterial.create()
    val cloth=UnlitMaterial.create()
    val edge=UnlitMaterial.create()
    val shine=UnlitMaterial.create()
    private val shapes=mutableMapOf<Vector3,MeshResource>()

    private fun Entity.block(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,m:UnlitMaterial) {
        val size=Vector3(w,h,d)
        val mesh=shapes.getOrPut(size) { MeshResource.createBox(size,minOf(w,h,d)*.16f) }
        addChild(ModelEntity(mesh,m).apply { place(x,y,z) })
    }

    init {
        val floor=s.room.floor
        parent.addChild(halo)
        halo.enabled=false
        for(a in listOf(-1f,1f)) for(b in listOf(-1f,1f)) {
            for(y in listOf(0f,1f)) {
                halo.block(a*.42f,y,b*.5f,.17f,.014f,.018f,aqua)
                halo.block(a*.5f,y,b*.42f,.018f,.014f,.17f,aqua)
                halo.block(a*.5f,if(y==0f) .065f else .935f,b*.5f,.019f,.13f,.019f,aqua)
            }
        }
        s.baseline.forEachIndexed { number,item ->
            val root=Entity()
            furniture+=root
            parent.addChild(root)
            s.room.details[item]?.let { triangles->
                runCatching { triangleMesh(triangles,"surface_$number") }.onSuccess { mesh->
                    surfaces+=mesh
                    val outline=ModelEntity(mesh,contour)
                    outline.enabled=false
                    scanDetails[number]=outline
                    root.addChild(outline)
                }.onFailure { android.util.Log.w("SweepScape","Furniture detail unavailable",it) }
            }
            val w=item.width; val top=(item.y-floor.y).coerceIn(.28f,1.4f); val d=item.depth
            if(item.area==Area.BED) {
                root.block(0f,top*.31f,0f,w,top*.62f,d,wood)
                root.block(0f,top*.72f,0f,w,.25f*top,d,cloth)
                root.block(0f,top*.85f,d*.15f,w,.24f*top,d*.68f,edge)
                root.block(0f,top*.97f,-d*.1f,w,.012f,d*.045f,trim)
                for(sign in listOf(-1,1)) root.block(w*.235f*sign,top*.93f,-d*.34f,w*.42f,top*.15f,d*.22f,cloth)
                return@forEachIndexed
            }
            if(item.area==Area.CABINET) {
                root.block(0f,top*.5f,0f,w,top,d,wood)
                for(sign in listOf(-1,1)) {
                    root.block(w*.245f*sign,top*.5f,d*.5f,w*.468f,top*.96f,.018f,edge)
                    root.block(w*.07f*sign,top*.6f,d*.5f+.015f,.018f,top*.14f,.024f,shine)
                }
                root.block(0f,.045f,d*.5f,w*.9f,.012f,.024f,trim)
                return@forEachIndexed
            }
            if(item.area==Area.PLANT) {
                root.block(0f,top*.17f,0f,w*.55f,top*.34f,d*.55f,wood)
                root.block(0f,top*.32f,0f,w*.6f,top*.07f,d*.6f,trim)
                root.block(0f,top*.56f,0f,.028f,top*.5f,.028f,wood)
                for(j in 0..6) {
                    val a=j*2.4f
                    val leaf=Vector3(w*.28f,top*.2f,d*.29f)
                    val shape=shapes.getOrPut(leaf) { MeshResource.createBox(leaf,minOf(leaf.x,leaf.y,leaf.z)*.45f) }
                    root.addChild(ModelEntity(shape,if(j%2==0) cloth else edge).apply {
                        place(w*.24f*sin(a),top*(.5f+j*.064f),d*.24f*cos(a),-28f,j*137.5f)
                    })
                }
                return@forEachIndexed
            }
            val chair=item.area==Area.CHAIR
            val h=if(chair) min(.46f,top*.65f) else top
            val sofa=item.area==Area.SOFA
            for(side in listOf(-1,1)) for(end in listOf(-1,1))
                root.block(w*.41f*side,h*.43f,d*.39f*end,.07f,h*.86f,.07f,wood)
            root.block(0f,h-.07f,0f,w,.12f,d,wood)
            root.block(0f,h-.045f,0f,w+.01f,.02f,d+.01f,trim)
            if(chair) {
                root.block(0f,h+.01f,0f,w,.09f,d,cloth)
                val back=(top-h).coerceIn(.22f,.58f)
                root.block(0f,h+back*.5f,-d*.41f,w,back,.08f,edge)
                root.block(0f,h+back-.055f,-d*.41f,w+.008f,.022f,.085f,shine)
            } else if(!sofa) {
                root.block(0f,h-.012f,0f,w-.03f,.021f,d-.03f,edge)
                for(i in listOf(-1,1)) root.block(0f,h-.001f,i*d*.42f,w-.1f,.004f,.009f,shine)
            }
            if(sofa) {
                root.block(0f,h*.57f,0f,w,.55f*h,d,cloth)
                root.block(0f,h+.13f,-d*.43f,w,.54f,.14f,wood)
                for(i in -1..1) {
                    root.block(i*w*.29f,h+.16f,-d*.34f,w*.28f,.39f,.16f,edge)
                    root.block(i*w*.29f,h+.16f,-d*.34f+.08f,.025f,.025f,.01f,trim)
                    root.block(i*w*.29f,h-.046f,.02f,w*.28f,.09f,d*.75f,cloth)
                }
                for(i in listOf(-1,1)) root.block(i*w*.46f,h+.02f,0f,w*.08f,.28f,d,wood)
            }
        }
    }
    fun arrange() {
        val target=s.layout.getOrNull(s.gaze)
        val focus=s.pick?.index ?: if(s.compact) s.gaze else s.selected
        scanDetails.forEach { (index,entity)->entity.enabled=index==focus }
        halo.enabled=s.compact && s.pick==null && target!=null
        if(target!=null && halo.enabled) {
            val h=(target.y-s.room.floor.y).coerceIn(.28f,1.4f)
            val extra=when(target.area) { Area.SOFA -> .42f; Area.CHAIR -> .1f; else -> .04f }
            halo.pose.setScaleVector(Vector3(target.width+.08f,h+extra,target.depth+.08f))
            halo.place(target.x,s.room.floor.y+.024f,target.z)
        }
        s.layout.forEachIndexed { i,item ->
            val held=s.pick?.takeIf { it.index==i }
            val p=held?.landing(item) ?: item
            val k=if(held==null) 1f else .5f
            furniture[i].pose.setScaleVector(Vector3(k,k,k))
            furniture[i].place(p.x,s.room.floor.y+if(held==null) 0f else .62f,p.z,0f,p.yaw*180/PI.toFloat())
        }
    }
    fun style() {
        val p=s.realm.colors
        fun UnlitMaterial.tint(c:Color)=setBaseColor(Color4(c.red,c.green,c.blue,1f))
        contour.tint(p.light)
        trim.tint(p.trim)
        wood.tint(p.ink)
        cloth.tint(p.horizon)
        edge.tint(androidx.compose.ui.graphics.lerp(p.ink,p.light,.41f))
        shine.tint(p.light)
        parent.enabled=s.design
    }
}

@Composable
fun HomeStage(s:Session,full:Boolean=false) {
    StageControls(s,full)
    if(full!=s.design) return
    val activity=LocalActivity.current
    DisposableEffect(activity) {
        val dispatcher=activity?.onBackInvokedDispatcher
        val back=OnBackInvokedCallback { s.back() }
        dispatcher?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY,back)
        onDispose { dispatcher?.unregisterOnBackInvokedCallback(back) }
    }
    LaunchedEffect(s) {
        while(true) {
            s.today=java.time.LocalDate.now()
            if(s.dialog==Dialog.HOLIDAY && Festival.on(s.today)==null) s.dialog=null
            delay(10000)
        }
    }
    Tracking(s)
    Demo(s)
    key(s.room) { RoomScene(s) }
}

@Composable
private fun RoomScene(s:Session) {
    val perDp=LocalPhysicalLengthConverter.current.dpToLength(100.dp,LengthUnit.Meters)/100f
    val room=s.room
    val zones=remember { room.surfaces.filter { it.area.cleanable } }
    val panelsById=remember { mutableStateMapOf<String,Entity>() }
    val focus=remember { DesignFocus() }
    Eyes(s,focus)
    var sky by remember { mutableStateOf<Entity?>(null) }
    var decor by remember { mutableStateOf<Decor?>(null) }
    var camera by remember { mutableStateOf<Entity?>(null) }
    var stains by remember { mutableStateOf<Entity?>(null) }
    var sound by remember { mutableStateOf<Entity?>(null) }
    val chime=remember { runCatching { AudioResource.load("brush","asset://brush.wav") }.getOrNull() }
    DisposableEffect(chime) { onDispose { chime?.close() } }
    SpatialView(attachments={
        AttachmentPanel("reopen") { Reopen(s) }
        AttachmentPanel("radar") { Radar(s) }
        AttachmentPanel("clock") { Timer(s) }
        zones.forEach { zone ->
            AttachmentPanel(zone.area.name) { Field(s,zone.area,Modifier.size(760.dp)) }
        }
    }) { content,panels ->
        fun panel(id:String,w:Float,h:Float,dpW:Int,dpH:Int):Entity {
            val entity=checkNotNull(panels.entity(id))
            entity.pose.setScaleVector(Vector3(w/(dpW*perDp),h/(dpH*perDp),1f))
            panelsById[id]=entity
            return entity
        }
        val head=AnchorEntity(AnchorTarget.createCameraTarget())
        camera=head
        content.addEntity(head)
        val radar=panel("radar",.254f,.289f,232,264)
        // Keep both corners within the binocular overlap, including the cropped cast view.
        radar.place(.448f,.316f,-1.5f)
        head.addChild(radar)
        val clock=panel("clock",.25f,.102f,240,98)
        clock.place(-.414f,.375f,-1.5f)
        head.addChild(clock)
        val reopen=panel("reopen",.32f,.1152f,200,72)
        reopen.place(0f,-.36f,-1.4f)
        head.addChild(reopen)
        val root=Entity()
        content.addEntity(root)
        decor=Decor(root,s)
        val debris=Entity()
        content.addEntity(debris)
        stains=debris
        val speaker=Entity()
        speaker.components[ObjectAudioComponent::class.java]=ObjectAudioComponent()
        content.addEntity(speaker)
        sound=speaker
        val backdrop=Entity()
        content.addEntity(backdrop)
        sky=backdrop
        zones.forEach { zone ->
            val layer=panel(zone.area.name,zone.width,zone.depth,760,760)
            if(zone.area.upright) layer.place(zone.x+.018f*sin(zone.yaw),zone.y,zone.z+.018f*cos(zone.yaw),0f,zone.yaw*180f/PI.toFloat())
            else layer.place(zone.x,zone.y+.014f,zone.z,-90f)
            content.addEntity(layer)
        }
    }
    LaunchedEffect(panelsById.size,s.page,s.round,s.visibleWindow,s.compact,s.dialog) {
        val hud=(s.compact && s.dialog==null) || s.visibleWindow.isEmpty()
        panelsById["reopen"]?.enabled=s.visibleWindow.isEmpty()
        panelsById["clock"]?.enabled=hud && (s.page==Page.PLAY || s.page==Page.ORGANIZE)
        panelsById["radar"]?.enabled=hud && (s.page==Page.PLAY || s.design || s.page==Page.ORGANIZE)
        for(zone in zones) panelsById[zone.area.name]?.enabled=
            s.page==Page.PLAY && s.round.masks.any { it.surface.area==zone.area }
    }
    sky?.let { EnvironmentModel(s,it); RoomPreview(s,it) }
    stains?.let { Gauntlets(s,it); ScanView(s,it); if(s.design) Landing(s,it) }
    if(s.page==Page.ORGANIZE && s.compact) stains?.let { ReturnGuide(s,it) }
    if(s.page==Page.PLAY) stains?.let { Debris(s,it) }
    DisposableEffect(decor) { val owned=decor; onDispose { owned?.close() } }
    LaunchedEffect(decor,s.realm,s.design) { decor?.style() }
    LaunchedEffect(decor,s.layout,s.design,s.pick,s.gaze,s.compact,s.selected) { decor?.arrange() }
    LaunchedEffect(camera) {
        while(true) {
            delay(if(s.design || s.gripStage==GripStage.AIM) 32 else 80)
            camera?.let { head ->
                val pos=head.convertPositionTo(Vector3.ZERO,null)
                val forward=head.convertPositionTo(Vector3(0f,0f,-1f),null)
                if(s.design) focus.sample(s,pos,forward-pos,false)
                if(s.gripStage==GripStage.AIM) {
                    val f=s.room.floor
                    s.focus=f.ray(pos,forward-pos)?.let { f.world(it.x,it.z) }
                    s.focusTime=android.os.SystemClock.elapsedRealtime()
                }
                s.user=Point(pos.x,pos.z)
                s.heading=atan2(forward.x-pos.x,pos.z-forward.z)*180f/PI.toFloat()
            }
        }
    }
    LaunchedEffect(s.lastSound) {
        if(s.lastSound==0L || chime==null) return@LaunchedEffect
        val zone=s.mask.surface
        val p=s.cursor ?: Point(.5f,.5f)
        val at=zone.world(p.x,p.z)
        sound?.apply {
            place(at.x,zone.y+.13f,at.z)
            val player=playAudio(chime)
            try { delay(240) } finally { player.close() }
        }
    }
}
