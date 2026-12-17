package com.hh.sweepscape.content

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.*
import java.time.LocalDate
import java.util.Locale
import androidx.core.content.edit
import kotlin.math.*

enum class Page(val label:String) { PLAY("清洁"), SETUP("区域"), DESIGN("试摆"), STATS("记录") }

class Session(private val prefs: SharedPreferences) {
    private val simulatedDevice=android.os.Build.HARDWARE in setOf("ranchu","goldfish") ||
        android.os.Build.MODEL.contains("sdk",true) || android.os.Build.PRODUCT.contains("emulator",true)
    var room by mutableStateOf(Room.studio())
    var choices by mutableStateOf(mapOf(Area.FLOOR to Dirt.LEAVES))
    var round by mutableStateOf(Round(room,choices, LocalDate.now().toEpochDay().toInt()))
    var page by mutableStateOf(Page.PLAY)
    var compact by mutableStateOf(false)
    var paused by mutableStateOf(false)
    var realm by mutableStateOf(if(simulatedDevice) Realm.ASTRAL else Realm.CLEAR)
        private set
    var active by mutableIntStateOf(0)
    val mask get() = round.masks[active]
    val modeled=mutableStateMapOf<Area,Set<Int>>()
    var revision by mutableIntStateOf(0)
    var cursor by mutableStateOf<Point?>(null)
    var lastSound by mutableLongStateOf(0L)
    var complete by mutableStateOf(false)
    var preview by mutableStateOf(false)
    var scanning by mutableStateOf(false)
    var message by mutableStateOf("模拟房间  /  请原地体验  ·  在俯视图拖动，或点「区域」扫描")
    var request by mutableStateOf("")
    var tracked by mutableStateOf(false)
    var controller by mutableStateOf(false)
    var project by mutableStateOf(false)
    var baseline by mutableStateOf(room.withProxies())
    var layout by mutableStateOf(baseline)
    var immersive by mutableStateOf(false)
    val virtual get()=room.demo || (design && immersive)
    var selected by mutableIntStateOf(0)
    var weight by mutableIntStateOf(prefs.getInt("weight",65))
    var records by mutableStateOf(prefs.getString("history","").orEmpty().lines().filter { it.isNotBlank() })
    val days get()=records.filter { it.contains("实景") }.map { it.take(10) }.toSet()
    val weekCount get()=(0L..6L).count { LocalDate.now().minusDays(it).toString() in days }
    var assisted by mutableStateOf(false)
    var user by mutableStateOf(Point(0f,0f))
    val design get()=page==Page.DESIGN
    val playing get()=page==Page.PLAY && !paused && !complete && !scanning
    val calorie get()=String.format(Locale.US,"%.2f",round.kcal(weight))
    val layoutKey get()="layout_"+room.surfaces.joinToString { "${it.area}:${(it.width*10).roundToInt()}:${(it.depth*10).roundToInt()}" }

    fun changePage(target: Page) {
        if(scanning) return
        lift()
        preview=false
        immersive=false
        page=target
        compact=false
        message=when(target) {
            Page.DESIGN -> "布局预览  /  现实家具仍在原位，请原地操作"
            Page.PLAY -> if(room.demo) "在俯视图拖动清扫  ·  或播放演示" else "右手柄指向目标，按住侧握键扫动"
            Page.SETUP -> "点选区域并切换污渍  ·  开始新局后生效"
            Page.STATS -> "仅统计实体手柄活动时段  ·  未使用心率或肌电数据"
        }
    }
    fun switchTheme(next: Realm) {
        realm=next
        round.realm=next
    }
    fun nextTheme() = switchTheme(Realm.entries[(realm.ordinal+1)%Realm.entries.size])
    fun lift() {
        round.lift()
        cursor=null
    }
    fun start(newRoom: Room=room):Boolean {
        val options=choices.filterKeys { a->newRoom.surfaces.any { it.area==a } }.ifEmpty { mapOf(Area.FLOOR to Dirt.MUD) }
        val game=Round(newRoom,options,LocalDate.now().toEpochDay().toInt())
        if(game.masks.isEmpty()) { message="没有可用区域，请选择更完整的平面"; return false }
        if (newRoom != room) {
            room=newRoom
            baseline=room.withProxies()
            layout=baseline
            selected=0
        }
        active=0
        choices=options
        round=game
        if(!room.demo && realm!=Realm.CLEAR) switchTheme(Realm.CLEAR) else game.realm=realm
        paused=false
        complete=false
        assisted=false
        revision++
        changePage(Page.PLAY)
        return true
    }
    fun selectMask(i:Int) { lift(); preview=false; active=i; revision++ }
    fun sweep(p: Point, physical:Boolean=false) {
        if(!playing) return
        val now=SystemClock.elapsedRealtime()
        val was=mask
        val amount=round.stroke(was,p,now,physical && !room.demo && !simulatedDevice)
        cursor=p
        if(!physical || room.demo || simulatedDevice) assisted=true
        if(amount>0) {
            revision++
            if(now-lastSound>175 || round.remaining==0) lastSound=now
        }
        if(round.remaining==0) {
            complete=true
            compact=false
            preview=false
            lift()
            val kind=if(room.demo || assisted) "演示" else "实景"
            val entry="${LocalDate.now()}  $kind  ·  ${round.score} 分  ·  ${round.activeMs/1000}s  ·  ≈ $calorie kcal"
            records=(listOf(entry)+records).take(30)
            prefs.edit { putString("history",records.joinToString("\n")) }
            message="本局完成  /  虚拟污渍已清除"
        } else if(was.left==0) {
            lift()
            active=round.masks.indexOfFirst { it.left>0 }
        }
    }
    fun move(u:Float,v:Float) {
        val item=layout.getOrNull(selected) ?: return
        val target=room.floor.world(u,v)
        val moved=item.copy(x=target.x,z=target.z)
        if(!moved.fitsInside(room.floor,layout)) { message="与家具重叠或超出边界  ·  已保留上一个位置"; return }
        layout=layout.toMutableList().also { it[selected]=moved }
        message="虚拟${item.area.title}已移动  ·  现实家具仍在原位"
    }
    fun nudge(dx:Float,dz:Float) {
        val item=layout[selected]
        val pt=room.floor.uv(item.x+dx,item.y,item.z+dz)
        move(pt.x,pt.z)
    }
    fun save() {
        val f=room.floor
        prefs.edit { putString(layoutKey,layout.joinToString(";") { "${it.x-f.x},${it.z-f.z}" }) }
        message="布局已保存在本机  ·  不改变清扫边界"
    }
    fun restore() {
        val entries=prefs.getString(layoutKey,null)?.split(";")?.takeIf { it.size==baseline.size }
        if(entries==null) { message="当前房型还没有已存方案"; return }
        val result=baseline.mapIndexed { i,item ->
            val (x,z)=entries[i].split(",")
            item.copy(x=room.floor.x+x.toFloat(),z=room.floor.z+z.toFloat())
        }
        if(result.all { it.fitsInside(room.floor,result) }) { layout=result; message="已载入布局" }
        else message="与本次扫描范围不符，无法载入"
    }
    fun weigh(by:Int) {
        weight=(weight+by).coerceIn(30,200)
        prefs.edit { putInt("weight",weight) }
    }
}
