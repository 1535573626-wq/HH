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

enum class Dialog { EXIT, HOLIDAY, LEAVE, ENCOURAGE, REPLACE_IDEAL }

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
    var realm by mutableStateOf(if(simulatedDevice) Realm.VILLA else Realm.ASTRAL)
        private set
    var coverage by mutableIntStateOf(0)
        private set
    val canPreview get()=page==Page.LOBBY || design
    // A cold emulator can have no passthrough feed. Keep this backdrop strictly off real work surfaces.
    val opacity get()=when {
        canPreview -> coverage
        simulatedDevice && room.demo && (rehearsal || page==Page.ROLES || page==Page.CREATE) -> 100
        else -> 0
    }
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
    val arrangement=RoomComparison(IdealStore(prefs))
    var environments by mutableStateOf(false)
    private var quick=false
    private val preferenceKey get()="hero.${hero.id}.cleaning"
    private fun previousChoices():Map<Area,Dirt> {
        val saved=prefs.getString(preferenceKey,"").orEmpty().split(",")
        return room.surfaces.filter { it.area.cleanable }.mapNotNull { surface->
            val entry=saved.firstOrNull { it.startsWith(surface.area.name+"=") }
            val dirt=Dirt.entries.find { it.name==entry?.substringAfter("=") }
            dirt?.let { surface.area to it }
        }.toMap().ifEmpty { mapOf(Area.FLOOR to Dirt.DUST) }
    }
    fun openMode(target:Page) {
        if(page!=Page.LOBBY || dialog!=null) return
        quick=target==Page.PLAY
        if(target==Page.ORGANIZE) {
            arrangement.begin(hero.id)
            startClock()
            sorted=0
            if(room.demo || arrangement.ideal!=null) {
                rescanArrangement()
                return
            }
            arrangement.receive(Blueprint.capture(room))
        }
        changePage(if(quick) Page.SETUP else target)
        if(page==Page.SCAN) request=SPACE
        else if(quick) { quick=false; start() }
    }
    fun rescanArrangement() {
        if(arrangement.example && page==Page.ORGANIZE) {
            arrangement.receive(arrangement.ideal!!)
            message="示例复扫完成，未写入个人记录"
            return
        }
        askScan(Page.ORGANIZE)
        request=SPACE
    }
    fun saveIdeal() {
        if(room.demo || page!=Page.ORGANIZE || arrangement.current?.items.isNullOrEmpty()) return
        arrangement.save(hero.id)
        dialog=null
        message="已保存理想房间，变化后再扫描即可对比"
    }
    private fun enterScannedMode() {
        if(scanNext==Page.ORGANIZE) {
            if(scanFrom==Page.LOBBY) startClock()
            if(rehearsal) arrangement.sample(room)
            else arrangement.receive(Blueprint.capture(room))
        }
        changePage(scanNext)
        if(quick && page==Page.SETUP) { quick=false; start() }
    }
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
        selection=null
        exclusions=emptyList()
        rehearsal=false
        room=result
        baseline=room.withProxies()
        layout=baseline
        selected=0
        choices=previousChoices()
        tool=null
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
        enterScannedMode()
    }
    fun reuseRoom() { if(page==Page.SCAN && reuse) finishScan() }
    private fun finishScan() {
        if(scanFrom==Page.CREATE) {
            val h=Hero(heroes.size,name,face)
            saveHero(h)
            login(h)
        } else enterScannedMode()
    }
    fun login(h:Hero) {
        if(h !in heroes) return
        today=date()
        val welcome=Festival.on(today)!=null && h.welcomed!=today.toString()
        saveHero(h.enter(today))
        layout=baseline
        selected=0
        choices=previousChoices()
        coverage=if(simulatedDevice && room.demo) 100 else 0
        realm=if(simulatedDevice) Realm.VILLA else Realm.ASTRAL
        changePage(Page.LOBBY)
        if(welcome) dialog=Dialog.HOLIDAY
    }
    fun equip(g:Glove) { if(hero.owns(g)) saveHero(hero.copy(glove=g)) }
    fun weigh(by:Int) { saveHero(hero.copy(weight=(hero.weight+by).coerceIn(30,200))) }

    fun changePage(target:Page) {
        if(scanning || request.isNotEmpty()) return
        selection=null
        if(target==Page.SETUP) { tool=null; configuring=false }
        if(target==Page.LOBBY && room.demo) rehearsal=false
        if(target==Page.SETUP || target==Page.DESIGN) {
            if(room.demo && !rehearsal) { askScan(target); return }
        }
        lift()
        preview=false
        page=target
        compact=false
        dialog=null
        if(target==Page.ROLES) { coverage=0; tracked=false; rehearsal=false; selection=null }
        environments=false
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
        if(scanning || request.isNotEmpty()) {
            request=""
            scanning=false
            if(page==Page.SCAN) {
                scanFailed=false
                quick=false
                changePage(scanFrom)
            }
            message="已取消，原有资料保留"
            return
        }
        when(dialog) {
            Dialog.ENCOURAGE -> changePage(Page.LOBBY)
            Dialog.EXIT,Dialog.HOLIDAY,Dialog.LEAVE,Dialog.REPLACE_IDEAL -> dialog=null
            null -> when(page) {
                Page.ROLES -> dialog=Dialog.EXIT
                Page.LOBBY -> when {
                    compact -> compact=false
                    environments -> environments=false
                    else -> changePage(Page.ROLES)
                }
                Page.CREATE -> changePage(Page.ROLES)
                Page.SCAN -> { quick=false; changePage(scanFrom) }
                Page.SETUP -> if(configuring) { configuring=false; message="" } else changePage(Page.LOBBY)
                Page.RESULT -> dialog=Dialog.ENCOURAGE
                Page.PLAY -> { if(!paused) pause(); dialog=Dialog.LEAVE }
                Page.ORGANIZE -> when {
                    compact -> compact=false
                    arrangement.annotation!=null -> { arrangement.annotation=null; selection=null }
                    arrangement.restored>0 && !arrangement.example -> finishSorting()
                    else -> changePage(Page.LOBBY)
                }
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
    fun elapsedSeconds()=(elapsed + if(paused || began==0L) 0L else SystemClock.elapsedRealtime()-began)/1000
    fun pause() {
        val now=SystemClock.elapsedRealtime()
        if(!paused && began!=0L) elapsed+=now-began else if(paused && began!=0L) began=now
        paused=!paused
        lift()
        preview=false
    }
    fun lift() { round.lift(); cursor=null }
    fun start():Boolean {
        if((room.demo && !rehearsal) || page!=Page.SETUP) return false
        val game=Round(room,choices,date().toEpochDay().toInt(),exclusions)
        if(game.masks.isEmpty()) { message="没有可用区域，请重新扫描"; return false }
        if(!rehearsal) prefs.edit { putString(preferenceKey,choices.entries.joinToString(",") { it.key.name+"="+it.value.name }) }
        active=0
        round=game
        lastSound=0L
        game.realm=realm
        assisted=false
        revision++
        startClock()
        began=0L
        changePage(Page.PLAY)
        compact=true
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
            if(began==0L) began=now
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
            practice -> "这次练习清除了 ${round.percent}% 的虚拟污渍。下次打扫时，就从最顺手的一小块开始吧！"
            hero.cleaned==1 -> "今天是你第一次戴上头显打扫，恭喜你！最难的第一步，你已经做到了。"
            hero.streak>1 -> "你已经连续打扫了 ${hero.streak} 天！最近 7 天一共动手 ${hero.week(today)} 次，太棒了！"
            else -> "最近 7 天，你已经打扫了 ${hero.week(today)} 次。每次动手，家里就多一块干净的地方！"
        }
        changePage(Page.RESULT)
    }
    fun finishSorting() {
        if(page!=Page.ORGANIZE || arrangement.example || arrangement.restored==0) return
        pause()
        sorted=arrangement.restored
        sortingResult=true
        earned=sorted*5
        saveHero(hero.record(date(),"整理   $sorted 件   ·   ${clockText(elapsedSeconds())}",earned,items=sorted))
        encouragement="复扫确认 $sorted 件家具回到了原位。给自己留出的这片空间，值得庆祝！"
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

fun clockText(seconds:Long)=String.format(java.util.Locale.US,"%02d:%02d",seconds/60,seconds%60)
