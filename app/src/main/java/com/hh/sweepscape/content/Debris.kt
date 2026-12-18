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

private val Dirt.model: String get()=when(this) {
    Dirt.LEAVES -> "leaves"
    Dirt.MUD -> "mud"
    Dirt.RIBBON -> "confetti"
    Dirt.FUR -> "cat_hair"
    Dirt.DUST -> "dust"
    Dirt.LAVA -> "lava"
    Dirt.WATER -> "water"
}

// Discrete details follow the exact same cell IDs as the continuous dirt mask.
// Limit node count on mobile, retaining the painted mask for all other cells.
fun Mask.detailCells(): List<Int> {
    if(surface.area.upright) return emptyList()
    val candidates=cells.indices.filter { cells[it]>=3 }.shuffled(Random(90))
    val accepted=mutableListOf<Int>()
    val gap=when(dirt) { Dirt.MUD->9; Dirt.LEAVES->3; Dirt.DUST->12; Dirt.WATER,Dirt.LAVA->7; else->4 }
    for(i in candidates) {
        if(accepted.none { j ->
            val x=i%cols-j%cols
            val z=i/cols-j/cols
            x*x+z*z<gap*gap
        }) accepted+=i
        if(accepted.size==if(surface.area==Area.FLOOR) 152 else 26) break
    }
    return accepted
}

@Composable
fun Debris(s:Session,root:Entity) {
    val game=s.round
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
                    val generated=m.dirt==Dirt.DUST || m.dirt==Dirt.LAVA || m.dirt==Dirt.WATER
                    val path=if(generated) "asset://mini/${m.dirt.model}${index%4}.glb"
                        else "asset://tripo/stain_${m.dirt.model}_v${index%4+1}.glb"
                    val template=prototypes.getOrPut(path) { Entity.loadSuspend(path) }
                    val piece=template.clone(Entity.CloneOptions(recursive=true,shouldShareMaterialInstance=true)) ?: continue
                    val pt=zone.world((cell%m.cols+.5f)/m.cols,(cell/m.cols+.5f)/m.rows)
                    val leaf=m.dirt==Dirt.LEAVES
                    val scale=when {
                        leaf -> 1.2f+cell%11*.058f
                        generated -> .76f+cell%9*.125f
                        m.dirt==Dirt.MUD -> 1.75f
                        else -> 1.45f
                    }
                    piece.components[TransformComponent::class.java]!!.apply {
                        setScaleVector(Vector3(scale,scale,scale))
                        setPosition(Vector3(pt.x,zone.y+if(leaf) .022f+cell%4*.004f else .016f,pt.z))
                        setEulerAngles(EulerAngles(if(leaf) (cell%13-6).toFloat() else 0f,(cell*43%360).toFloat(),0f))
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
    LaunchedEffect(root,s.design) { root.enabled=!s.design }
    LaunchedEffect(s.revision,details.size) {
        for((mask,nodes) in details) for((i,piece) in nodes) {
            if(mask.cells[i].toInt()==0 && piece.enabled) piece.enabled=false
        }
    }
}
