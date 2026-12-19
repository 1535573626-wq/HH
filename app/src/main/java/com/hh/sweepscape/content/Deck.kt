package com.hh.sweepscape.content

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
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

val accent=Color(0xFF51F5FA)
val sub=Color(0xFFB8CFF6)
val ink=Color(0xFF070E22)
val tile=Color(0xFF203255)
val glass=Brush.linearGradient(listOf(Color(0xFA123655),Color(0xF9091128),Color(0xFA211439)))

@Composable
fun Label(name:String,sz:Int=19,c:Color=Color.White,strong:Boolean=false) {
    Text(name,color=c,fontSize=sz.sp,fontWeight=if(strong) FontWeight.Bold else FontWeight.Normal,maxLines=1)
}
@Composable
fun Chip(name:String,on:Boolean=false,action:()->Unit) {
    val shape=RoundedCornerShape(26.dp)
    val source=remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val edge=if(hovered) Color.White else if(on) Color(0xFF9BFFEE) else Color(0xFF516586)
    val top=if(on) Color(0xFFA4FFDC) else if(hovered) Color(0xFF366596) else Color(0xFF2C4368)
    val bottom=if(on) accent else if(hovered) Color(0xFF223E70) else Color(0xFF131F39)
    Box(Modifier.hoverable(source).spatialHoverEffect().clip(shape)
        .background(if(on) Color(0xFF239EAA) else Color(0xFF080F20))
        .clickable(interactionSource=source,indication=null,onClick=action)
        .padding(top=if(pressed) 3.dp else 0.dp,bottom=if(pressed) 0.dp else 3.dp)
        .clip(shape).background(Brush.verticalGradient(listOf(top,bottom)))
        .border(if(hovered) 2.dp else 1.dp,edge,shape).padding(horizontal=16.dp,vertical=10.dp),contentAlignment=Alignment.Center) {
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
    Column(Modifier.size(240.dp,98.dp),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.Center) {
        val shadow=androidx.compose.ui.graphics.Shadow(Color.Black,androidx.compose.ui.geometry.Offset(1f,2f),6f)
        val style=androidx.compose.ui.text.TextStyle(shadow=shadow,fontWeight=FontWeight.Bold)
        Text(if(s.paused) "已暂停" else if(s.holding) "扫头估算" else if(s.page==Page.PLAY && s.practice) "清洁练习" else s.page.label,
            color=Color.White,fontSize=22.sp,style=style)
        Text(clockText(time),color=Color.White,fontSize=35.sp,style=style)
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
            if(s.holding) Label(s.gripHint,14,accent,true)
            else if(s.page==Page.PLAY && s.mask.gap!=null) Label("金环指示漏扫处",14,Color(0xFFFFDF8D),true)
            else if(s.page==Page.PLAY) {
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
    val area=s.mask.surface.area
    val dirt=s.mask.dirt
    val activeTool=s.holding || s.useTracker
    val tool=if(activeTool) Implement.entries[s.implementIndex] else area.recommend(dirt)
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Mini(dirt.previewModel,54,-10f) {}
        Label(dirt.title,18)
        Mini(tool.modelFile(),54,15f) {}
        Label((if(activeTool || s.cloth) "" else "建议") + tool.modelTitle(),18,accent)
        Label("${s.round.score} 分    × ${s.round.combo}",18,sub)
    }
    Strip {
        s.round.masks.forEachIndexed { i,m ->
            Showcase(m.surface.area.name.lowercase(),m.surface.area.title+if(m.left==0) " ✓" else "",i==s.active,119,44) { s.selectMask(i) }
        }
    }
    Strip {
        Chip("暂停") { s.pauseMenu() }
        if(s.simulatedDevice && !s.useTracker) Chip(if(s.preview) "停止演示" else "自动演示",true) {
            s.lift()
            if(s.paused) s.pause()
            s.preview=!s.preview
        }
        Chip(s.realm.title+"  ›") { s.nextTheme() }
        if(s.useTracker) Label("收起后使用追踪器",18,sub)
        else if(s.tool!=null) Label("扫头宽 ${s.widthCm} cm",18,sub)
        else if(!s.simulatedDevice && !s.tracked) Chip("开启徒手清扫",true) { s.request=HAND }
        else if(!s.simulatedDevice) Label("右手捏合清扫",18,sub)
    }
    Strip {
        Chip("收起") { s.compact=true }
        if(!s.useTracker && s.tool==null && s.mask.surface.area==Area.FLOOR && !s.paused)
            Chip("单手工具") { s.compact=true; s.grip(true) }
        if(s.round.remaining<s.round.total) Chip("结束清洁",true) { s.finishCleaning() }
    }
    if(s.usedGrip) Label("单手工具按运动时间估算热量，默认计作练习",17,sub)
    else if(s.practice) Label("徒手练习不计热量、经验和连续天数",17,sub)
    else Label("扫头轨迹约 %.1f m²".format(s.clearedArea),18,accent)
}

@Composable
private fun Setup(s:Session) {
    if(s.toolMenu) {
        val app=androidx.compose.ui.platform.LocalContext.current
        val hasModel=remember { app.assets.list("")?.contains(TOOL_MODEL)==true }
        Label("实物工具  ·  地面",24,accent,true)
        Strip {
            Implement.entries.forEach { device->
                Showcase(device.modelFile(),device.title,s.implementIndex==device.ordinal,161,86) { s.chooseImplement(device) }
            }
        }
        if(s.simulatedDevice || !hasModel) Label(if(s.simulatedDevice) "模拟器无实景相机，使用手选" else "此包不含识别模型，使用手选",17,sub)
        else if(s.request.isEmpty()) {
            Chip("识别扫把或吸尘器") { s.request=CAMERA }
            Label("将工具居中。授权后仅本机分类，不保存图像。",16,sub)
        } else Chip("取消识别") { s.back() }
        Strip {
            Chip("单手估算",!s.useTracker) { s.useTracker=false }
            Chip("PICO 追踪器",s.useTracker) { s.useTracker=true }
        }
        Label(if(s.useTracker) "需物体追踪模式，追踪器固定于扫头中央" else "空手捏合校准，固定角度短距离直推",17,sub)
        if(s.request.isEmpty()) Strip {
            Chip("返回") { s.back() }
            Chip("开始校准",true) { s.startWithTool() }
        }
        return
    }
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
    if(s.tool!=null) {
        Strip {
            Chip("切回练习") { s.tool=null; s.message="" }
            Label("扫头宽 ${s.widthCm} cm   ·   前偏 ${s.offsetCm} cm",18,sub)
        }
    } else {
        val areas=s.room.surfaces.map { it.area }.filter { it.cleanable }.distinct()
        var current by remember { mutableStateOf(s.choices.keys.firstOrNull() ?: Area.FLOOR) }
        val type=s.choices[current]
        Strip {
            for(area in areas) {
                val active=current==area
                val checked=area in s.choices
                Showcase(area.name.lowercase(),if(area==Area.WINDOW) "玻璃" else area.title,checked,112,64,
                    tint=if(active) accent else Color(0xFFA2AFFF)) {
                    if(active && checked && s.choices.size>1) {
                        s.choices=s.choices-area
                        current=s.choices.keys.first()
                    } else {
                        current=area
                        if(!checked) s.choices=s.choices+(area to Dirt.DUST)
                    }
                }
            }
            if(type!=null) {
                val tool=current.recommend(type)
                Showcase(tool.modelFile(),tool.modelTitle(),false,112,64) {
                    if(tool!=null) {
                        s.chooseImplement(tool)
                        s.toolMenu=true
                    } else s.message=if(current==Area.FLOOR) "地面水渍可徒手练习，或手选洗地机" else "开始后，在工具栏开启贴面擦拭"
                }
            }
        }
        Label("${current.title}  ·  ${type?.title.orEmpty()}",17,accent,true)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Dirt.entries.forEach { dirt->
                Showcase(dirt.previewModel,dirt.title,type==dirt,68,54) {
                    s.choices=s.choices+(current to dirt)
                }
            }
        }
        Strip {
            Chip("实物工具") { s.toolMenu=true; s.message="" }
            Chip("手柄校准") { s.configuring=true }
        }
    }
    Strip {
        Chip(if(s.tool!=null || s.simulatedDevice) "开始清洁" else "开始练习",true) { s.start() }
        Chip("重新扫描") { s.askScan(Page.SETUP) }
        if(s.exclusions.isNotEmpty()) Chip("撤销框选") { s.exclusions=s.exclusions.dropLast(1) }
    }
    Label("左图框选禁扫区  ·  再点当前区域可取消",16,sub)
}

@Composable
private fun Design(s:Session) {
    Strip {
        Chip(s.realm.title+"  ›",true) { s.nextTheme() }
        Label("100%",17,accent,true)
        if(s.room.shell!=null) Chip(if(s.shellVisible) "主题窗景" else "扫描墙面",s.shellVisible) { s.toggleShell() }
        Chip("试摆",true) { s.compact=true }
    }
    if(s.layout.isEmpty()) Label("未识别到可试摆的家具",20)
    else {
        Strip {
            val item=s.layout[s.selected]
            Chip("‹  上一件") { s.selected=(s.selected+s.layout.size-1)%s.layout.size }
            val name=if(item.area==Area.TABLE) "桌子" else item.area.title
            Label("$name ${s.selected+1}/${s.layout.size}" + if(s.room.furniture.none { it.area==item.area }) " · 示例" else "",20,accent,true)
            Chip("下一件  ›") { s.selected=(s.selected+1)%s.layout.size }
        }
        Strip {
            Chip("向左") { s.nudge(-.25f,0f) }
            Chip("向右") { s.nudge(.25f,0f) }
            Chip("向前") { s.nudge(0f,-.25f) }
            Chip("向后") { s.nudge(0f,.25f) }
            Chip("转 90°") {
                val item=s.layout[s.selected]
                s.preview(s.selected,Point(item.x,item.z),true)
                s.drop(true)
            }
        }
        Label("看向家具，右捏提起，左捏转向，松右手放下",19,sub)
        Strip {
            Chip(s.planTitle+"  ›") { s.nextPlan() }
            Chip("保存方案",true) { s.requestSave() }
            Chip("载入") { s.restore() }
            if(s.canSetTarget) Chip("整理目标") { s.dialog=Dialog.REPLACE_IDEAL }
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
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(if(s.page==Page.SETUP) 10.dp else 16.dp)) {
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
    if(s.request.isEmpty()) Strip {
        Chip("扫描房间",true) { s.request=SPACE }
        if(s.canRehearse) Chip("用示例地图练习") { s.rehearse() }
        if(s.reuse) Chip("沿用当前地图") { s.reuseRoom() }
    } else Label(if(s.scanning) "正在扫描…" else "等待空间权限…",21,accent)
}

@Composable
private fun Settings(s:Session) {
    Strip {
        for(i in 0..2) Chip("房间 ${i+1}",i==s.roomSlot) { s.selectRoom(i) }
        Chip("重新扫描房间",true) { s.askScan() }
    }
    Strip {
        Chip("大厅音乐",s.music) { s.toggleEffects("music") }
        Chip("光效过渡",s.themeFade) { s.toggleEffects("fade") }
        Chip("换景手势",s.themeSwipe) { s.toggleEffects("swipe") }
        Chip("低头回顾",s.recapBody) { s.toggleEffects("recapBody") }
        Chip("收工音效",s.recapSound) { s.toggleEffects("recapSound") }
    }
    Chip(if(s.fullFloor) "作业视野 · 全地面透视" else "作业视野 · 旋钮调节",s.fullFloor) { s.toggleFloor() }
    Chip("切换角色") { s.changePage(Page.ROLES) }
    Chip(if(s.showGlove) "隐藏手套光甲" else "显示手套光甲",s.showGlove) { s.toggleGlove() }
    Chip(if(s.tracked) "关闭手势" else "启用手势",s.tracked) {
        if(s.tracked) { s.tracked=false; s.message="" } else s.request=HAND
    }
    Label("全地面透视在清洁和整理中保留完整地面，旋钮调节可切换沉浸度。",18,sub)
    Label("清洁与整理前请调低沉浸度。角色资料只保存在这台设备上。",18,sub)
}

@Composable
private fun Modal(s:Session) {
    val activity=LocalActivity.current
    Column(Modifier.width(710.dp).clip(RoundedCornerShape(38.dp)).background(glass)
        .border(2.dp,sub.copy(.35f),RoundedCornerShape(38.dp)).padding(42.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(24.dp)) {
        when(s.dialog) {
            Dialog.REPLACE_IDEAL -> {
                Label(if(s.design) "把试摆方案设为整理目标？" else "用这次扫描更新理想房间？",29,Color.White,true)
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
                Label("${s.page.label}  ·  已暂停",30,Color.White,true)
                val covered=!s.design && s.coverage>50
                if(covered) Label("向左转动旋钮，恢复透视后继续",18,accent)
                Strip {
                    if(!covered) Chip("继续",true) { s.resumeMode() }
                    if(s.hasProgress && !s.design) Chip("结束并总结") {
                        if(s.page==Page.PLAY) s.finishCleaning() else s.finishSorting()
                    }
                    Chip("退出模式") { s.leaveMode() }
                }
            }
            Dialog.DISCARD -> {
                Label(if(s.design) "保存到${s.planTitle}？" else "放弃本次未结算进度？",28,Color.White,true)
                Strip {
                    Chip("取消") { s.dialog=Dialog.LEAVE }
                    if(s.design) Chip("保存并退出",true) { s.requestSave(exit=true) }
                    Chip("放弃并退出") { s.leaveMode(true) }
                }
            }
            Dialog.OVERWRITE,Dialog.OVERWRITE_AND_EXIT -> {
                Label("替换${s.roomTitle}的${s.planTitle}？",28,Color.White,true)
                Label("此方案已有存档。取消后可以另选空位保存。",19,sub)
                Strip {
                    Chip("取消",true) { s.back() }
                    Chip("确认替换") { s.confirmOverwrite() }
                }
            }
            Dialog.HOLIDAY -> Festival.on(s.today)?.let { event->
                HeroModel(s.hero.face,event.glove,178)
                Label("${event.title}快乐，${s.hero.name}！",28,Color(event.glove.tint),true)
                Label("今日登录礼「${event.glove.title}」套装和手套已加入衣柜。",20)
                Strip {
                    Chip("稍后再试") { s.dialog=null }
                    Chip("立即装备",true) { s.equip(event.glove); s.dialog=null }
                }
            }
            Dialog.ENCOURAGE -> {
                HeroModel(s.hero.face,s.hero.glove,154)
                Label(if(s.earned>0) "Lv. ${s.hero.level}    +${s.earned} XP" else "今天也迈出了一步",24,accent,true)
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
                Label("旋钮  ${s.coverage}%",20,accent,true)
            }
        } else Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
            s.revision
            if(s.design) {
                Box(Modifier.background(ink,RoundedCornerShape(16.dp)).padding(8.dp)) {
                    Label(s.pick?.let { if(s.canPlace(it.index,it.landing(s.layout[it.index]))) "可放置   ·   松开右手确认" else "无法放置   ·   移向空地" }
                        ?: when {
                            s.layout.isEmpty() -> "未找到可试摆的家具，请重新扫描"
                            s.request==EYE -> "请在系统授权眼动，仅用于当前选中"
                            s.gaze>=0 -> "已选中  ${s.layout[s.gaze].area.title}   ·   右捏提起   左捏旋转"
                            else -> (if(s.eyeActive) "眼动" else "头向")+"  ·  看向家具，亮起后右手捏合  ·  请原地试摆"
                        },18,accent)
                }
            } else if(s.page==Page.ORGANIZE) {
                Label(when {
                    s.coverage>50 -> "先左旋头显旋钮，确认看清实际环境"
                    s.coverage==0 -> "右旋少许以显示归位引导"
                    else -> "核对实物与蓝框，确认可安全移动后归位，再复扫验证"
                },18,accent,true)
            } else if(s.page==Page.PLAY && (s.coverage>50 || s.coverage==0)) {
                Label(if(s.coverage==0) "纯透视中，右旋少许以显示污渍" else "清洁已暂停，请左旋至 50% 以下",18,accent,true)
            } else if(s.playing && s.cloth) {
                Label("右手掌心靠近已扫描表面，抬起即停。先确认表面安全。",17,accent)
            } else if(s.playing && s.useTracker) {
                Label(s.trackerHint,18,accent,true)
            } else if(s.playing && s.holding) {
                Strip {
                    Chip(s.toolNames[s.implementIndex]) {
                        s.chooseImplement(Implement.entries[(s.implementIndex+1)%s.toolNames.size])
                        s.grip(true)
                    }
                    Chip("${s.gripHand}手握杆") { s.rightGrip=!s.rightGrip; s.grip(true) }
                    Chip("−") { s.widthCm=(s.widthCm-2).coerceAtLeast(12) }
                    Label("扫头 ${s.widthCm} cm",18)
                    Chip("＋") { s.widthCm=(s.widthCm+2).coerceAtMost(60) }
                    Chip("校准") { s.grip(true) }
                }
            } else if(s.playing && !s.simulatedDevice && s.round.remaining==s.round.total) {
                Box(Modifier.clip(RoundedCornerShape(18.dp)).background(ink.copy(.92f))
                    .padding(horizontal=18.dp,vertical=6.dp)) {
                    Label(when {
                        s.tool!=null -> "扫头贴地，按住右手柄侧握键直推"
                        !s.tracked -> "开启徒手清扫，或展开控制台拖动地图"
                        !s.handReady -> "请让头显看见右手，指向地面"
                        else -> "先松开食指和拇指，瞄准污渍后捏合扫动"
                    },18)
                }
            }
            Strip {
                Chip(if(s.design) "布局" else if(s.page==Page.ORGANIZE) "返回对比" else "展开控制台") { s.grip(false); if(s.cloth) s.enableCloth(false); s.compact=false }
                if(s.page==Page.PLAY && s.useTracker) {
                    if(s.playing) Chip("贴地校准",true) { s.calibrateTracker() }
                    Chip("转练习") { s.useTracker=false; s.lift(); s.assisted=true }
                } else if(s.page==Page.PLAY && !s.simulatedDevice && s.tool==null && !s.tracked)
                    Chip(if(s.request==HAND) "等待授权" else "开启徒手清扫",true) { s.request=HAND }
                if(s.playing && !s.simulatedDevice && s.mask.surface.area!=Area.FLOOR && s.tracked)
                    Chip(if(s.cloth) "切回练习" else "贴面擦拭",s.cloth) { s.enableCloth(!s.cloth) }
                if(!s.useTracker && s.playing && s.tracked && s.tool==null && s.mask.surface.area==Area.FLOOR && !s.simulatedDevice)
                    Chip(if(s.holding) "徒手练习" else "单手工具",!s.holding) { s.grip(!s.holding) }
                if(!s.useTracker && s.playing && s.simulatedDevice && !s.preview && s.mask.surface.area==Area.FLOOR)
                    Chip("试扫一条") { s.singlePass=true; s.preview=true }
                if(!s.useTracker && s.page==Page.PLAY && s.simulatedDevice) Chip(if(s.preview) "停止演示" else "自动演示") {
                    if(s.paused) s.pause()
                    s.lift()
                    s.preview=!s.preview
                }
                if(s.design) {
                    if(!s.tracked) Chip("开启手势") { s.request=HAND }
                    if(!s.eyeAllowed) Chip("开启眼控",true) { s.request=EYE }
                    if(s.tracked && s.eyeAllowed) Chip(s.realm.title+"  ›") { s.nextTheme() }
                    Chip("保存") { s.requestSave() }
                    Chip("暂停") { if(s.request.isNotEmpty()) s.back(); s.pauseMenu() }
                }
                else if(s.page==Page.ORGANIZE) {
                    Chip("暂停") { s.pauseMenu() }
                    Chip(if(s.arrangement.example) "模拟归位复扫" else "复扫验证",true) {
                    s.compact=false
                    s.rescanArrangement()
                    }
                }
                else {
                    Chip("暂停") { s.pauseMenu() }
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
        if(s.scanning) {
            val progress=s.scanTicks/(s.scanDuration*4f)
            s.scanFloor?.let { floor->
                Column(Modifier.align(Alignment.Center).width(386.dp).clip(RoundedCornerShape(26.dp))
                    .background(ink.copy(.90f)).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Label(if(s.scanTicks<32) "01    房间轮廓" else "02    识别家具",20,accent,true)
                    ScanOutline(floor)
                    Label("已扫范围   %.1f × %.1f m".format(floor.width,floor.depth),17,sub)
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).width(720.dp).clip(RoundedCornerShape(34.dp))
                .background(glass).padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp),
                horizontalAlignment=Alignment.CenterHorizontally) {
                Strip {
                    Label("扫描房间    ${s.scanDuration-s.scanTicks/4}s",23,Color.White,true)
                    Label("已接收 ${s.scanMeshes.size} 块网格",18,accent)
                    Chip("取消") { s.back() }
                    if(s.scanTicks>=32 && s.scanFloor!=null && progress<1f) Chip("完成扫描",true) { s.finishRequested=true }
                }
                Box(Modifier.fillMaxWidth().height(6.dp).background(tile)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(accent))
                }
                Label(s.message,19,sub)
            }
            return@Box
        }
        if(s.dialog!=null) Modal(s)
        else if(s.page==Page.RESULT) Results(s)
        else if(s.page==Page.STATS) History(s)
        else if(s.page==Page.LOBBY) {
            if(s.environments) Environment(s)
        } else if(!s.compact) {
            val shape=RoundedCornerShape(38.dp,38.dp,38.dp,12.dp)
            val panel=Modifier.clip(shape).background(glass).border(1.dp,sub.copy(.45f),shape)
            Column(Modifier.fillMaxWidth().height(622.dp).then(panel).padding(34.dp),
                verticalArrangement=Arrangement.SpaceBetween,horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Chip(if(s.request.isEmpty()) "‹  返回" else "取消") { s.back() }
                    when(s.page) {
                        Page.STATS -> OpenWindow(false)
                        Page.DESIGN,Page.ORGANIZE -> Strip { Chip("暂停") { s.pauseMenu() }; OpenWindow(true) }
                        Page.PLAY,Page.SETUP -> OpenWindow(true)
                        else -> Unit
                    }
                    Label((if(s.rehearsal) "示例地图   ·   " else "")+s.page.label,24,sub,true)
                }
                when(s.page) {
                    Page.ROLES -> Roles(s)
                    Page.CREATE -> Create(s)
                    Page.SCAN -> Scan(s)
                    Page.SETTINGS -> Settings(s)
                    Page.STATS -> Unit
                    Page.PLAY,Page.SETUP,Page.DESIGN -> Studio(s)
                    Page.RESULT -> Unit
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
        if(s.singlePass && s.simulatedDevice && !s.useTracker) {
            s.singlePass=false
            val origin=s.user
            val rad=Math.toRadians(s.heading.toDouble())
            val mask=s.mask
            s.lift()
            for(i in 0..60) {
                if(!s.playing || mask!==s.mask || !s.preview) break
                val d=.21f+i*.041f
                val f=mask.surface
                s.sweep(f.uv(origin.x+d*kotlin.math.sin(rad).toFloat(),f.y,origin.z-d*kotlin.math.cos(rad).toFloat()))
                delay(28)
            }
            s.lift()
            s.preview=false
            return@LaunchedEffect
        }
        while(s.playing && s.preview && s.simulatedDevice && !s.useTracker) {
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
