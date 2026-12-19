package com.hh.sweepscape

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hh.sweepscape.content.*
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.*
import com.pico.spatial.ui.platform.containers.*

fun mainApp(scope:SpatialAppScope) = with(scope) {
    val current=mutableStateOf<Session?>(null)
    DefaultStage {
        val context=LocalContext.current
        val s=remember { current.value ?: Session(context.getSharedPreferences("sweep",0)).also { current.value=it } }
        PicoTheme { HomeStage(s) }
    }
    Stage(id=WORK_STAGE) {
        current.value?.let { PicoTheme { HomeStage(it,mixed=true) } }
    }
    Stage(id=DESIGN_STAGE) {
        current.value?.let { PicoTheme { HomeStage(it,true) } }
    }
    WindowContainer(id=MAIN_WINDOW,form=Form.Planar,enableMaterialBackground=false,
        defaultSize=WindowContainerSize(width=1024.dp,height=704.dp)) {
        current.value?.let { PicoTheme { HeroControls(it,false) } }
    }
    WindowContainer(id=TOOL_WINDOW,form=Form.Planar,enableMaterialBackground=false,
        defaultSize=WindowContainerSize(width=660.dp,height=132.dp)) {
        current.value?.let { PicoTheme { HeroControls(it,true) } }
    }
    WindowContainer(id=MAP_WINDOW,form=Form.Planar,enableMaterialBackground=false,defaultSize=WindowContainerSize(width=540.dp,height=580.dp),
        placement={
            containers.firstOrNull { it.state.isFocused }?.let {
                Placement.placement(it,Placement.Orientation.Left,24.dp)
            } ?: Placement.none()
        }) {
        PicoTheme { CompanionWindow(current.value,true) }
    }
    WindowContainer(id=LOG_WINDOW,form=Form.Planar,enableMaterialBackground=false,defaultSize=WindowContainerSize(width=610.dp,height=480.dp),
        placement={
            containers.firstOrNull { it.state.isFocused }?.let {
                Placement.placement(it,Placement.Orientation.Right,24.dp)
            } ?: Placement.none()
        }) {
        PicoTheme { CompanionWindow(current.value,false) }
    }
}
