package com.hh.sweepscape.content

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator

const val MAP_WINDOW="HeroMap"
const val LOG_WINDOW="HeroLog"

@Composable
fun OpenWindow(map:Boolean) {
    val navigator=LocalSpatialNavigator.current
    Chip(if(map) "独立地图" else "独立记录") {
        navigator.openWindowContainer(if(map) MAP_WINDOW else LOG_WINDOW,"hero")
    }
}

@Composable
fun CompanionWindow(s:Session?,map:Boolean) {
    val navigator=LocalSpatialNavigator.current
    if(s==null || s.page==Page.ROLES) {
        LaunchedEffect(Unit) { navigator.closeWindowContainer() }
        return
    }
    val h=s.hero
    Column(Modifier.fillMaxSize().background(ink).padding(28.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Label(if(map && s.rehearsal) "示例地图" else if(map) "房间地图" else "${h.name} 的家务记录",28,accent,true)
        Strip {
            if(map || !s.room.demo || s.rehearsal) OpenWindow(!map)
            Chip(if(map) "关闭地图" else "关闭记录") { navigator.closeWindowContainer() }
        }
        if(map && (!s.room.demo || s.rehearsal)) {
            Field(s,Area.FLOOR,Modifier.fillMaxWidth().weight(1f),true,true)
            s.revision
            Label(if(s.page==Page.PLAY) "总进度 ${s.round.percent}%    ·    ${s.round.score} 分" else "薄荷绿圆点代表头显位置",19,sub)
        } else if(!map) {
            Label("Lv. ${h.level}   ·   ${h.xp} XP   ·   近 7 天清洁 ${h.week(s.today)} 次",20)
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                if(h.records.isEmpty()) Label("完成家务后在这里回顾",19,sub)
                h.records.forEach { Label(it,18,sub) }
            }
        }
    }
}
