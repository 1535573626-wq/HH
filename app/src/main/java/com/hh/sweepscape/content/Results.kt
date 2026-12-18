package com.hh.sweepscape.content

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.delay
import kotlin.math.sin

@Composable
private fun Metric(title:String,value:String) {
    Column(Modifier.width(168.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(.08f)).padding(16.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Label(title,17,sub)
        Label(value,26,Color.White,true)
    }
}

@Composable
fun Results(s:Session) {
    val h=s.hero
    val tidy=s.sortingResult
    val pct=if(tidy) 100 else s.round.percent
    var reveal by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { repeat(24) { delay(22); reveal=1f-(23-it)*(23-it)/576f } }
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(40.dp)) {
        Box(Modifier.size(184.dp),contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val margin=size.width*.055f
                val box=Size(size.width-2*margin,size.width-2*margin)
                val stroke=Stroke(size.width*.064f,cap=StrokeCap.Round)
                drawArc(tile,0f,360f,false,Offset(margin,margin),box,style=stroke)
                drawArc(Brush.linearGradient(listOf(accent,Color(0xFF9998FF))),-90f,3.6f*pct*reveal,
                    false,Offset(margin,margin),box,style=stroke)
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Label(if(tidy) "${s.sorted} 件" else "$pct%",38,Color.White,true)
                Label(if(tidy) "已归位" else if(s.practice) "练习清除" else "已清除",17,sub)
            }
        }
        Column(verticalArrangement=Arrangement.spacedBy(20.dp)) {
            Strip {
                Metric("本次用时",clockText(s.elapsedSeconds()))
                if(!tidy) Metric("最高连击","× ${s.round.peak}")
                Metric("本次经验","+ ${s.earned} XP")
            }
            Strip {
                Label("Lv. ${h.level}",20,accent,true)
                Box(Modifier.width(if(tidy) 166.dp else 338.dp).height(9.dp).clip(RoundedCornerShape(8.dp)).background(tile)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(reveal*(h.xp%100)/100f).background(accent))
                }
                Label("${h.xp%100} / 100 XP",17,sub)
            }
        }
    }
    if(s.sortingResult) Label("已记录复扫确认的归位件数与整理用时",20,sub)
    else if(s.practice && !s.usedGrip) Label("${s.round.score} 分   ·   练习不计热量、经验或连续打扫天数",20,sub)
    else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(28.dp)) {
        var tick by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) { while(true) { delay(66); tick+=.2f } }
        Canvas(Modifier.size(142.dp)) {
            val u=size.width/140
            fun p(x:Int,y:Int)=Offset(x*u,y*u)
            drawCircle(sub,14*u,p(70,18))
            drawLine(sub,p(70,51),p(70,82),36*u,StrokeCap.Round)
            for(sign in listOf(1,-1)) {
                val elbow=p(70+sign*32,66)
                val hand=p(70+sign*47,86)
                val shoulder=p(70+sign*20,45)
                drawLine(sub,p(70+sign*10,85),p(70+sign*17,130),17*u,StrokeCap.Round)
                drawLine(sub,shoulder,elbow,14*u,StrokeCap.Round)
                drawLine(sub,elbow,hand,13*u,StrokeCap.Round)
                val gold=Color(0xFFFFBF50)
                drawCircle(gold.copy(.24f),u*(16+4*sin(tick)),shoulder)
                drawCircle(gold,10*u,shoulder)
                drawLine(gold,elbow,hand,13*u,StrokeCap.Round)
            }
        }
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Label("${s.round.score} 分    ·    活动 ${s.round.activeMs/1000} 秒    ≈ ${s.calorie} kcal",23,accent,true)
            Label(if(s.usedGrip) (if(s.confirmedChore) "本人确认打扫" else "单手估算练习")+"  ·  肩部与前臂为可能参与部位示意" else "约 %.1f m²    ·    肩部与前臂为可能参与部位示意".format(s.clearedArea),18,sub)
            Label("按 ${h.weight} kg 和 3 MET 粗估，未测心率或肌电。",17,sub)
        }
    }
    Strip {
        if(s.canConfirmChore) Chip("我已实际打扫，记入连续天数") { s.confirmChore() }
        Chip("继续",true) { s.dialog=Dialog.ENCOURAGE }
    }
}

@Composable
fun History(s:Session) {
    val h=s.hero
    Strip {
        Avatar(h.face,78)
        Column {
            Label("${h.name}    Lv. ${h.level}     ${h.xp%100} / 100 XP",24,accent,true)
            Label("实景清洁 ${h.cleaned} 次    ·    近 7 天 ${h.week(s.today)} 次    ·    整理 ${h.sorted} 件",18,sub)
        }
        Spacer(Modifier.width(16.dp))
        Chip("−") { s.weigh(-1) }
        Label("${h.weight} kg")
        Chip("＋") { s.weigh(1) }
    }
    Strip {
        Glove.entries.forEach { g->
            val lock=when {
                h.owns(g) -> g.title
                g.level>0 -> "Lv. ${g.level}"
                else -> Festival.entries.first { it.glove==g }.title
            }
            Column(Modifier.width(145.dp).clip(RoundedCornerShape(18.dp)).background(if(g==h.glove) Color(0xFF19534E) else tile)
                .spatialHoverEffect().clickable(enabled=h.owns(g)) { s.equip(g) }.padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                GloveBadge(g)
                Label(if(g==h.glove) "✓ $lock" else lock,17,if(h.owns(g)) Color.White else sub)
            }
        }
    }
    Label("手套会改变清洁光轨与指节装饰    ·    节日限定款在当天登录领取",17,sub)
    Column(Modifier.height(148.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(h.records.isEmpty()) Label("完成第一次家务后，记录会出现在这里",18,sub)
        else h.records.forEach { Label(it,18) }
    }
}
