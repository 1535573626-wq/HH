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
    Dashboard {
        Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.SpaceEvenly,
            verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.width(374.dp).height(488.dp),verticalArrangement=Arrangement.SpaceBetween) {
                Label("总结",43,Color.White,true)
                Column {
                    Label("用时",20,ice,true)
                    Label(clockText(s.elapsedSeconds()),64,Color.White,true)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(.13f)))
                Column {
                    Label(if(s.isPreview) "热量参考  ·  练习" else "估计消耗",20,orange,true)
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                        Label(s.calorie,59,orange,true)
                        Label("kcal",26,orange,true)
                    }
                }
                Strip {
                    if(s.canConfirmChore) Chip("我已实际打扫") { s.confirmChore() }
                    Chip("继续   ›",true) { s.dialog=Dialog.ENCOURAGE }
                }
            }
            Box(Modifier.size(472.dp),contentAlignment=Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val u=size.width/472f
                    val color=Color(s.hero.glove.tint)
                    drawCircle(Brush.radialGradient(listOf(color.copy(.34f),Color.Transparent)))
                    for(i in 0..1) {
                        val radius=(167+i*18)*u
                        drawArc(color.copy(.33f-.14f*i),189f+i*28f,224f,false,
                            center-Offset(radius,radius),Size(radius*2,radius*2),style=Stroke(1.8f*u))
                        drawOval(ice.copy(.72f-.39f*i),Offset((122-i*32)*u,(437-i*5)*u),
                            Size((228+i*64)*u,(28+i*10)*u),style=Stroke(1.9f*u))
                    }
                    for(i in 0..43) {
                        val a=(i*PI/22).toFloat()
                        val v=Offset(cos(a),sin(a))
                        if(abs(v.x)>.66f) drawLine(color.copy(.52f),center+v*(181*u),
                            center+v*((if(i%4==0) 198f else 187f)*u),2*u)
                    }
                }
                RecapFigure(s)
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
            Strip { Chip("‹  返回") { s.back() }; HeroModel(h.face,h.glove,80)
                Column {
                    Label("${h.name}   Lv. ${h.level}",25,Color.White,true)
                    Label("实景清洁 ${h.cleaned} 次   ·   整理 ${h.sorted} 件   ·   ${h.xp} XP",17,sub)
                }
            }
            OpenWindow(false)
        }
        Strip {
            listOf("运动周报","历史记录","发型和服装").forEachIndexed { i,title->Chip(title,s.statTab==i) { s.statTab=i } }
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
            else -> Wardrobe(s)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            val streak=if(h.lastDay>=s.today.toEpochDay()-1) h.streak else 0
            Label(if(streak>0) "连续打扫 $streak 天   ·   近七天 ${h.week(s.today)} 次" else "今天随时可以开始，休息也不会掉级。",18,sub)
            Strip { Label("估算体重",17,sub); Chip("− 1") { s.weigh(-1) }; Label("${h.weight} kg",19); Chip("＋ 1") { s.weigh(1) } }
        }
    }
}
