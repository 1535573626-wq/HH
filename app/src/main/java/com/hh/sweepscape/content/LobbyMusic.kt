package com.hh.sweepscape.content

import android.media.MediaPlayer
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hh.sweepscape.R

// One owner in the active stage, independent of the number of open panels.
@Composable
fun LobbyMusic(s:Session) {
    if(s.page!=Page.LOBBY || !s.music) return
    val context=LocalContext.current.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(context,lifecycle) {
        val player=runCatching { MediaPlayer.create(context,R.raw.daybreak) }.getOrNull()
        player?.apply { isLooping=true; setVolume(.24f,.24f) }
        val observer=LifecycleEventObserver { _,event ->
            when(event) {
                Lifecycle.Event.ON_RESUME -> player?.start()
                Lifecycle.Event.ON_PAUSE -> player?.pause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player?.release()
        }
    }
}
