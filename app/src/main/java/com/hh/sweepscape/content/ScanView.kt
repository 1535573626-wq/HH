package com.hh.sweepscape.content

import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Color4
import kotlinx.coroutines.delay

// Use only anchors from the active scan. Releasing the overlay never affects
// the saved comparison or the geometry used to clip the cleaning mask.
@Composable
fun ScanView(s:Session,parent:Entity) {
    if(!s.scanning) return
    ScanWave(s,parent)
    val material=remember(parent) {
        UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setPolygonFillMode(PolygonFillMode.LINE)
            setCullingMode(MaterialCullingMode.NONE)
            setBaseColor(Color4(.36f,.85f,1f,1f))
            setOpacity(.32f)
        }
    }
    DisposableEffect(material) { onDispose { material.close() } }
    s.scanMeshes.take(72).forEachIndexed { i,anchor->
        key(anchor.anchorUUID) {
            var node by remember { mutableStateOf<Entity?>(null) }
            LaunchedEffect(parent,material) {
                delay(10L*i)
                if(!s.scanning || !parent.valid) return@LaunchedEffect
                val mesh=runCatching { MeshResource.loadFromMeshAnchor(anchor.anchorUUID) }.getOrNull()
                    ?: return@LaunchedEffect
                try {
                    val entity=ModelEntity(mesh,material)
                    entity.components[TransformComponent::class.java]?.apply {
                        setQuaternion(anchor.transform.rotation.toQuat())
                        setPosition(anchor.transform.position)
                    }
                    node=entity
                    parent.addChild(entity)
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    node?.destroy()
                    node=null
                    mesh.close()
                }
            }
            SideEffect {
                node?.components?.get(TransformComponent::class.java)?.apply {
                    setQuaternion(anchor.transform.rotation.toQuat())
                    setPosition(anchor.transform.position)
                }
            }
        }
    }
}
