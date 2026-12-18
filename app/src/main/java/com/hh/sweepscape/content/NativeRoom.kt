package com.hh.sweepscape.content

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.hh.sweepscape.R
import com.pico.spatial.ui.platform.LocalStageImmersionManager
import com.pico.spatial.ui.platform.containers.*
import kotlinx.coroutines.CancellationException

const val WORK_STAGE="HeroWork"
const val DESIGN_STAGE="HeroDesign"
const val MAIN_WINDOW="HouseHero"
const val TOOL_WINDOW="HeroTools"
private const val TAG="hero"
private val Session.smallWindow get()=compact && dialog==null
private val Session.window get()=if(smallWindow) TOOL_WINDOW else MAIN_WINDOW

// Stage style is immutable. Preserve the Session across the two stages, including the
// measured room, and never programmatically apply a second fade to the crown level.
@Composable
fun StageControls(s:Session,full:Boolean,mixed:Boolean) {
    val active=full==s.design && mixed==s.mixed
    val navigator=LocalSpatialNavigator.current
    val level by LocalStageImmersionManager.current.currentImmersionLevel
    LaunchedEffect(s.design,s.mixed,full,mixed) {
        if(active) return@LaunchedEffect
        val result=try {
            if(s.design) navigator.openStage(DESIGN_STAGE,StageStyle.Full)
            else if(s.mixed) navigator.openStage(WORK_STAGE,StageStyle.Mixed)
            else navigator.openStage("SweepStage",StageStyle.Progressive)
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) { Log.w("SweepScape","Switch stage",e); null }
        if(result !is OpenStageResult.Allowed) {
            if(!full && !mixed) s.changePage(Page.LOBBY)
            else navigator.closeStage()
            s.message="未能切换空间，请在设置中切换地面显示方式"
        }
    }
    LaunchedEffect(level,s.page,full) {
        if(!full && !mixed && active) {
            s.crown(level)
            Log.i("SweepScape","Native immersion: $level")
        }
    }
    LaunchedEffect(s.window,active) {
        if(!active) return@LaunchedEffect
        val old=if(s.smallWindow) MAIN_WINDOW else TOOL_WINDOW
        navigator.openWindowContainer(s.window,TAG)
        navigator.closeWindowContainer(old,TAG)
    }
}

// Standard WindowContainer caption bars own movement, close and minimize.
// The camera HUD, the measured room and cleaning surfaces stay in the Stage.
@Composable
fun HeroControls(s:Session,small:Boolean) {
    BackHandler { s.back() }
    if(small!=s.smallWindow) return
    DisposableEffect(s,small) {
        val id=if(small) TOOL_WINDOW else MAIN_WINDOW
        s.visibleWindow=id
        onDispose { if(s.visibleWindow==id) s.visibleWindow="" }
    }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
        when {
            small -> Dock(s)
            s.inLobby -> {
                val art=ImageBitmap.imageResource(R.drawable.mode_objects)
                Column(horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    LobbyHeader(s)
                    Row(horizontalArrangement=Arrangement.spacedBy(18.dp)) {
                        repeat(3) { ModeCard(s,it,art) }
                    }
                    LobbyActions(s)
                    Gear(s)
                }
            }
            else -> Deck(s)
        }
    }
}

@Composable
fun Reopen(s:Session) {
    val nav=LocalSpatialNavigator.current
    Box(Modifier.size(200.dp,72.dp),contentAlignment=Alignment.Center) {
        if(s.visibleWindow.isEmpty()) Chip("打开 House Hero",true) { nav.openWindowContainer(s.window,TAG) }
    }
}
