package com.hh.sweepscape.content

import android.util.Log
import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.yield
import kotlin.random.Random
import kotlin.math.*

private val Dirt.model: String get()=when(this) {
    Dirt.LEAVES -> "leaves"
    Dirt.MUD -> "mud"
    Dirt.RIBBON -> "confetti"
    Dirt.FUR -> "cat_hair"
    Dirt.DUST -> "dust"
    Dirt.LAVA -> "lava"
    Dirt.WATER -> "water"
}

internal val Dirt.previewModel get()="mini_$model"

internal data class Scatter(val path:String,val x:Float,val y:Float,val z:Float,
                            val size:Float,val height:Float,val pitch:Float,val yaw:Float,val roll:Float)

// Stable per-cell randomness keeps poses fixed through a theme change or reload.
// The local Y axis of every prototype points away from its supporting plane.
internal fun Mask.scatter(index:Int,cell:Int):Scatter {
    val rng=Random(cell*134775813+index*31337+dirt.ordinal)
    val zone=surface
    val u=(cell%cols+.5f)/cols
    val v=(cell/cols+.5f)/rows
    val pt=zone.world(u,v)
    val upright=zone.area.upright
    val loose=dirt in setOf(Dirt.LEAVES,Dirt.RIBBON,Dirt.FUR)
    val cluster=index%3!=2
    val variant=(index/3+index%3)%4
    val local=dirt==Dirt.DUST || dirt==Dirt.LAVA || dirt==Dirt.WATER
    val path=when {
        cluster -> "mini/${dirt.model}_pile$variant.glb"
        local -> "mini/${dirt.model}$variant.glb"
        else -> "tripo/stain_${dirt.model}_v${variant+1}.glb"
    }
    val rise=if(upright) .021f else .016f
    val edge=min(min(u,1-u)*zone.width,min(v,1-v)*zone.depth)
    val limit=if(cluster) .159f else .071f
    val base=if(cluster) .68f else 1.26f
    val scale=min(base*(.8f+rng.nextFloat()*.83f),max(.18f,edge/limit))
    val height=scale*(if(upright) .44f else if(loose) 1.1f+rng.nextFloat()*1.1f else .8f+rng.nextFloat()*.6f)
    val spin=rng.nextFloat()*360f
    val tilt=if(loose) 9f else 2f
    val pitch=(rng.nextFloat()-.5f)*tilt
    val roll=(rng.nextFloat()-.5f)*tilt
    return if(upright) Scatter(path,pt.x+rise*sin(zone.yaw),zone.y+(.5f-v)*zone.depth,pt.z+rise*cos(zone.yaw),
        scale,height,90f,zone.yaw*180f/PI.toFloat(),spin)
    else Scatter(path,pt.x,zone.y+rise,pt.z,scale,height,pitch,spin,roll)
}

// Discrete details follow the exact same cell IDs as the continuous dirt mask.
// Limit node count on mobile, retaining the painted mask for all other cells.
fun Mask.detailCells(): List<Int> {
    val limit=if(surface.area==Area.FLOOR) 152 else if(surface.area.upright) 44 else 34
    val candidates=cells.indices.filter { cells[it]>0 }.shuffled(Random(90))
    val accepted=mutableListOf<Int>()
    val gap=when(dirt) { Dirt.MUD->9; Dirt.LEAVES->3; Dirt.DUST->12; Dirt.WATER,Dirt.LAVA->7; else->4 }
    for(i in candidates) {
        if(accepted.none { j ->
            val x=i%cols-j%cols
            val z=i/cols-j/cols
            x*x+z*z<gap*gap
        }) accepted+=i
        if(accepted.size==limit) break
    }
    return accepted
}

@Composable
fun Debris(s:Session,root:Entity) {
    val game=s.round
    for(m in game.masks) if(m.dirt==Dirt.LEAVES) key(m) { LeafField(s,root,m) }
    val details=remember(root,game) { mutableStateMapOf<Mask,Map<Int,Entity>>() }
    LaunchedEffect(root,game) {
        val layer=Entity()
        root.addChild(layer)
        val prototypes=mutableMapOf<String,Entity>()
        try {
            for(m in game.masks) {
                val zone=m.surface
                val nodes=mutableMapOf<Int,Entity>()
                for((index,cell) in m.detailCells().withIndex()) {
                    val pose=m.scatter(index,cell)
                    val path="asset://${pose.path}"
                    val template=prototypes.getOrPut(path) { Entity.loadSuspend(path) }
                    val piece=template.clone(Entity.CloneOptions(recursive=true,shouldShareMaterialInstance=true)) ?: continue
                    piece.components[TransformComponent::class.java]!!.apply {
                        setScaleVector(Vector3(pose.size,pose.height,pose.size))
                        setPosition(Vector3(pose.x,pose.y,pose.z))
                        setEulerAngles(EulerAngles(pose.pitch,pose.yaw,pose.roll))
                    }
                    piece.enabled=m.cells[cell]>0
                    layer.addChild(piece)
                    nodes[cell]=piece
                    if(index%12==11) yield()
                }
                details[m]=nodes
                s.modeled[zone.area]=nodes.keys.toSet()
                if(nodes.isNotEmpty()) Log.i("SweepScape","GLB ${m.dirt}: ${nodes.size} pieces")
            }
            awaitCancellation()
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) { Log.w("SweepScape","3D details unavailable, using painted mask",e) }
        finally {
            s.modeled.clear()
            layer.destroy()
            prototypes.values.forEach { it.destroy() }
        }
    }
    LaunchedEffect(s.revision,details.size) {
        for((mask,nodes) in details) for((i,piece) in nodes) {
            if(mask.cells[i].toInt()==0 && piece.enabled) piece.enabled=false
        }
    }
}
