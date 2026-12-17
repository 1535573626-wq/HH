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
        val s=remember { Session(context.getSharedPreferences("sweep",0)) }
        DisposableEffect(s) {
            current.value=s
            onDispose { if(current.value===s) current.value=null }
        }
        PicoTheme { HomeStage(s) }
    }
    WindowContainer(id=MAP_WINDOW,form=Form.Planar,defaultSize=WindowContainerSize(width=540.dp,height=580.dp),
        placement={
            containers.firstOrNull { it.state.isFocused }?.let {
                Placement.placement(it,Placement.Orientation.Left,24.dp)
            } ?: Placement.none()
        }) {
        PicoTheme { CompanionWindow(current.value,true) }
    }
    WindowContainer(id=LOG_WINDOW,form=Form.Planar,defaultSize=WindowContainerSize(width=610.dp,height=480.dp),
        placement={
            containers.firstOrNull { it.state.isFocused }?.let {
                Placement.placement(it,Placement.Orientation.Right,24.dp)
            } ?: Placement.none()
        }) {
        PicoTheme { CompanionWindow(current.value,false) }
    }
}
