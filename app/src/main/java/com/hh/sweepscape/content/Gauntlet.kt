package com.hh.sweepscape.content

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.tracking.hand.HandJoint.Index
import com.pico.spatial.tracking.hand.HandPose
import kotlinx.coroutines.*

class HandFrames {
    var left:HandPose?=null
    var right:HandPose?=null
    var updated=0L
    fun sample(l:HandPose?,r:HandPose?) {
        left=l; right=r; updated=SystemClock.elapsedRealtime()
    }
}

@Composable
fun Gauntlets(s:Session,root:Entity) {
    if(!s.tracked || !s.showGlove || s.scanning || s.page !in setOf(Page.PLAY,Page.ORGANIZE,Page.DESIGN)) return
    val kit=s.hero.glove
    LaunchedEffect(root,kit) {
        val group=Entity()
        root.addChild(group)
        val pad=MeshResource.createBox(Vector3(.019f,.018f,.023f),.006f)
        val cuff=MeshResource.createBox(Vector3(.074f,.045f,.024f),.01f)
        val back=MeshResource.createBox(Vector3(.069f,.032f,.069f),.012f)
        fun material(color:Color,alpha:Float)=UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColor(Color4(color.red,color.green,color.blue,1f))
            setOpacity(alpha)
        }
        val trim=material(Color(kit.tint),.84f)
        val shell=material(if(kit==Glove.PUMPKIN) Color(0xff432966) else ink,.63f)
        val light=material(Color.White,.83f)
        val hands=List(2) {
            buildList {
                fun segment(joint:Index,mesh:MeshResource,finish:UnlitMaterial) {
                    val e=ModelEntity(mesh,finish)
                    e.enabled=false
                    group.addChild(e)
                    add(joint to e)
                }
                segment(Index.WRIST,cuff,trim)
                segment(Index.PALM,back,shell)
                for(key in listOf(Index.THUMB_PROXIMAL,Index.INDEX_PROXIMAL,Index.MIDDLE_PROXIMAL,Index.RING_PROXIMAL,Index.LITTLE_PROXIMAL))
                    segment(key,pad,trim)
                for(key in listOf(Index.THUMB_DISTAL,Index.INDEX_INTERMEDIATE,Index.MIDDLE_INTERMEDIATE,Index.RING_INTERMEDIATE,Index.LITTLE_INTERMEDIATE))
                    segment(key,pad,light)
            }
        }
        try {
            while(isActive) {
                val latest=s.hands
                val valid=SystemClock.elapsedRealtime()-latest.updated in 0..125
                hands.forEachIndexed { index,nodes->
                    val hand=if(index==0) latest.left else latest.right
                    // Keep contact points and fingertips visible during a pinch.
                    nodes.forEach { (key,node)->
                        node.enabled=valid && hand!=null && hand.handJoints.size>=26
                        if(node.enabled && hand!=null) {
                            val joint=hand[key]
                            node.components[TransformComponent::class.java]!!.apply {
                                setPosition(joint.position)
                                setQuaternion(joint.rotation)
                            }
                        }
                    }
                }
                delay(22)
            }
        } finally {
            group.destroy()
            listOf(pad,cuff,back).forEach { it.close() }
            listOf(shell,trim,light).forEach { it.close() }
        }
    }
}
