package com.hh.sweepscape.content

import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import com.hh.sweepscape.R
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
    val furniture=mutableMapOf<Area,Entity>()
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
        s.baseline.forEach { item ->
            val root=Entity()
            furniture[item.area]=root
            parent.addChild(root)
            val w=item.width; val h=(item.y-floor.y).coerceIn(.28f,1.4f); val d=item.depth
            val sofa=item.area==Area.SOFA
            for(side in listOf(-1,1)) for(end in listOf(-1,1))
                root.block(w*.41f*side,h*.43f,d*.39f*end,.07f,h*.86f,.07f,wood)
            root.block(0f,h-.07f,0f,w,.12f,d,wood)
            root.block(0f,h-.045f,0f,w+.01f,.02f,d+.01f,trim)
            if(!sofa) {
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
        val items=if(s.design) s.layout else s.room.furniture
        items.forEach { item -> furniture[item.area]?.place(item.x,s.room.floor.y,item.z) }
    }
    fun style() {
        val p=s.realm.colors
        fun UnlitMaterial.tint(c:Color)=setBaseColor(Color4(c.red,c.green,c.blue,1f))
        trim.tint(p.trim)
        wood.tint(p.ink)
        cloth.tint(p.horizon)
        edge.tint(androidx.compose.ui.graphics.lerp(p.ink,p.light,.41f))
        shine.tint(p.light)
        parent.enabled=s.design
    }
}

@Composable
fun HomeStage(s:Session) {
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
    var sky by remember { mutableStateOf<Entity?>(null) }
    var decor by remember { mutableStateOf<Decor?>(null) }
    var camera by remember { mutableStateOf<Entity?>(null) }
    var stains by remember { mutableStateOf<Entity?>(null) }
    var sound by remember { mutableStateOf<Entity?>(null) }
    val chime=remember { runCatching { AudioResource.load("brush","asset://brush.wav") }.getOrNull() }
    DisposableEffect(chime) { onDispose { chime?.close() } }
    val art=ImageBitmap.imageResource(R.drawable.mode_objects)
    SpatialView(attachments={
        AttachmentPanel("brand") { LobbyHeader(s) }
        AttachmentPanel("gear") { Gear(s) }
        AttachmentPanel("actions") { LobbyActions(s) }
        repeat(3) { i->AttachmentPanel("mode$i") { ModeCard(s,i,art) } }
        AttachmentPanel("dock") { Dock(s) }
        AttachmentPanel("deck") { Deck(s) }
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
        val brand=panel("brand",1.006f,.133f,652,86)
        brand.place(0f,1.94f,-1.66f)
        content.addEntity(brand)
        val gear=panel("gear",.10f,.10f,56,56)
        gear.place(0f,.91f,-1.66f)
        content.addEntity(gear)
        val actions=panel("actions",.935f,.182f,606,118)
        actions.place(0f,1.08f,-1.66f)
        content.addEntity(actions)
        repeat(3) { i->
            val card=panel("mode$i",.484f,.558f,314,362)
            card.place((i-1)*.514f,1.52f,if(i==1) -1.64f else -1.59f,0f,(1-i)*13f)
            content.addEntity(card)
        }
        val head=AnchorEntity(AnchorTarget.createCameraTarget())
        camera=head
        content.addEntity(head)
        val radar=panel("radar",.32f,.36f,232,264)
        radar.place(.74f,.54f,-1.38f)
        head.addChild(radar)
        val clock=panel("clock",.33f,.135f,240,98)
        clock.place(-.74f,.64f,-1.38f)
        head.addChild(clock)
        val dashboard=panel("deck",1.58f,1.08625f,1024,704)
        dashboard.place(0f,1.42f,-1.64f)
        content.addEntity(dashboard)
        val dock=panel("dock",.994f,.164f,644,106)
        content.addEntity(dock)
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
    // Hide the actual panel, since an empty transparent attachment can still occlude a sky texture.
    LaunchedEffect(panelsById.size,s.page,s.compact,s.dialog,s.round,s.inLobby) {
        val small=s.compact && s.dialog==null
        panelsById["deck"]?.enabled=!small && !s.inLobby
        for(id in listOf("brand","actions","gear","mode0","mode1","mode2")) panelsById[id]?.enabled=s.inLobby
        panelsById["dock"]?.apply {
            enabled=small
            place(0f,if(s.page==Page.LOBBY) .98f else 1.9f,-1.64f)
        }
        panelsById["clock"]?.enabled=s.page==Page.PLAY || s.page==Page.ORGANIZE
        panelsById["radar"]?.enabled=s.page==Page.PLAY || s.design || s.page==Page.ORGANIZE
        for(zone in zones) panelsById[zone.area.name]?.enabled=
            s.page==Page.PLAY && s.round.masks.any { it.surface.area==zone.area }
    }
    sky?.let { Panorama(s,it) }
    if(s.page==Page.ORGANIZE && s.compact) stains?.let { ReturnGuide(s,it) }
    if(s.page==Page.PLAY) stains?.let { Debris(s,it) }
    LaunchedEffect(decor,s.realm,s.design) { decor?.style() }
    LaunchedEffect(decor,s.layout,s.design) { decor?.arrange() }
    LaunchedEffect(camera) {
        while(true) {
            delay(80)
            camera?.let { head ->
                val pos=head.convertPositionTo(Vector3.ZERO,null)
                val forward=head.convertPositionTo(Vector3(0f,0f,-1f),null)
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
