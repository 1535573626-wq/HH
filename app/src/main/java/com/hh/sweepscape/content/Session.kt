package com.hh.sweepscape.content

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.*
import java.time.LocalDate
import androidx.core.content.edit
import kotlin.math.*

enum class Page(val label:String) {
    ROLES("选择角色"), CREATE("新建角色"), SCAN("扫描房间"), LOBBY("大厅"),
    PLAY("清洁行动"), SETUP("清洁准备"), DESIGN("设计模式"), ORGANIZE("整理模式"),
    STATS("个人主页"), SETTINGS("设置"), RESULT("本次成果")
}

enum class Dialog { EXIT, HOLIDAY, LEAVE, ENCOURAGE }

class Session(
    private val prefs:SharedPreferences,
    val simulatedDevice:Boolean=android.os.Build.HARDWARE in setOf("ranchu","goldfish") ||
        android.os.Build.MODEL.contains("sdk",true) || android.os.Build.PRODUCT.contains("emulator",true),
    private val date:()->LocalDate={ LocalDate.now() }
) {
    private val profiles=Profiles(prefs)
    var heroes by mutableStateOf(profiles.all())
        private set
    var hero by mutableStateOf(Hero(-1,"",0))
        private set
    var today by mutableStateOf(date())
    var name by mutableStateOf("")
    var face by mutableIntStateOf(0)
    var dialog by mutableStateOf<Dialog?>(null)
    var page by mutableStateOf(Page.ROLES)
        private set
    var room by mutableStateOf(Room.studio())
        private set
    var scanFailed by mutableStateOf(false)
    var scanFrom by mutableStateOf(Page.ROLES)
    private var scanNext=Page.LOBBY
    val reuse get()=scanFrom==Page.CREATE && !room.demo
    var exclusions by mutableStateOf(emptyList<Surface>())
    var selection by mutableStateOf<Surface?>(null)
    var choices by mutableStateOf(mapOf(Area.FLOOR to Dirt.DUST))
    var round by mutableStateOf(Round(room,choices,today.toEpochDay().toInt()))
    var compact by mutableStateOf(false)
    var paused by mutableStateOf(false)
        private set
    var realm by mutableStateOf(Realm.ASTRAL)
        private set
    var coverage by mutableIntStateOf(0)
        private set
    val canPreview get()=page==Page.LOBBY || design
    val opacity get()=if(canPreview) coverage else 0
    var active by mutableIntStateOf(0)
    val mask get() = round.masks[active]
    val modeled=mutableStateMapOf<Area,Set<Int>>()
    var revision by mutableIntStateOf(0)
    var cursor by mutableStateOf<Point?>(null)
    var lastSound by mutableLongStateOf(0L)
    var preview by mutableStateOf(false)
    var scanning by mutableStateOf(false)
    var message by mutableStateOf("")
    var request by mutableStateOf("")
    var tracked by mutableStateOf(false)
    var controller by mutableStateOf(false)
    var tool by mutableStateOf<Tool?>(null)
    var configuring by mutableStateOf(false)
    var widthCm by mutableIntStateOf(30)
    var offsetCm by mutableIntStateOf(0)
    var latest:ToolPose?=null
    var poseTime=0L
    val radius get()=(tool?.widthCm ?: 56)*.005f
    fun calibrate() {
        val p=latest
        if(p==null || !p.isValid() || SystemClock.elapsedRealtime()-poseTime>300) {
            message="未收到稳定的右手柄位置，请让手柄朝前并重试"
            return
        }
        val config=Tool(p.height,offsetCm,widthCm)
        if(config.contact(p,room.floor)==null) {
            message="扫头位于已扫描地面外，请移回有效区域"
            return
        }
        choices=mapOf(Area.FLOOR to Dirt.DUST)
        tool=config
        configuring=false
        message="已记录贴地高度   ·   仅限地面，按住右侧握键清扫，抬高时停笔"
    }
    var baseline by mutableStateOf(room.withProxies())
    var layout by mutableStateOf(baseline)
    var selected by mutableIntStateOf(0)
    var assisted by mutableStateOf(false)
    var heading by mutableFloatStateOf(0f)
    var user by mutableStateOf(Point(0f,0f))
    var earned by mutableIntStateOf(0)
    var encouragement by mutableStateOf("")
    var sorted by mutableIntStateOf(0)
    var task by mutableIntStateOf(0)
    var sortingResult by mutableStateOf(false)
    private var began=0L
    private var elapsed=0L
    val design get()=page==Page.DESIGN
    val playing get()=page==Page.PLAY && !paused && dialog==null && !scanning
    val practice get()=room.demo || simulatedDevice || assisted || tool==null
    val calorie get()=round.kcal(hero.weight).roundToInt()
    val clearedArea get()=round.masks.sumOf {
        if(it.dirt!=Dirt.DUST) 0.0 else it.surface.width.toDouble()*it.surface.depth*(it.total-it.left)/it.cells.size
    }
    val layoutKey get()="hero.${hero.id}.layout_"+room.surfaces.joinToString { "${it.area}:${(it.width*10).roundToInt()}:${(it.depth*10).roundToInt()}" }

    private fun saveHero(h:Hero) {
        profiles.save(h)
        hero=h
        heroes=profiles.all()
    }
    fun create() {
        face=heroes.size%4
        name="英雄 ${heroes.size+1}"
        changePage(Page.CREATE)
    }
    fun confirmName() {
        name=name.trim()
        if(name.isEmpty() || heroes.any { it.name==name }) {
            message="取一个还没用过的名字吧"
            return
        }
        askScan()
    }
    fun askScan(next:Page=Page.LOBBY) {
        scanFailed=false
        scanFrom=page
        scanNext=next
        changePage(Page.SCAN)
    }
    fun scanned(result:Room) {
        if(page!=Page.SCAN || result.demo) return
        exclusions=emptyList()
        rehearsal=false
        room=result
        baseline=room.withProxies()
        layout=baseline
        selected=0
        choices=mapOf(Area.FLOOR to Dirt.DUST)
        finishScan()
    }
    // Only an existing player can rehearse in the emulator after a failed SDK scan.
    // This does not authorize a real session, finish onboarding, or create a reusable map.
    var rehearsal by mutableStateOf(false)
        private set
    val canRehearse get()=simulatedDevice && scanFailed && hero.id>=0 && scanFrom==Page.LOBBY && room.demo
    fun rehearse() {
        if(!canRehearse || page!=Page.SCAN) return
        rehearsal=true
        changePage(scanNext)
    }
    fun reuseRoom() { if(page==Page.SCAN && reuse) finishScan() }
    private fun finishScan() {
        if(scanFrom==Page.CREATE) {
            val h=Hero(heroes.size,name,face)
            saveHero(h)
            login(h)
        } else changePage(scanNext)
    }
    fun login(h:Hero) {
        if(h !in heroes) return
        today=date()
        val welcome=Festival.on(today)!=null && h.welcomed!=today.toString()
        saveHero(h.enter(today))
        layout=baseline
        selected=0
        choices=mapOf(Area.FLOOR to Dirt.DUST)
        coverage=0
        realm=Realm.ASTRAL
        changePage(Page.LOBBY)
        if(welcome) dialog=Dialog.HOLIDAY
    }
    fun equip(g:Glove) { if(hero.owns(g)) saveHero(hero.copy(glove=g)) }
    fun weigh(by:Int) { saveHero(hero.copy(weight=(hero.weight+by).coerceIn(30,200))) }

    fun changePage(target:Page) {
        if(scanning || request.isNotEmpty()) return
        if(target==Page.SETUP) { tool=null; configuring=false; selection=null }
        if(target==Page.LOBBY && room.demo) rehearsal=false
        if(target==Page.SETUP || target==Page.DESIGN) {
            if(room.demo && !rehearsal) { askScan(target); return }
        }
        lift()
        preview=false
        page=target
        compact=false
        dialog=null
        if(target==Page.ROLES) { coverage=0; tracked=false; rehearsal=false }
        if(target==Page.ORGANIZE) { sorted=0; task=0; startClock() }
        message=when(target) {
            Page.DESIGN -> "拖动平面图试摆，现实家具仍在原位"
            Page.PLAY -> when {
                simulatedDevice -> "拖动左侧地图清扫，或播放演示"
                tool!=null -> "按住右手柄侧握键清扫，请先原地测试直推和抬起"
                else -> "手柄射线练习   ·   按住右手柄侧握键瞄准污渍"
            }
            else -> ""
        }
    }
    fun back() {
        if(scanning || request.isNotEmpty()) return
        when(dialog) {
            Dialog.ENCOURAGE -> changePage(Page.LOBBY)
            Dialog.EXIT,Dialog.HOLIDAY,Dialog.LEAVE -> dialog=null
            null -> when(page) {
                Page.ROLES -> dialog=Dialog.EXIT
                Page.LOBBY,Page.CREATE -> changePage(Page.ROLES)
                Page.SCAN -> changePage(scanFrom)
                Page.SETUP -> if(configuring) { configuring=false; message="" } else changePage(Page.LOBBY)
                Page.RESULT -> dialog=Dialog.ENCOURAGE
                Page.PLAY -> { if(!paused) pause(); dialog=Dialog.LEAVE }
                Page.ORGANIZE -> if(sorted>0) finishSorting() else changePage(Page.LOBBY)
                else -> changePage(Page.LOBBY)
            }
        }
    }
    fun turn(value:Int) { if(canPreview) coverage=value.coerceIn(0,100) }
    fun switchTheme(next:Realm) {
        realm=next
        round.realm=next
        if(coverage==0 && canPreview) turn(60)
    }
    fun nextTheme() { if(canPreview) switchTheme(Realm.entries[(realm.ordinal+1)%Realm.entries.size]) }
    private fun startClock() { began=SystemClock.elapsedRealtime(); elapsed=0; paused=false }
    fun elapsedSeconds()=(elapsed + if(paused) 0L else SystemClock.elapsedRealtime()-began)/1000
    fun pause() {
        val now=SystemClock.elapsedRealtime()
        if(!paused) elapsed+=now-began else began=now
        paused=!paused
        lift()
        preview=false
    }
    fun lift() { round.lift(); cursor=null }
    fun start():Boolean {
        if((room.demo && !rehearsal) || page!=Page.SETUP) return false
        val game=Round(room,choices,date().toEpochDay().toInt(),exclusions)
        if(game.masks.isEmpty()) { message="没有可用区域，请重新扫描"; return false }
        active=0
        round=game
        game.realm=realm
        assisted=false
        revision++
        startClock()
        changePage(Page.PLAY)
        compact=!simulatedDevice
        return true
    }
    fun selectMask(i:Int) { lift(); preview=false; active=i; revision++ }
    fun sweep(p: Point, physical:Boolean=false) {
        if(!playing || (tool!=null && !physical && !simulatedDevice)) return
        val now=SystemClock.elapsedRealtime()
        val was=mask
        val amount=round.stroke(was,p,now,physical && tool!=null && !simulatedDevice,radius)
        cursor=p
        if(!physical && amount>0) assisted=true
        if(amount>0) {
            revision++
            if(now-lastSound>175 || round.remaining==0) lastSound=now
        }
        if(round.remaining==0) finishCleaning()
        else if(was.left==0) {
            lift()
            active=round.masks.indexOfFirst { it.left>0 }
        }
    }
    fun finishCleaning() {
        if(page!=Page.PLAY || round.remaining==round.total) return
        if(!paused) pause()
        today=date()
        sortingResult=false
        earned=if(practice) 0 else max(1,round.percent)
        val line=if(practice) "练习   ${round.percent}%   ·   ${clockText(elapsedSeconds())}"
            else "扫头   ${round.percent}%  ·  ${clockText(elapsedSeconds())}  ·  活动 ${round.activeMs/1000}s  ·  ≈ $calorie kcal"
        saveHero(hero.record(today,line,earned,real=!practice))
        encouragement=when {
            practice -> "你已经亲手走完一次清洁练习了。下一次，就从最顺手的那一小块开始吧！"
            hero.cleaned==1 -> "今天是你第一次戴上头显打扫，恭喜你！最难的第一步，你已经做到了。"
            hero.streak>1 -> "你已经连续打扫了 ${hero.streak} 天！最近 7 天一共动手 ${hero.week(today)} 次，太棒了！"
            else -> "最近 7 天，你已经打扫了 ${hero.week(today)} 次。每次动手，家里就多一块干净的地方！"
        }
        changePage(Page.RESULT)
    }
    fun putAway() {
        if(page!=Page.ORGANIZE) return
        sorted++
        task=(task+1)%tidyTasks.size
        if(sorted==3) finishSorting()
    }
    fun finishSorting() {
        if(page!=Page.ORGANIZE || sorted==0) return
        pause()
        sortingResult=true
        earned=sorted*5
        saveHero(hero.record(date(),"整理   $sorted 件   ·   ${clockText(elapsedSeconds())}",earned,items=sorted))
        encouragement="又有 $sorted 件物品回到了自己的位置！你已经亲手整理了 ${hero.sorted} 件。"
        changePage(Page.RESULT)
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
}

val tidyTasks=listOf("杯子" to "把一只杯子送回厨房", "书本" to "把一本书放回书架", "衣物" to "把一件衣服挂好或放进洗衣篮", "小物" to "挑一件随手放下的东西，送回它的家")
fun clockText(seconds:Long)=String.format(java.util.Locale.US,"%02d:%02d",seconds/60,seconds%60)
