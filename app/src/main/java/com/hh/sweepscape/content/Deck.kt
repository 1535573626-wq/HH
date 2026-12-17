package com.hh.sweepscape.content

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import kotlinx.coroutines.delay
import kotlin.math.ceil

val accent=Color(0xFF9FDDFF)
val sub=Color(0xFFB6C8DF)
val ink=Color(0xFF0C162A)
val tile=Color(0xFF35455E)
val glass=Brush.linearGradient(listOf(Color(0xEE384B62),Color(0xF2172034),Color(0xF0252B42)))

@Composable
fun Label(name:String,sz:Int=19,c:Color=Color.White,strong:Boolean=false) {
    Text(name,color=c,fontSize=sz.sp,fontWeight=if(strong) FontWeight.Bold else FontWeight.Normal,maxLines=1)
}
@Composable
fun Chip(name:String,on:Boolean=false,action:()->Unit) {
    Box(Modifier.clip(RoundedCornerShape(24.dp)).background(if(on) accent else tile)
        .border(1.dp,Color.White.copy(.23f),RoundedCornerShape(24.dp)).clickable(onClick=action).padding(horizontal=16.dp,vertical=11.dp),contentAlignment=Alignment.Center) {
        Label(name,19,if(on) ink else Color.White,on)
    }
}
@Composable
fun Strip(content:@Composable RowScope.()->Unit) {
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically,content=content)
}

@Composable
fun Timer(s:Session) {
    if(s.page!=Page.PLAY && s.page!=Page.ORGANIZE) { Spacer(Modifier.size(240.dp,98.dp)); return }
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(s.page,s.paused) { while(true) { time=s.elapsedSeconds(); delay(250) } }
    Row(Modifier.size(240.dp,98.dp).clip(RoundedCornerShape(26.dp)).background(ink.copy(.92f)).padding(14.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {
        GloveBadge(s.hero.glove)
        Column {
            Label(if(s.paused) "已暂停" else if(s.page==Page.PLAY && s.practice) "清洁练习" else s.page.label,17,sub,true)
            Label(clockText(time),28,accent,true)
        }
    }
}
@Composable
fun Radar(s:Session) {
    if(s.page!=Page.PLAY && !s.design && s.page!=Page.ORGANIZE) {
        Spacer(Modifier.size(232.dp,264.dp))
        return
    }
    s.revision
    Column(Modifier.size(232.dp,264.dp).clip(RoundedCornerShape(26.dp)).background(ink.copy(.90f))
        .border(1.dp,accent.copy(.65f),RoundedCornerShape(26.dp)).padding(14.dp),
        verticalArrangement=Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Label(if(s.rehearsal) "示例地图" else if(s.simulatedDevice) "模拟地图" else "房间地图",17,sub,true)
            if(s.page==Page.PLAY) Label("${s.round.percent}%",19,accent,true)
        }
        Field(s,Area.FLOOR,Modifier.fillMaxWidth().height(154.dp),true,true)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            if(s.page==Page.PLAY) {
                Label(s.mask.surface.area.title,17)
                Label("× ${s.round.combo}  连击",17,accent)
            } else Label(s.page.label,17)
        }
    }
}

@Composable
private fun Play(s:Session) {
    s.revision
    Label("${s.round.percent}%   已清除",36,accent,true)
    Box(Modifier.width(450.dp).height(8.dp).background(tile)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(s.round.percent/100f).background(accent))
    }
    Label("${s.mask.dirt.title}   ·   建议${s.mask.dirt.tool}    ·    ${s.round.score} 分    × ${s.round.combo}",21)
    Strip {
        s.round.masks.forEachIndexed { i,m ->
            Chip(m.surface.area.title+if(m.left==0) " ✓" else "",i==s.active) { s.selectMask(i) }
        }
    }
    Strip {
        Chip(if(s.paused) "继续" else "暂停",s.paused) { s.pause() }
        if(s.simulatedDevice) Chip(if(s.preview) "停止演示" else "自动演示",true) {
            s.lift()
            if(s.paused) s.pause()
            s.preview=!s.preview
        }
        if(s.tool!=null) Label("扫头宽 ${s.widthCm} cm",18,sub)
        else if(!s.simulatedDevice) Label("手柄射线练习",18,sub)
    }
    Strip {
        Chip("收起") { s.compact=true }
        if(s.round.remaining<s.round.total) Chip("结束清洁",true) { s.finishCleaning() }
    }
    if(s.practice) Label("练习清扫不计热量、经验和连续天数",17,sub)
    else Label("扫头轨迹约 %.1f m²".format(s.clearedArea),18,accent)
}

