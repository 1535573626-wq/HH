package com.hh.sweepscape.content

import android.os.SystemClock
import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.sense.mesh.MeshAnchor
import kotlinx.coroutines.*
import kotlin.math.*

private data class Sample(val pos:Vector3,val delay:Float)
private class WaveFace(val a:Sample,val b:Sample,val c:Sample)

// A constant phase travels out across the floor and climbs the captured walls.
// Pre-sort the corners so that two interpolations yield the contour segment.
private fun contours(anchors:List<MeshAnchor>,center:Point):List<WaveFace> {
    val out=ArrayList<WaveFace>()
    for(mesh in anchors) {
        val q=mesh.transform.rotation.toQuat()
        val vertices=mesh.vertices.map { v->
            val p=mesh.transform.position+q.rotateVector(v)
            Sample(p,hypot(p.x-center.x,p.z-center.z)+max(0f,p.y)*.85f)
        }
        val ids=mesh.indices
        for(i in 0..ids.size-3 step 3) {
            var a=vertices.getOrNull(ids[i]) ?: continue
            var b=vertices.getOrNull(ids[i+1]) ?: continue
            var c=vertices.getOrNull(ids[i+2]) ?: continue
            if(a.delay>b.delay) a=b.also { b=a }
            if(b.delay>c.delay) b=c.also { c=b }
            if(a.delay>b.delay) a=b.also { b=a }
            if(c.delay-a.delay>.005f) out+=WaveFace(a,b,c)
            if(out.size>=18000) return out
        }
    }
    return out
}

@Composable
fun ScanWave(s:Session,parent:Entity) {
    val origin=remember { s.user }
    var faces by remember { mutableStateOf(emptyList<WaveFace>()) }
    val meshes=s.scanMeshes
    LaunchedEffect(meshes) {
        faces=withContext(Dispatchers.Default) { contours(meshes,origin) }
    }
    LaunchedEffect(parent) {
        val mesh=MeshResource.createBox(Vector3(1f,1f,1f))
        val light=UnlitMaterial.create().apply { setBaseColor(Color4(.18f,1f,.93f,1f)) }
        val group=Entity()
        parent.addChild(group)
        val pool=mutableListOf<ModelEntity>()
        val start=SystemClock.elapsedRealtime()
        try {
            while(isActive) {
                val phase=((SystemClock.elapsedRealtime()-start)%2400L)*.0017f
                var count=0
                for(face in faces) {
                    val a=face.a; val b=face.b; val c=face.c
                    val t=phase+ceil((a.delay-phase)/4.08f)*4.08f
                    if(t>=c.delay) continue
                    fun point(x:Sample,y:Sample)=x.pos+(y.pos-x.pos)*((t-x.delay)/(y.delay-x.delay))
                    val p=point(a,c)
                    val q=if(t<b.delay) point(a,b) else point(b,c)
                    val diff=q-p
                    val len=sqrt(diff.x*diff.x+diff.y*diff.y+diff.z*diff.z)
                    if(len !in .016f..8f) continue
                    if(count==pool.size) {
                        val node=ModelEntity(mesh,light)
                        pool+=node
                        group.addChild(node)
                    }
                    val node=pool[count++]
                    if(!node.enabled) node.enabled=true
                    node.components[TransformComponent::class.java]!!.apply {
                        setPosition((q+p)*.5f)
                        setScaleVector(Vector3(.028f,.028f,len+.006f))
                        setEulerAngles(EulerAngles(-asin((diff.y/len).coerceIn(-1f,1f))*57.29578f,
                            atan2(diff.x,diff.z)*57.29578f,0f))
                    }
                    if(count==144) break
                }
                for(i in count until pool.size) if(pool[i].enabled) pool[i].enabled=false
                delay(40)
            }
        } finally {
            group.destroy()
            light.close()
            mesh.close()
        }
    }
}
