package com.hh.sweepscape.content

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.hh.sweepscape.R
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import kotlinx.coroutines.delay
import kotlin.math.*

private val orange=Color(0xFFFFB86D)
private val ice=Color(0xFF94F8EB)
private val lilac=Color(0xFFC1ADFF)
private val capsule=RoundedCornerShape(24.dp)

@Composable
private fun Dashboard(content:@Composable ColumnScope.()->Unit) {
    val shape=RoundedCornerShape(46.dp)
    Box(Modifier.size(998.dp,638.dp).clip(shape).background(
        Brush.linearGradient(listOf(Color(0xFF172D48),Color(0xFF080F25),Color(0xFF141637)))))
    {
        Canvas(Modifier.fillMaxSize()) {
            val u=size.width/998f
            val p=Offset(764*u,205*u)
            drawCircle(Brush.radialGradient(listOf(Color(0x44224FD8),Color.Transparent),p,350*u),350*u,p)
            drawLine(Brush.horizontalGradient(listOf(Color.Transparent,ice,Color.Transparent)),Offset(90*u,2*u),Offset(933*u,2*u),4*u)
        }
        Column(Modifier.fillMaxSize().border(1.dp,Color(0xFF516489),shape).padding(horizontal=36.dp,vertical=25.dp),
            verticalArrangement=Arrangement.SpaceBetween,content=content)
    }
}

@Composable
private fun Meter(value:Float,c:Color,modifier:Modifier) {
    Canvas(modifier.height(10.dp)) {
        val w=size.width
        val h=size.height
        drawRoundRect(Color.White.copy(.12f),cornerRadius=CornerRadius(h))
        if(value>0) drawRoundRect(Brush.horizontalGradient(listOf(c.copy(.58f),c)),size=Size(w*value.coerceIn(0f,1f),h),cornerRadius=CornerRadius(h))
    }
}

@Composable
internal fun BodyMap(s:Session) {
    var tick by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while(true) { tick+=.13f; delay(55) } }
    val body=ImageBitmap.imageResource(R.drawable.motion_body)
    Box(Modifier.size(318.dp,356.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u=size.width/318f
            fun p(x:Int,y:Int)=Offset(x*u,y*u)
            for(i in 0..1) {
                drawOval(ice.copy(.38f-.21f*i),p(71-17*i,315-4*i),Size((176+34*i)*u,(21+8*i)*u),style=Stroke(1.4f*u))
            }
            for(i in 0..20) {
                val y=39+i*13
                val w=if(i%5==0) 9 else 4
                for(x in listOf(26,288)) drawLine(sub.copy(.28f),p(x,y),p(x+w,y),u)
            }
            drawImage(body,dstOffset=androidx.compose.ui.unit.IntOffset((49*u).roundToInt(),(6*u).roundToInt()),
                dstSize=androidx.compose.ui.unit.IntSize((220*u).roundToInt(),(330*u).roundToInt()),filterQuality=FilterQuality.High)
            val pulse=.5f+.5f*sin(tick)
            for((x,y) in listOf(126 to 70,192 to 70,106 to 131,212 to 131)) {
                val r=(17+9*pulse)*u
                drawCircle(Brush.radialGradient(listOf(orange.copy(.48f*pulse),Color.Transparent),p(x,y),r),r,p(x,y))
            }
            if(s.sortingResult || s.activityType==Chore.MOP || s.activityType==Chore.SWEEP) {
                for(x in listOf(139,178)) {
                    val c=p(x,216)
                    val r=(17f+6*pulse)*u
                    drawCircle(Brush.radialGradient(listOf(ice.copy(.68f),Color.Transparent),c,r),r,c)
                }
                drawLine(ice,p(139,216),p(61,243),u*1.4f)
            }
            for((a,b) in listOf(p(126,70) to p(65,45),p(212,131) to p(261,168))) {
                drawLine(orange,a,b,u*1.4f)
                drawCircle(orange,3.8f*u,a)
                drawCircle(orange.copy(.65f),u*(6+4*pulse),a,style=Stroke(u))
            }
        }
        if(s.sortingResult || s.activityType==Chore.MOP || s.activityType==Chore.SWEEP) LabelAt("大腿",10,234)
        LabelAt("肩部",9,12)
        LabelAt("前臂",231,166)
        Box(Modifier.align(Alignment.BottomCenter)) { Label("可能参与的肌群",16,sub) }
    }
}

@Composable
private fun BoxScope.LabelAt(text:String,x:Int,y:Int) {
    Box(Modifier.align(Alignment.TopStart).offset(x.dp,y.dp).clip(capsule)
        .background(Color(0xFF432D27)).padding(horizontal=13.dp,vertical=5.dp)) { Label(text,17,orange,true) }
}

@Composable
private fun Value(title:String,value:String,unit:String,tint:Color,modifier:Modifier) {
    Column(modifier,verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Label(title,18,sub)
        Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            Label(value,36,tint,true)
            if(unit.isNotEmpty()) Box(Modifier.padding(bottom=4.dp)) { Label(unit,17,tint) }
        }
    }
}

