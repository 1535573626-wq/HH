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
    val recap=s.page==Page.RESULT && !s.sortingResult && (!s.practice || s.usedGrip) && s.round.activeMs>0
    if(!s.tracked || (!s.showGlove && !recap) || s.scanning || s.holding || s.page==Page.ROLES) return
    val tint=if(recap) Color(0xFFFFBB54) else Color(s.hero.glove.tint)
    LaunchedEffect(root,tint,recap) {
        val group=Entity()
        root.addChild(group)
        val facet=MeshResource.createBox(Vector3(.019f,.018f,.022f),.005f)
        val band=MeshResource.createBox(Vector3(.075f,.052f,.018f),.008f)
        val material=UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColor(Color4(tint.red,tint.green,tint.blue,1f))
            setOpacity(.8f)
        }
        // In the recap, extend a short, symbolic band along the wrist
        // direction. No elbow or shoulder joint is inferred from the hand.
        val keys=if(recap) List(4) { Index.WRIST } else listOf(Index.WRIST,Index.INDEX_PROXIMAL,Index.MIDDLE_PROXIMAL,
            Index.RING_PROXIMAL,Index.LITTLE_PROXIMAL,Index.THUMB_PROXIMAL)
        val hands=List(2) { keys.map { key->
            ModelEntity(if(key==Index.WRIST) band else facet,material).also {
                it.enabled=false
                group.addChild(it)
            }
        } }
        try {
            while(isActive) {
                val latest=s.hands
                val now=SystemClock.elapsedRealtime()
                val valid=now-latest.updated in 0..125
                if(recap) material.setOpacity(.56f+.25f*kotlin.math.sin(now/245f))
                hands.forEachIndexed { index,nodes->
                    val hand=if(index==0) latest.left else latest.right
                    nodes.forEachIndexed { i,node->
                        node.enabled=valid && hand!=null && hand.handJoints.size>=26
                        if(node.enabled && hand!=null) {
                            val joint=hand[keys[i]]
                            val pos=if(recap) {
                                val direction=joint.position-hand[Index.MIDDLE_PROXIMAL].position
                                joint.position+direction*(i*.36f)
                            } else joint.position
                            node.components[TransformComponent::class.java]!!.apply {
                                setPosition(pos)
                                setQuaternion(joint.rotation)
                            }
                        }
                    }
                }
                delay(22)
            }
        } finally { group.destroy(); band.close(); facet.close(); material.close() }
    }
}
