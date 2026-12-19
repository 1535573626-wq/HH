package com.hh.sweepscape.content

import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalResources
import com.hh.sweepscape.R
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlinx.coroutines.*
import kotlin.math.*

private data class Tile(val count:Int,val model:Entity,val mesh:MeshResource) {
    fun close() { model.destroy(); mesh.close() }
}

// Fold each atlas cutout along a midrib, curl its tip and shade the two halves.
// Per-vertex UVs select one of 16 leaves. All sizes here are in metres.
internal fun Mask.leafMesh(indices:List<Int>):MeshModel {
    val vertices=ArrayList<Vector3>(indices.size*9)
    val colors=ArrayList<Color4>(indices.size*9)
    val uv=ArrayList<Vector2>(indices.size*9)
    val triangles=ArrayList<Int>(indices.size*24)
    val rowEdges=intArrayOf(0,316,604,929,1254)
    val s=surface
    val sn=sin(s.yaw)
    val cs=cos(s.yaw)
    for(i in indices) {
        val hash=(i*0x45d9f3b) xor (i*18457 ushr 5)
        val id=(hash ushr 9) and 15
        val angle=((hash ushr 1)%360f)*PI.toFloat()/180f
        val ca=cos(angle)
        val sa=sin(angle)
        val u=(i%cols+.5f)/cols
        val v=(i/cols+.5f)/rows
        val p=s.world(u,v)
        val r=.068f+.0035f*((hash ushr 18) and 15)
        val curl=.009f+.002f*((hash ushr 12) and 7)
        val height=.004f+.0013f*((hash ushr 23) and 15)
        val start=vertices.size
        val row=id/4
        for(a in -1..1) for(b in -1..1) {
            val dx=r*(b*ca-a*sa)
            val dz=r*(b*sa+a*ca)
            val h=height+curl*(.48f*abs(b)+.6f*abs(a)+.32f*a*b)
            val localY=if(s.area.upright) s.y+(.5f-v)*s.depth-dz else s.y+h
            val localZ=if(s.area.upright) h else dz
            vertices+=Vector3(p.x+cs*dx+sn*localZ,localY,p.z-sn*dx+cs*localZ)
            val light=.82f+.14f*b+.048f*a
            colors+=Color4(light,.97f*light,.92f*light,1f)
            val tx=(id%4+.5f+.48f*b)/4f
            val ty=(rowEdges[row]+4+(rowEdges[row+1]-rowEdges[row]-8)*(.5f+.5f*a))/1254f
            uv+=Vector2(tx,ty)
        }
        for(k in intArrayOf(0,1,3,4)) {
            val j=start+k
            triangles.add(j); triangles.add(j+3); triangles.add(j+1)
            triangles.add(j+1); triangles.add(j+3); triangles.add(j+4)
        }
    }
    val normal=if(s.area.upright) Vector3(sn,0f,cs) else Vector3(0f,1f,0f)
    return MeshModel(vertices,triangles,normals=List(vertices.size){normal},uv0=uv,colors=colors)
}

@Composable
internal fun LeafField(s:Session,root:Entity,m:Mask) {
    val resources=LocalResources.current
    LaunchedEffect(root,m,resources) {
        val tiles=mutableMapOf<Int,Tile>()
        var texture:TextureResource?=null
        var material:UnlitMaterial?=null
        val area=m.surface.area
        try {
            val atlas=withContext(Dispatchers.IO) { BitmapFactory.decodeResource(resources,R.drawable.autumn) }
            val image=TextureResource.create(atlas)
            texture=image
            val paint=UnlitMaterial.create(BlendingMode.MASKED)
            material=paint
            paint.setBaseColor(Color4(1f,1f,1f,1f))
            paint.setCullingMode(MaterialCullingMode.NONE)
            paint.setOpacityThreshold(.43f)
            paint.setBaseColorTexture(image)
            // Each tile owns one mesh. A stroke only invalidates crossed tiles.
            val groups=m.cells.indices.filter { m.cells[it]>0 }.groupBy { (it/m.cols/20)*16+it%m.cols/20 }
            var generation=0
            snapshotFlow { s.revision }.collect {
                for((id,cells) in groups) {
                    val old=tiles[id]
                    val count=cells.count { m.cells[it]>0 }
                    if((old?.count ?: 0)==count) continue
                    if(count==0) { tiles.remove(id)?.close(); continue }
                    val model=m.leafMesh(cells.filter { m.cells[it]>0 })
                    val mesh=MeshResource.createWithMeshModel(model,name="leaves_${area}_${id}_${generation++}")
                    val entity=ModelEntity(mesh,paint)
                    root.addChild(entity)
                    tiles.put(id,Tile(count,entity,mesh))?.close()
                    if(generation%6==0) yield()
                }
                if(area !in s.folded) {
                    s.folded.add(area)
                    Log.i("SweepScape","Folded leaves: $area ${tiles.size} tiles")
                }
            }
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) { Log.w("SweepScape","Using fallback leaf layer",e) }
        finally {
            s.folded.remove(area)
            tiles.values.forEach { it.close() }
            material?.close()
            texture?.close()
        }
    }
}