@Composable
private fun Setup(s:Session) {
    if(s.configuring) {
        Label("扫头校准   ·   实验功能",25,accent,true)
        Label("仅用于右手柄和扫头相对位置固定的情况。",18)
        Label("手柄指向前方，放平扫头，再记录贴地高度。",18,sub)
        Strip {
            Chip("−") { s.widthCm=(s.widthCm-2).coerceAtLeast(12) }
            Label("扫头宽   ${s.widthCm} cm")
            Chip("＋") { s.widthCm=(s.widthCm+2).coerceAtMost(60) }
        }
        Strip {
            Chip("后移") { s.offsetCm=(s.offsetCm-5).coerceAtLeast(-50) }
            Label("向前偏移   ${s.offsetCm} cm")
            Chip("前移") { s.offsetCm=(s.offsetCm+5).coerceAtMost(120) }
        }
        Label("按 ${s.hero.weight} kg 估算活动，可在个人主页调整",17,sub)
        Chip("记录高度并选用地面灰尘",true) { s.calibrate() }
        return
    }
    Strip {
        Label(if(s.tool==null) "选择要清洁的地方" else "地面灰尘",25,Color.White,true)
        Chip(if(s.tool==null) "扫头校准" else "切回练习",s.tool!=null) {
            if(s.tool==null) s.configuring=true else { s.tool=null; s.message="" }
        }
    }
    if(s.tool!=null) Label("扫头宽 ${s.widthCm} cm   ·   前偏 ${s.offsetCm} cm",18,sub)
    else for(a in Area.entries.filter { it.cleanable }) {
        val type=s.choices[a]
        Strip {
            if(s.room.surfaces.none { it.area==a }) Label("    ${a.title}    ·    尚未识别",19,sub)
            else {
                Chip(if(type==null) "＋ "+a.title else "✓ "+a.title,type!=null) {
                    s.choices=if(type==null) s.choices+(a to Dirt.DUST) else if(s.choices.size>1) s.choices-a else s.choices
                }
                if(type!=null) {
                    Chip(type.title+"  ›") { s.choices=s.choices+(a to Dirt.entries[(type.ordinal+1)%Dirt.entries.size]) }
                    Label("建议"+type.tool,18,sub)
                }
            }
        }
    }
    Strip {
        Chip(if(s.tool!=null || s.simulatedDevice) "开始清洁" else "开始练习",true) { s.start() }
        Chip("重新扫描") { s.askScan(Page.SETUP) }
        if(s.exclusions.isNotEmpty()) Chip("撤销框选") { s.exclusions=s.exclusions.dropLast(1) }
    }
    Label("在左图拖出方框，排除未识别的家具和禁扫区。",17,sub)
}

@Composable
private fun Design(s:Session) {
    Strip {
        Chip(s.realm.title+"  ›",true) { s.nextTheme() }
        Chip(if(s.coverage==0) "全景预览" else "恢复透视") { s.turn(if(s.coverage==0) 100 else 0) }
        Chip("收起") { s.compact=true }
    }
    if(s.layout.isEmpty()) Label("未识别到可移动的桌面或沙发",20)
    else {
        Strip { s.layout.forEachIndexed { i,it-> Chip(it.area.title + if(s.room.furniture.none { f->f.area==it.area }) " · 示例" else "",i==s.selected) { s.selected=i } } }
        Strip {
            Chip("向左") { s.nudge(-.25f,0f) }
            Chip("向右") { s.nudge(.25f,0f) }
            Chip("向前") { s.nudge(0f,-.25f) }
            Chip("向后") { s.nudge(0f,.25f) }
        }
        Label("拖动小图，或右手瞄准家具底部捏合移动",19,sub)
        Strip {
            Chip("保存方案",true) { s.save() }
            Chip("载入") { s.restore() }
            Chip("还原") { s.layout=s.baseline; s.message="已恢复初始布局" }
        }
    }
    Label("请原地预览   ·   现实家具仍在原位",17,sub)
}

