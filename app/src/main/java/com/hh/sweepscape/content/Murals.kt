package com.hh.sweepscape.content

import android.graphics.BitmapFactory
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.core.math.EulerAngles
import kotlinx.coroutines.*

data class Palette(val horizon:Color,val ink:Color,val trim:Color,val light:Color)
val Realm.colors get()=when(this) {
    Realm.ASTRAL -> Palette(Color(0xFFB6CADD),Color(0xFF23304B),Color(0xFF427CA3),Color(0xFFFFE29C))
    Realm.VILLA -> Palette(Color(0xFFFFDEBC),Color(0xFF714A3B),Color(0xFFB68760),Color(0xFFFFEBBB))
    Realm.NEON -> Palette(Color(0xFFFF407D),Color(0xFF170E34),Color(0xFFAB3AFF),Color(0xFF40FFEB))
    Realm.GROVE -> Palette(Color(0xFFFFECB7),Color(0xFF173E39),Color(0xFF789748),Color(0xFFFFDF95))
}

// Only the background fades. Interactive panels stay legible at both ends of the dial.
@Composable
fun Panorama(s:Session,root:Entity) {
    val assets=LocalContext.current.assets
    var failed by remember { mutableStateOf<Realm?>(null) }
    if(s.opacity==0 || failed==s.realm) return
    val realm=s.realm
    LaunchedEffect(root,realm) {
        var texture:TextureResource?=null
        var dome:Entity?=null
        val material=UnlitMaterial.create(BlendingMode.TRANSPARENT)
        val mesh=MeshResource.createSphere(SphereOption(25f).setTopology(PrimitiveSphereTopology.LATLON))
        try {
            val bitmap=withContext(Dispatchers.IO) {
                assets.open("${realm.texture}.png").use { BitmapFactory.decodeStream(it) }
            }
            texture=TextureResource.create(bitmap)
            material.setCullingMode(MaterialCullingMode.NONE)
            material.setBaseColorTexture(texture)
            material.setOpacity(s.opacity/100f)
            dome=ModelEntity(mesh,material)
            dome.components[SortAsUIElementComponent::class.java]=SortAsUIElementComponent(-30f)
            dome.components[TransformComponent::class.java]!!.apply {
                setPosition(Vector3(0f,1.5f,0f))
                setEulerAngles(EulerAngles(0f,-90f,0f))
            }
            root.addChild(dome)
            snapshotFlow { s.opacity }.collect { material.setOpacity(it/100f) }
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            android.util.Log.w("SweepScape","Panorama",e)
            failed=realm
            s.turn(0)
            s.message="全景载入失败，已恢复透视"
        } finally {
            dome?.destroy()
            texture?.close()
            material.close()
            mesh.close()
        }
    }
}
