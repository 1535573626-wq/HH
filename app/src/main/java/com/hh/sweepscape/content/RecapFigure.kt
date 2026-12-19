package com.hh.sweepscape.content

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.layout.requiredDepth
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import kotlinx.coroutines.*
import kotlin.math.sin

// Local positions match the garment panels in tools/collection.mjs. This is
// a chore illustration, not a claim to measure muscle activation or laterality.
internal enum class Muscle(val x:Float,val y:Float,val z:Float,val w:Float,val h:Float,val tilt:Float) {
    SHOULDER(.46f,.420f,.013f,.38f,.33f,22f),
    ARM(.62f,-.012f,.078f,.34f,.359f,21f),
    LEG(.245f,-.75f,.097f,.362f,.472f,6f)
}

internal fun Set<Chore>.muscles()=buildSet {
    if(this@muscles.isNotEmpty()) add(Muscle.ARM)
    if(this@muscles.any { it!=Chore.TABLE }) add(Muscle.SHOULDER)
    if(this@muscles.any { it==Chore.MOP || it==Chore.SWEEP || it==Chore.TIDY }) add(Muscle.LEG)
}

internal fun Session.recapMuscles():Set<Muscle> {
    if(motionTime<=0) return emptySet()
    return when {
        sortingResult -> setOf(Chore.TIDY)
        isPreview -> round.reference.keys
        else -> round.work.keys
    }.muscles()
}

@Composable
internal fun RecapFigure(s:Session) {
    val file=runner(s.hero.face,s.hero.glove)
    val muscles=s.recapMuscles()
    val size=LocalPhysicalLengthConverter.current.dpToLength(398.dp,LengthUnit.Meters)
    var failed by remember { mutableStateOf(false) }
    if(failed) { BodyMap(s); return }
    var parent by remember { mutableStateOf<Entity?>(null) }
    SpatialView(modifier=Modifier.size(442.dp).requiredDepth(220.dp),initial={ content,_->
        val group=Entity()
        content.addEntity(group)
        parent=group
    })
    val root=parent ?: return
    LaunchedEffect(root,file,muscles) {
        val glow=MeshResource.createSphere(.5f)
        val materials=mutableListOf<UnlitMaterial>()
        try {
            val scale=size/.385f
            root.components[TransformComponent::class.java]!!.apply {
                setScaleVector(Vector3(scale,scale,scale))
                setPosition(Vector3(0f,0f,size*.11f))
            }
            val model=Entity.loadSuspend("asset://mini/$file.glb")
            root.addChild(model)
            for(part in muscles) {
                val mat=UnlitMaterial.create(BlendingMode.TRANSPARENT)
                materials+=mat
                mat.setBaseColor(if(part==Muscle.LEG) Color4(.12f,1f,.85f,1f) else Color4(1f,.58f,.08f,1f))
                for(side in listOf(-1f,1f)) {
                    val node=ModelEntity(glow,mat)
                    root.addChild(node)
                    node.components[TransformComponent::class.java]!!.apply {
                        setPosition(Vector3(side*part.x*.1f,part.y*.1f,part.z*.1f))
                        setScaleVector(Vector3(part.w*.1f,part.h*.1f,.049f))
                        setEulerAngles(EulerAngles(0f,0f,side*part.tilt))
                    }
                }
            }
            while(isActive) {
                val t=(android.os.SystemClock.elapsedRealtime()%12000)/1000f
                root.components[TransformComponent::class.java]!!.setEulerAngles(EulerAngles(0f,12f*sin(t*1.0472f),0f))
                materials.forEachIndexed { i,m->m.setOpacity(.54f+.36f*sin(t*3.14159f-i*.82f)) }
                delay(40)
            }
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            android.util.Log.w("SweepScape","Recap model unavailable",e)
            failed=true
        } finally {
            root.destroy()
            glow.close()
            materials.forEach { it.close() }
        }
    }
}
