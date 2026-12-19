package com.hh.sweepscape.content

import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlin.math.*

data class HeldPiece(val index:Int,val x:Float,val z:Float,val turns:Int=0) {
    fun landing(item:Surface)=item.copy(x=x,z=z,
        width=if(turns%2==0) item.width else item.depth,
        depth=if(turns%2==0) item.depth else item.width,
        yaw=(item.yaw+turns*PI.toFloat()/2)%(2*PI.toFloat()))
}
fun Session.canPlace(index:Int,item:Surface,others:List<Surface> = layout):Boolean =
    item.fitsInside(room.floor,others.filterIndexed { i,_->i!=index }+room.furniture.filterNot { it in baseline })

fun Session.preview(index:Int,p:Point,turn:Boolean=false) {
    if(!design || paused || dialog!=null || index !in layout.indices) return
    selected=index
    val old=pick?.takeIf { it.index==index }?.turns ?: 0
    pick=HeldPiece(index,p.x,p.z,(old+if(turn) 1 else 0)%4)
}

fun Session.drop(commit:Boolean) {
    val h=pick ?: return
    val item=h.landing(layout[h.index])
    if(commit && canPlace(h.index,item)) {
        layout=layout.toMutableList().also { it[h.index]=item }
        message="已放置。现实家具仍在原位"
    } else message=if(commit) "此处被占用或未完整扫描，已放回" else "追踪中断，已放回"
    pick=null
}

// The held model and its full-size landing area are two separate entities.
@Composable
fun Landing(s:Session,parent:Entity) {
    val h=s.pick ?: return
    val item=h.landing(s.layout[h.index])
    val allowed=s.canPlace(h.index,item)
    val shape=remember { MeshResource.createBox(Vector3(1f,1f,1f)) }
    val glow=remember { UnlitMaterial.create(BlendingMode.TRANSPARENT).apply { setOpacity(.43f) } }
    val edge=remember { UnlitMaterial.create() }
    val root=remember { Entity() }
    DisposableEffect(parent,root) {
        parent.addChild(root)
        fun box(x:Float,z:Float,w:Float,d:Float,m:UnlitMaterial) {
            val part=ModelEntity(shape,m)
            part.components[TransformComponent::class.java]!!.apply {
                setPosition(Vector3(x,0f,z))
                setScaleVector(Vector3(w,.012f,d))
            }
            root.addChild(part)
        }
        box(0f,0f,1f,1f,glow)
        for(i in listOf(-1f,1f)) {
            box(.5f*i,0f,.022f,1f,edge)
            box(0f,.5f*i,1f,.022f,edge)
        }
        onDispose { root.destroy(); glow.close(); edge.close(); shape.close() }
    }
    SideEffect {
        val color=if(allowed) Color4(.08f,1f,.46f,1f) else Color4(1f,.035f,.09f,1f)
        edge.setBaseColor(color)
        glow.setBaseColor(color)
        root.components[TransformComponent::class.java]!!.apply {
            setPosition(Vector3(h.x,s.room.floor.y+.035f,h.z))
            setScaleVector(Vector3(item.width,1f,item.depth))
        }
    }
}