@Composable
private fun Studio(s:Session) {
    Row(Modifier.fillMaxWidth().height(408.dp),horizontalArrangement=Arrangement.spacedBy(36.dp),verticalAlignment=Alignment.CenterVertically) {
        Field(s,if(s.page==Page.PLAY) s.mask.surface.area else Area.FLOOR,
            Modifier.size(364.dp,336.dp).clip(RoundedCornerShape(24.dp)),true)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            when(s.page) {
                Page.PLAY -> Play(s)
                Page.DESIGN -> Design(s)
                else -> Setup(s)
            }
        }
    }
}

@Composable
private fun Scan(s:Session) {
    Label(when(s.scanFrom) { Page.CREATE -> "要为 ${s.name} 扫描地图吗？"; Page.ORGANIZE -> "复扫房间"; else -> "定位房间" },32,Color.White,true)
    Label(when {
        s.heroes.isEmpty() -> "第一位英雄需要先完成房间扫描"
        s.reuse -> "可以沿用当前房间，也可以扫描新房间"
        s.room.demo -> "本次启动还没有定位，请重新确认地面和家具"
        else -> "扫描完成后，所有角色共用新地图"
    },21,accent)
    Label("请站在空旷处，允许空间权限后，原地环顾四周。",20,sub)
    if(s.scanning) {
        var progress by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) { repeat(70) { delay(100); progress=(it+1)/70f } }
        Box(Modifier.width(440.dp).height(8.dp).clip(RoundedCornerShape(8.dp)).background(tile)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(accent))
        }
    }
    if(s.request.isEmpty()) Strip {
        Chip("扫描房间",true) { s.request=SPACE }
        if(s.canRehearse) Chip("用示例地图练习") { s.rehearse() }
        if(s.reuse) Chip("沿用当前地图") { s.reuseRoom() }
    } else Label(if(s.scanning) "正在扫描…" else "等待空间权限…",21,accent)
}

@Composable
private fun Settings(s:Session) {
    Chip("重新扫描房间",true) { s.askScan() }
    Chip("切换角色") { s.changePage(Page.ROLES) }
    Chip(if(s.tracked) "关闭手势" else "启用手势",s.tracked) {
        if(s.tracked) { s.tracked=false; s.message="" } else s.request=HAND
    }
    Label("大厅和设计模式下，左手捏合向右拉动换景，右摇杆左右调节覆盖率。",18,sub)
    Label("清洁与整理自动恢复透视。角色资料只保存在这台设备上。",18,sub)
}

@Composable
private fun Modal(s:Session) {
    val activity=LocalActivity.current
    Column(Modifier.width(710.dp).clip(RoundedCornerShape(38.dp)).background(glass)
        .border(2.dp,sub.copy(.35f),RoundedCornerShape(38.dp)).padding(42.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(24.dp)) {
        when(s.dialog) {
            Dialog.REPLACE_IDEAL -> {
                Label("用这次扫描更新理想房间？",29,Color.White,true)
                Label("之前保存的家具位置会被替换。",20,sub)
                Strip {
                    Chip("取消") { s.dialog=null }
                    Chip("确认更新",true) { s.saveIdeal() }
                }
            }
            Dialog.EXIT -> {
                Label("要退出 House Hero 吗？",30,Color.White,true)
                Strip {
                    Chip("取消") { s.dialog=null }
                    Chip("退出",true) { activity?.finishAndRemoveTask() }
                }
            }
            Dialog.LEAVE -> {
                Label("清洁已暂停",30,Color.White,true)
                Label("离开会放弃这次进度，也可以现在结算。",20,sub)
                Strip {
                    Chip("继续清洁",true) { s.dialog=null; s.pause() }
                    if(s.round.remaining<s.round.total) Chip("结算") { s.finishCleaning() }
                    Chip("放弃本局") { s.changePage(Page.LOBBY) }
                }
            }
            Dialog.HOLIDAY -> Festival.on(s.today)?.let { event->
                GloveBadge(event.glove,98)
                Label("${event.title}快乐，${s.hero.name}！",28,Color(event.glove.tint),true)
                Label("今日登录礼「${event.glove.title}」手套已加入你的收藏。",20)
                Strip {
                    Chip("稍后再试") { s.dialog=null }
                    Chip("立即装备",true) { s.equip(event.glove); s.dialog=null }
                }
            }
            Dialog.ENCOURAGE -> {
                Brand(70)
                Text(s.encouragement,color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Bold)
                Chip("回到大厅",true) { s.back() }
            }
            null -> Unit
        }
    }
}

@Composable
fun Dock(s:Session) {
    Box(Modifier.size(644.dp,106.dp),contentAlignment=Alignment.Center) {
        if(!s.compact || s.dialog!=null) return@Box
        if(s.page==Page.LOBBY) Box(Modifier.fillMaxSize()
            .background(ink).padding(horizontal=16.dp,vertical=6.dp),contentAlignment=Alignment.Center) {
            Strip {
                Chip("返回大厅") { s.compact=false }
                Chip(s.realm.title+"  ›",true) { s.nextTheme() }
                Dial(s)
                Chip("恢复透视") { s.turn(0); s.compact=false }
            }
        } else Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
            s.revision
            if(s.playing && !s.simulatedDevice && s.round.remaining==s.round.total) {
                Box(Modifier.clip(RoundedCornerShape(18.dp)).background(ink.copy(.92f))
                    .padding(horizontal=18.dp,vertical=6.dp)) {
                    Label(if(s.tool==null) "按住右手柄侧握键，瞄准污渍扫动" else "扫头贴地，按住右手柄侧握键直推",18)
                }
            }
            Strip {
                Chip(if(s.page==Page.ORGANIZE) "返回对比" else "展开控制台") { s.compact=false }
                if(s.page==Page.PLAY && s.simulatedDevice) Chip(if(s.preview) "停止演示" else "自动演示") {
                    if(s.paused) s.pause()
                    s.lift()
                    s.preview=!s.preview
                }
                if(s.design) Chip("恢复透视") { s.turn(0) }
                else if(s.page==Page.ORGANIZE) Chip(if(s.arrangement.example) "模拟归位复扫" else "复扫验证",true) {
                    s.compact=false
                    s.rescanArrangement()
                }
                else {
                    Chip(if(s.paused) "继续" else "暂停") { s.pause() }
                    s.revision
                    if(s.round.remaining<s.round.total) Chip("结束清洁",true) { s.finishCleaning() }
                }
            }
        }
    }
}

