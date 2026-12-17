package com.hh.sweepscape.content

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    val canopy=Entity()
    val furniture=mutableMapOf<Area,Entity>()
    val trim=UnlitMaterial.create()
    val wood=UnlitMaterial.create()
    val cloth=UnlitMaterial.create()
    val edge=UnlitMaterial.create()
    val shine=UnlitMaterial.create()
    private val shapes=mutableMapOf<Vector3,MeshResource>()
    val motes=mutableListOf<Pair<Entity,Vector3>>()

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
        parent.addChild(canopy)
        val orb=MeshResource.createSphere(.017f)
        for(i in 0..35) {
            val pos=Vector3(floor.x+((i*73%51)-25)*floor.width/54,
                floor.y+2.18f+(i*7%10)*.081f,floor.z+((i*13%33)-16)*floor.depth/36)
            val light=ModelEntity(orb,shine)
            canopy.addChild(light)
            motes+=light to pos
            if(i%3==0) canopy.block(pos.x,pos.y+.24f,pos.z,.042f,.39f,.042f,trim)
        }
        for(i in -2..2) {
            val z=floor.z+i*floor.depth*.236f
            canopy.block(floor.x,floor.y+3.18f,z,floor.width,.13f,.12f,wood)
            canopy.block(floor.x,floor.y+3.10f,z,floor.width,.025f,.08f,shine)
            for(sign in listOf(-1,1))
                canopy.block(floor.x+sign*(floor.width/2-.07f),floor.y+1.55f,z,.1f,3.1f,.14f,trim)
        }
        canopy.block(floor.x,floor.y+3.27f,floor.z,floor.width,.04f,floor.depth,wood)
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
        cloth.tint(if(s.realm==Realm.CLEAR) p.trim else p.horizon)
        edge.tint(androidx.compose.ui.graphics.lerp(p.ink,p.light,.41f))
        shine.tint(p.light)
        canopy.enabled=s.virtual && s.realm!=Realm.CLEAR
        parent.enabled=s.design || (s.room.demo && s.realm!=Realm.CLEAR)
    }
}

@Composable
fun HomeStage() {
    val context=LocalContext.current
    val s=remember { Session(context.getSharedPreferences("sweep",0)) }
    Tracking(s)
    Demo(s)
    key(s.room) { RoomScene(s) }
}

@Composable
private fun RoomScene(s:Session) {
    val perDp=LocalPhysicalLengthConverter.current.dpToLength(100.dp,LengthUnit.Meters)/100f
    val room=s.room
    val f=room.floor
    val walls=remember {
        listOf(
            Surface(Area.WALL,f.x,f.y+1.62f,f.z-f.depth/2,f.width,3.26f),
            Surface(Area.WALL,f.x,f.y+1.62f,f.z+f.depth/2,f.width,3.26f,PI.toFloat()),
            Surface(Area.WALL,f.x-f.width/2,f.y+1.62f,f.z,f.depth,3.26f,PI.toFloat()/2),
            Surface(Area.WALL,f.x+f.width/2,f.y+1.62f,f.z,f.depth,3.26f,-PI.toFloat()/2)
        )
    }
    var decor by remember { mutableStateOf<Decor?>(null) }
    var camera by remember { mutableStateOf<Entity?>(null) }
    var stains by remember { mutableStateOf<Entity?>(null) }
    var sound by remember { mutableStateOf<Entity?>(null) }
    val chime=remember { runCatching { AudioResource.load("brush","asset://brush.wav") }.getOrNull() }
    DisposableEffect(chime) { onDispose { chime?.close() } }
    SpatialView(attachments={
        AttachmentPanel("deck") { Deck(s) }
        AttachmentPanel("radar") { Radar(s) }
        walls.forEachIndexed { i,_ ->
            AttachmentPanel("sky$i") { Box(Modifier.size(920.dp,552.dp)) { Gallery(s.realm,i,!s.virtual) } }
        }
        room.surfaces.forEach { zone ->
            AttachmentPanel(zone.area.name) { Field(s,zone.area,Modifier.size(760.dp)) }
        }
    }) { content,panels ->
        fun panel(id:String,w:Float,h:Float,dpW:Int,dpH:Int):Entity {
            val entity=checkNotNull(panels.entity(id))
            entity.pose.setScaleVector(Vector3(w/(dpW*perDp),h/(dpH*perDp),1f))
            return entity
        }
        val head=AnchorEntity(AnchorTarget.createCameraTarget())
        camera=head
        content.addEntity(head)
        val radar=panel("radar",.32f,.36f,232,264)
        radar.place(.74f,.54f,-1.38f)
        head.addChild(radar)
        val dashboard=panel("deck",1.46f,.88f,958,578)
        dashboard.place(0f,1.35f,-1.64f)
        content.addEntity(dashboard)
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
        walls.forEachIndexed { i,wall ->
            val sky=panel("sky$i",wall.width,wall.depth,920,552)
            sky.place(wall.x,wall.y,wall.z,0f,wall.yaw*180f/PI.toFloat())
            content.addEntity(sky)
        }
        room.surfaces.forEach { zone ->
            val layer=panel(zone.area.name,zone.width,zone.depth,760,760)
            if(zone.area.upright) layer.place(zone.x+.018f*sin(zone.yaw),zone.y,zone.z+.018f*cos(zone.yaw),0f,zone.yaw*180f/PI.toFloat())
            else layer.place(zone.x,zone.y+.014f,zone.z,-90f)
            content.addEntity(layer)
        }
    }
    stains?.let { Debris(s,it) }
    LaunchedEffect(decor,s.realm,s.design,s.immersive) { decor?.style() }
    LaunchedEffect(decor,s.layout,s.design) { decor?.arrange() }
    LaunchedEffect(decor,camera) {
        val scene=decor ?: return@LaunchedEffect
        var t=0f
        while(true) {
            delay(80)
            val pos=camera?.convertPositionTo(Vector3.ZERO,null)
            if(pos!=null) s.user=Point(pos.x,pos.z)
            t+=.08f
            if(scene.canopy.enabled) scene.motes.forEachIndexed { i,(light,base) ->
                light.pose.position=base+Vector3(0f,.07f*sin(t+i),0f)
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
