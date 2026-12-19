package com.hh.sweepscape.content

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.GaussianSplattingComponent
import com.pico.spatial.core.ecs.resource.GaussianSplattingResource
import kotlinx.coroutines.*

@Composable
fun RoomPreview(s:Session,parent:Entity) {
    val shell=s.room.shell ?: return
    if(!s.canPreview || !s.shellVisible || s.coverage==0) return
    val theme=s.realm
    val y=s.room.floor.y
    LaunchedEffect(parent,shell,theme) {
        var cloud:GaussianSplattingResource?=null
        var node:Entity?=null
        try {
            val buffer=withContext(Dispatchers.Default) { shell.ply(theme,y,s.room.openings) }
            val size=buffer.remaining()
            withContext(Dispatchers.IO) {
                cloud=GaussianSplattingResource.loadFromMemory(buffer,"ply")
            }
            ensureActive()
            if(!parent.valid) return@LaunchedEffect
            val entity=Entity()
            node=entity
            val renderer=GaussianSplattingComponent()
            renderer.gaussianSplattingResource=checkNotNull(cloud)
            entity.components[GaussianSplattingComponent::class.java]=renderer
            parent.addChild(entity)
            Log.i("SweepScape","Room preview loaded: $theme, $size bytes")
            awaitCancellation()
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            Log.w("SweepScape","Room preview failed",e)
            s.shellVisible=false
            s.message="扫描模型暂时无法显示，保留主题场景"
        } finally {
            node?.destroy()
            cloud?.close()
        }
    }
}
