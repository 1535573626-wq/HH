package com.hh.sweepscape.content

import android.util.Log
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.content.*
import com.pico.spatial.ui.foundation.effect3d.rotate3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.layout.requiredDepth

// Rotate the culling volume as well as the mesh. The underlying control
// stays selectable throughout loading, including on devices without a model.
@Composable
internal fun Mini(name:String,size:Int,angle:Float,modifier:Modifier=Modifier,ready:(Boolean)->Unit) {
    val source=remember(name) { Source.assets("mini/$name.glb") }
    val yaw by animateFloatAsState(angle,tween(400),label="miniature")
    SpatialModelView(
        source=source,modifier=modifier.rotate3D(degree=yaw,axis=RotationAxis3D.Y).size(size.dp).requiredDepth(size.dp),
        resizability=Resizability.FitInside
    ) { state ->
        LaunchedEffect(state) {
            ready(state is ModelLoadingState.Success)
            if(state is ModelLoadingState.Error) Log.w("SweepScape","$name: ${state.reason}")
        }
        if(state is ModelLoadingState.Success) Model(model=state.model)
    }
}