@Composable
fun Deck(s:Session) {
    Box(Modifier.size(1024.dp,704.dp),contentAlignment=Alignment.Center) {
        if(s.dialog!=null) Modal(s)
        else if(s.page==Page.LOBBY) {
            if(s.environments) Environment(s)
        } else if(!s.compact) {
            val shape=RoundedCornerShape(46.dp)
            val panel=Modifier.clip(shape).background(glass).border(1.dp,sub.copy(.45f),shape)
            Column(Modifier.fillMaxWidth().height(622.dp).then(panel).padding(34.dp),
                verticalArrangement=Arrangement.SpaceBetween,horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    if(s.page==Page.RESULT) Strip { Brand(36); Label("House Hero",23,Color.White,true) }
                    else Chip(if(s.request.isEmpty()) "‹  返回" else "取消") { s.back() }
                    when(s.page) {
                        Page.STATS -> OpenWindow(false)
                        Page.DESIGN,Page.PLAY,Page.SETUP,Page.ORGANIZE -> OpenWindow(true)
                        else -> Unit
                    }
                    Label((if(s.rehearsal) "示例地图   ·   " else "")+s.page.label,24,sub,true)
                }
                when(s.page) {
                    Page.ROLES -> Roles(s)
                    Page.CREATE -> Create(s)
                    Page.SCAN -> Scan(s)
                    Page.SETTINGS -> Settings(s)
                    Page.STATS -> History(s)
                    Page.PLAY,Page.SETUP,Page.DESIGN -> Studio(s)
                    Page.RESULT -> Results(s)
                    Page.ORGANIZE -> Organize(s)
                    Page.LOBBY -> Unit
                }
                Label(s.message,18,sub)
            }
        }
    }
}

@Composable
fun Demo(s:Session) {
    LaunchedEffect(s.preview,s.round) {
        if(!s.preview) return@LaunchedEffect
        while(s.playing && s.preview && s.simulatedDevice) {
            val mask=s.mask
            val lanes=ceil(mask.surface.depth/.43f).toInt()
            val steps=ceil(mask.surface.width/.15f).toInt()
            outer@ for(j in 0 until lanes) for(i in 0..steps) {
                if(!s.playing || mask!=s.mask || !s.preview) break@outer
                val x=if(j%2==0) i else steps-i
                s.sweep(Point(x.toFloat()/steps,(j+.5f)/lanes))
                delay(18)
            }
        }
    }
}
