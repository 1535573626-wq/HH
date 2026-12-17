package com.hh.sweepscape.content

import androidx.compose.foundation.*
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

private val accent=Color(0xFF6BFFDB)
private val sub=Color(0xFFA5C8D6)
private val ink=Color(0xFF081625)
private val surface=Color(0xF5112033)

@Composable
private fun Label(name:String,sz:Int=19,c:Color=Color.White,strong:Boolean=false) {
    Text(name,color=c,fontSize=sz.sp,fontWeight=if(strong) FontWeight.Bold else FontWeight.Normal,maxLines=1)
}
@Composable
private fun Chip(name:String,on:Boolean=false,action:()->Unit) {
    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if(on) accent else Color(0xFF263D53))
        .clickable(onClick=action).padding(horizontal=16.dp,vertical=11.dp),contentAlignment=Alignment.Center) {
        Label(name,19,if(on) ink else Color.White,on)
    }
}
@Composable
private fun Strip(content:@Composable RowScope.()->Unit) {
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically,content=content)
}
@Composable
fun Radar(s:Session) {
    s.revision
    Column(Modifier.width(232.dp).clip(RoundedCornerShape(26.dp)).background(ink.copy(.90f))
        .border(1.dp,accent.copy(.65f),RoundedCornerShape(26.dp)).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Label(if(s.room.demo) "SIM   /   模拟" else "MR   /   实景",16,sub,true)
            Label("${s.round.percent}%",19,accent,true)
        }
        Field(s,Area.FLOOR,Modifier.fillMaxWidth().height(154.dp),true,true)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Label(if(s.design) "布局预览" else s.mask.surface.area.title,17)
            Label(if(s.paused) "暂停" else "× ${s.round.combo}  连击",17,accent)
        }
    }
}
@Composable
private fun Themes(s:Session) {
    Strip {
        Realm.entries.forEach { realm -> Chip(realm.title,realm==s.realm) { s.switchTheme(realm) } }
        Chip(if(s.tracked) "左捏右划" else "启用手势",s.tracked) {
            if(s.tracked) s.tracked=false else s.request=HAND
        }
    }
}
@Composable
private fun Play(s: Session) {
    s.revision
    if(s.complete) {
        Label("本局完成    + ${s.round.score} 分",38,accent,true)
        Label("最高连击  × ${s.round.peak}    ·    手柄活动 ${s.round.activeMs/1000}s    ·    估算 ${s.calorie} kcal",20)
        Label("推拉动作可能用到肩部与前臂  ·  非肌电测量",18,sub)
        if(s.room.demo || s.assisted) Label("演示部分不计热量",18,sub)
        Chip("再来一局",true) { s.start() }
        return
    }
    Label("${s.round.percent}%   已清除",36,accent,true)
    Box(Modifier.width(450.dp).height(7.dp).background(Color(0xFF33495A))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(s.round.percent/100f).background(accent))
    }
    Label("${s.mask.dirt.title}   /   建议${s.mask.dirt.tool}    ·    ${s.round.score} 分    × ${s.round.combo}",21)
    Strip {
        s.round.masks.forEachIndexed { i,m ->
            Chip(m.surface.area.title+if(m.left==0) " ✓" else "",i==s.active) { s.selectMask(i) }
        }
    }
    Strip {
        Chip(if(s.paused) "继续" else "暂停",s.paused) { s.paused=!s.paused; s.lift(); s.preview=false }
        if(s.room.demo) Chip(if(s.preview) "停止演示" else "自动演示",true) {
            s.lift(); s.paused=false; s.preview=!s.preview
        }
        Chip(if(s.project) "扫头投影" else "手柄射线",s.controller) {
            s.project=!s.project; s.lift()
            s.message=if(s.project) "地面按右手柄正下方投影  ·  侧握键启用" else "按住右侧握键，指向污渍清扫"
        }
        Chip("收起") { s.compact=true }
    }
}
@Composable
private fun Setup(s:Session) {
    Strip {
        Chip("扫描房间",true) { if(!s.scanning) s.request=SPACE }
        Chip("模拟房间") { if(!s.scanning) s.start(Room.studio()) }
        Chip("开始新局") { if(!s.scanning) s.start() }
    }
    s.room.surfaces.forEach { zone ->
        val a=zone.area
        val type=s.choices[a]
        Strip {
            Chip(if(type==null) "＋ "+a.title else "✓ "+a.title,type!=null) {
                s.choices=if(type==null) s.choices+(a to Dirt.MUD) else if(s.choices.size>1) s.choices-a else s.choices
            }
            if(type!=null) {
                Chip(type.title+"  ›") { s.choices=s.choices+(a to Dirt.entries[(type.ordinal+1)%Dirt.entries.size]) }
                Label("建议"+type.tool,18,sub)
            }
        }
    }
}
@Composable
private fun Design(s:Session) {
    Strip {
        Label("房间试摆",28,accent,true)
        if(!s.room.demo) Chip(if(s.immersive) "退出全景" else "原地全景预览",s.immersive) {
            if(s.realm==Realm.CLEAR) s.switchTheme(Realm.ASTRAL)
            s.immersive=!s.immersive
            s.message="仅原地预览  ·  虚拟布局与实物位置可能不同"
        }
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
}
@Composable
private fun History(s:Session) {
    val badge=when(s.weekCount) {
        7 -> "满勤之星"
        in 3..6 -> "清扫达人"
        in 1..2 -> "初次点亮"
        else -> "完成实景清洁点亮徽章"
    }
    Label("近 7 天  ·  ${s.weekCount} 天实景    /    $badge",23,accent,true)
    Strip {
        Chip("−") { s.weigh(-1) }
        Label("体重  ${s.weight} kg")
        Chip("＋") { s.weigh(1) }
    }
    Label("中等强度吸尘参考 3 MET  ·  可能参与：肩部、前臂",17,sub)
    if(s.records.isEmpty()) Label("完成第一局后会在这里留下记录",18,sub)
    else Column(Modifier.height(132.dp).verticalScroll(rememberScrollState())) {
        s.records.forEach { Label(it,16) }
    }
}

@Composable
fun Deck(s:Session) {
    Box(Modifier.size(958.dp,578.dp),contentAlignment=Alignment.TopCenter) {
        if(s.compact) {
            Strip {
                Chip("展开控制台") { s.compact=false }
                Chip(s.realm.title+"  ›",true) { s.nextTheme() }
                if(s.design) Chip("返回清洁") { s.changePage(Page.PLAY) }
                else Chip(if(s.paused) "继续" else "暂停") { s.paused=!s.paused; s.preview=false; s.lift() }
            }
        } else Column(Modifier.fillMaxSize().clip(RoundedCornerShape(36.dp)).background(surface)
            .border(1.dp,sub.copy(.42f),RoundedCornerShape(36.dp)).padding(26.dp),
            verticalArrangement=Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Label("扫境    /    SWEEPSCAPE",25,accent,true)
                Strip { Page.entries.forEach { p -> Chip(p.label,p==s.page) { s.changePage(p) } } }
            }
            Row(Modifier.fillMaxWidth().height(332.dp),horizontalArrangement=Arrangement.spacedBy(30.dp),verticalAlignment=Alignment.CenterVertically) {
                Field(s,if(s.page==Page.PLAY) s.mask.surface.area else Area.FLOOR,
                    Modifier.size(336.dp,306.dp).clip(RoundedCornerShape(18.dp)),true)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(if(s.page==Page.SETUP) 4.dp else 16.dp)) {
                    when(s.page) {
                        Page.PLAY -> Play(s)
                        Page.DESIGN -> Design(s)
                        Page.SETUP -> Setup(s)
                        Page.STATS -> History(s)
                    }
                }
            }
            Themes(s)
            Label(s.message,18,sub)
        }
    }
}

@Composable
fun Demo(s:Session) {
    LaunchedEffect(s.preview,s.round) {
        if(!s.preview) return@LaunchedEffect
        while(s.playing && s.preview && s.room.demo) {
            val mask=s.mask
            val lanes=ceil(mask.surface.depth/.43f).toInt()
            val steps=ceil(mask.surface.width/.15f).toInt()
            outer@ for(j in 0 until lanes) for(i in 0..steps) {
                if(!s.playing || mask!=s.mask || !s.preview) break@outer
                val x=if(j%2==0) i else steps-i
                s.sweep(Point(x.toFloat()/steps,(j+.5f)/lanes))
                delay(30)
            }
        }
    }
}