@Composable
fun Results(s:Session) {
    if(s.recapSound) LaunchedEffect(s.sortingResult,s.round) {
        val tone=runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,24) }.getOrNull()
        try {
            tone?.startTone(android.media.ToneGenerator.TONE_PROP_ACK,220)
            delay(350)
        } finally { tone?.release() }
    }
    val h=s.hero
    val tidy=s.sortingResult
    val practice=s.isPreview
    val pct=if(tidy) 100 else s.round.percent
    var reveal by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { repeat(28) { delay(22); reveal=1f-((27-it)/28f).pow(3) } }
    val goal=(h.xp%100)/100f
    Dashboard {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            Strip {
                Avatar(h.face,68)
                Column {
                    Label(if(tidy) "整理运动报告" else "清洁运动报告",32,Color.White,true)
                    Label("${h.name}   /   ${s.today}   /   ${s.energySource}",17,sub)
                }
            }
            Strip {
                Label("Lv. ${h.level}",22,ice,true)
                Meter(goal*reveal,ice,Modifier.width(125.dp))
                Label(if(s.earned>0) "+ ${s.earned} XP" else "${h.xp%100} / 100 XP",17,sub)
            }
        }
        Row(Modifier.fillMaxWidth().height(356.dp),horizontalArrangement=Arrangement.SpaceBetween,
            verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.width(602.dp).fillMaxHeight().clip(RoundedCornerShape(32.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF183B55),Color(0xFF10223F),Color(0xFF181C3E))))
                .border(1.dp,Color.White.copy(.13f),RoundedCornerShape(32.dp)).padding(24.dp),
                verticalArrangement=Arrangement.SpaceBetween) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(22.dp)) {
                    Box(Modifier.size(170.dp),contentAlignment=Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val d=size.width
                            for(i in 0..47) {
                                val a=(2*PI*i/48).toFloat()
                                val r=Offset(cos(a),sin(a))
                                drawLine(ice.copy(.44f),center+r*(d*.47f),center+r*(d*.49f),d*.007f)
                            }
                            val pos=Offset(d*.082f,d*.082f)
                            val dim=Size(d*.836f,d*.836f)
                            val stroke=Stroke(d*.065f,cap=StrokeCap.Round)
                            drawArc(ink.copy(.6f),-90f,360f,false,pos,dim,style=stroke)
                            drawArc(Brush.sweepGradient(listOf(ice,accent,lilac,ice)),-90f,pct*3.6f*reveal,false,pos,dim,style=stroke)
                        }
                        Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            Label(if(tidy) "${s.sorted} 件" else "$pct%",36,Color.White,true)
                            Label(if(tidy) "已归位" else "污渍清除",16,sub)
                        }
                    }
                    Column(verticalArrangement=Arrangement.spacedBy(11.dp)) {
                        Label(if(practice) "同等家务热量参考" else "估计消耗",20,orange,true)
                        Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                            Label(energyText(s.energy*reveal),56,Color.White,true)
                            Box(Modifier.padding(bottom=8.dp)) { Label("kcal",25,orange,true) }
                        }
                        val kind=s.activityType
                        Label(if(!tidy && (if(practice) s.round.reference else s.round.work).size>1)
                            "多区域分段估算  ·  ${h.weight} kg" else "${kind.title}  ·  ${h.weight} kg  ·  ${kind.met} MET",18,sub)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(.15f)))
                Row(Modifier.fillMaxWidth()) {
                    Value("任务用时",clockText(s.elapsedSeconds()),"",Color.White,Modifier.weight(1f))
                    Value(if(practice) "模拟运动" else "活动时间",clockText(s.motionTime/1000),"",ice,Modifier.weight(1f))
                    if(tidy) Value("本次经验","+ ${s.earned}","XP",lilac,Modifier.weight(1f))
                    else Value("轨迹覆盖",decimal(s.clearedArea),"m²",lilac,Modifier.weight(1f))
                }
            }
            BodyMap(s)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Label(if(tidy) "归位复扫   /   ${s.sorted} 件" else "最高连击   × ${s.round.peak}      ·      ${s.round.score} 分      ·      轨迹 ${decimal(s.round.travelMeters)} m",20,ice,true)
            Label(when {
                practice -> "练习仅作预览，未计入运动周报"
                s.canConfirmChore -> "确认实际打扫后计入周报"
                s.usedGrip && !s.confirmedChore -> "估算练习，未计入运动周报"
                else -> "近七天完成 ${h.activityWeek(s.today).sumOf { it.sessions }} 次家务"
            },17,sub)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Label(if(s.motionTime==0L) "未检测到连续运动，热量记为 0" else if(s.recapBody) "按活动时间估算  ·  低头看肌群示意" else "按活动时间估算，未测量心率或肌电",17,sub)
            Strip {
                if(s.canConfirmChore) Chip("我已实际打扫") { s.confirmChore() }
                Chip("继续",true) { s.dialog=Dialog.ENCOURAGE }
            }
        }
    }
}

@Composable
private fun Week(s:Session) {
    val h=s.hero
    val week=h.activityWeek(s.today)
    val ms=week.sumOf { it.ms }
    val longest=week.maxOf { it.ms }.coerceAtLeast(60000)
    Row(Modifier.fillMaxWidth().height(336.dp),horizontalArrangement=Arrangement.spacedBy(22.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().clip(capsule).background(tile.copy(.64f)).padding(24.dp),
            verticalArrangement=Arrangement.SpaceBetween) {
            Label("最近 7 天  /  真实家务",21,ice,true)
            Row(Modifier.fillMaxWidth()) {
                Value("活动时间",decimal(ms/60000.0),"分钟",Color.White,Modifier.weight(1f))
                Value("估计消耗",energyText(week.sumOf { it.kcal }),"kcal",orange,Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                week.forEachIndexed { i,d->
                    Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)) {
                        val c=if(i==6) ice else lilac
                        Label(if(d.sessions==0) "·" else decimal(d.ms/60000.0),15,if(d.sessions==0) sub else c)
                        Box(Modifier.size(28.dp,84.dp).clip(capsule).background(ink.copy(.65f)),contentAlignment=Alignment.BottomCenter) {
                            if(d.ms>0) Box(Modifier.fillMaxWidth().fillMaxHeight((d.ms.toFloat()/longest).coerceAtLeast(.06f))
                                .clip(capsule).background(Brush.verticalGradient(listOf(c,c.copy(.35f)))))
                        }
                        Label(if(i==6) "今天" else "周"+"一二三四五六日"[s.today.minusDays((6-i).toLong()).dayOfWeek.value-1],16,if(i==6) ice else sub)
                    }
                }
            }
        }
        Column(Modifier.width(348.dp).fillMaxHeight().clip(capsule).background(Color(0xFF212546)).padding(24.dp),
            verticalArrangement=Arrangement.SpaceBetween) {
            Label("我的七天目标",21,Color.White,true)
            Strip { Chip("−") { s.weeklyGoal(-5) }; Label("${h.weeklyMinutes} 分钟",23,ice,true); Chip("＋") { s.weeklyGoal(5) } }
            Meter(ms/60000f/h.weeklyMinutes,ice,Modifier.fillMaxWidth())
            Label(if(ms>=h.weeklyMinutes*60000L) "目标达成，今天也可以好好休息" else "从最顺手的一小块开始",17,sub)
            Label("本周覆盖   ${decimal(week.sumOf { it.area })} m²",20,lilac,true)
            Label("归位 ${week.sumOf { it.restored }} 件    ·    家务 ${week.sumOf { it.sessions }} 次",18,sub)
        }
    }
}

@Composable
fun History(s:Session) {
    val h=s.hero
    Dashboard {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Strip { Chip("‹  返回") { s.back() }; Avatar(h.face,80)
                Column {
                    Label("${h.name}   Lv. ${h.level}",25,Color.White,true)
                    Label("实景清洁 ${h.cleaned} 次   ·   整理 ${h.sorted} 件   ·   ${h.xp} XP",17,sub)
                }
            }
            OpenWindow(false)
        }
        Strip {
            listOf("运动周报","历史记录","角色与手套").forEachIndexed { i,title->Chip(title,s.statTab==i) { s.statTab=i } }
        }
        when(s.statTab) {
            0 -> Week(s)
            1 -> Column(Modifier.fillMaxWidth().height(336.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                if(h.records.isEmpty()) Label("完成第一次家务后，记录会出现在这里。",19,sub)
                h.records.forEach { line->
                    Row(Modifier.fillMaxWidth().clip(capsule).background(tile.copy(.6f)).padding(17.dp),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
                        Label(line.take(10),18,ice,true)
                        Label(line.drop(10).trim(),18)
                    }
                }
            }
            else -> Column(Modifier.fillMaxWidth().height(336.dp),verticalArrangement=Arrangement.SpaceEvenly,horizontalAlignment=Alignment.CenterHorizontally) {
                Strip { repeat(4) { i->Avatar(i,132,{ s.portrait(i) },h.face==i) } }
                Strip {
                    Glove.entries.forEach { g->
                        val lock=when {
                            h.owns(g) -> g.title
                            g.level>0 -> "Lv. ${g.level}"
                            else -> Festival.entries.first { it.glove==g }.title
                        }
                        Column(Modifier.width(151.dp).clip(capsule).background(if(g==h.glove) Color(0xFF19534E) else tile)
                            .spatialHoverEffect().clickable(enabled=h.owns(g)) { s.equip(g) }.padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            GloveBadge(g,65,g==h.glove)
                            Spacer(Modifier.height(6.dp))
                            Label(if(g==h.glove) "✓ $lock" else lock,17,if(h.owns(g)) Color.White else sub)
                        }
                    }
                }
                Label("更换头像保留进度，节日手套在当天登录时领取。",17,sub)
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            val streak=if(h.lastDay>=s.today.toEpochDay()-1) h.streak else 0
            Label(if(streak>0) "连续打扫 $streak 天   ·   近七天 ${h.week(s.today)} 次" else "今天随时可以开始，休息也不会掉级。",18,sub)
            Strip { Label("估算体重",17,sub); Chip("− 1") { s.weigh(-1) }; Label("${h.weight} kg",19); Chip("＋ 1") { s.weigh(1) } }
        }
    }
}
