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

enum class Dialog { EXIT, HOLIDAY, LEAVE, DISCARD, ENCOURAGE, REPLACE_IDEAL, OVERWRITE, OVERWRITE_AND_EXIT }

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
    var starter by mutableStateOf(Glove.MINT)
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
    var choices by mutableStateOf(mapOf(Area.FLOOR to Dirt.LEAVES))
    var round by mutableStateOf(Round(room,choices,today.toEpochDay().toInt()))
    var visibleWindow by mutableStateOf("")
    var gaze by mutableIntStateOf(-1)
    var eyeActive by mutableStateOf(false)
    var eyeAllowed by mutableStateOf(false)
    var compact by mutableStateOf(false)
    var paused by mutableStateOf(false)
        private set
    var realm by mutableStateOf(if(simulatedDevice) Realm.VILLA else Realm.ASTRAL)
        private set
    var coverage by mutableIntStateOf(0)
        private set
    val canPreview get()=page==Page.LOBBY || design
    var shellVisible by mutableStateOf(false)
    fun toggleShell() {
        if(!canPreview || room.shell==null) return
        shellVisible=!shellVisible
    }
    var active by mutableIntStateOf(0)
    val mask get() = round.masks[active]
    val folded=mutableStateListOf<Area>()
    val modeled=mutableStateMapOf<Area,Set<Int>>()
    var revision by mutableIntStateOf(0)
    var cursor by mutableStateOf<Point?>(null)
    var lastSound by mutableLongStateOf(0L)
    var preview by mutableStateOf(false)
    var singlePass by mutableStateOf(false)
    var scanning by mutableStateOf(false)
    var scanMeshes by mutableStateOf(emptyList<com.pico.spatial.sense.mesh.MeshAnchor>())
    var scanFloor by mutableStateOf<Surface?>(null)
    var scanTicks by mutableIntStateOf(0)
    var finishRequested by mutableStateOf(false)
    val scanDuration get()=if(simulatedDevice) 7 else 24
    var message by mutableStateOf("")
    var request by mutableStateOf("")
    var tracked by mutableStateOf(false)
    val hands=HandFrames()
    var showGlove by mutableStateOf(false)
    fun toggleGlove() {
        showGlove=!showGlove
        prefs.edit { putBoolean("hero.${hero.id}.gauntlet",showGlove) }
        if(showGlove && !tracked) request=HAND
    }
    var handReady by mutableStateOf(false)
    var handAim by mutableStateOf<Point?>(null)
    var heldFrameTime=0L
    var gripStage by mutableStateOf(GripStage.OFF)
        private set
    var gripHint by mutableStateOf("")
    var rightGrip by mutableStateOf(true)
    var focus:Point?=null
    var focusTime=0L
    private var offset:GripOffset?=null
    private val filter=GripFilter()
    private var released=false
    var usedGrip by mutableStateOf(false)
        private set
    val holding get()=gripStage!=GripStage.OFF
    val gripHand get()=if(rightGrip) "右" else "左"
    val freeHand get()=if(rightGrip) "左" else "右"
    fun grip(on:Boolean) {
        lift()
        filter.reset()
        released=false
        offset=null
        gripStage=if(on) GripStage.AIM else GripStage.OFF
        gripHint=if(on) "${gripHand}手握杆，低头对准扫头" else ""
        if(on) { useTracker=false; if(usedTracker) assisted=true }
        if(on && !tracked) request=HAND
    }
    fun gripFrame(hand:Palm?,pinch:Float?,now:Long) {
        if(!holding || !playing || !compact) { filter.reset(); released=false; return }
        val f=room.floor
        if(pinch==null) released=false else if(pinch<.45f) released=true
        val confirm=released && pinch!=null && pinch>.82f
        if(confirm) released=false
        val anchor=offset
        if(anchor==null) {
            val target=focus?.takeIf { now-focusTime in 0..180 && f.inside(it) }
            handAim=target?.let { f.uv(it.x,f.y,it.z) }
            val fit=if(hand!=null && target!=null) GripOffset.fit(hand,target,f) else null
            gripHint=when {
                hand==null -> "请让头显看见${gripHand}手"
                !hand.bent -> "${gripHand}手握住工具"
                target==null -> "看向已扫描的地面"
                fit==null -> "请靠近扫头，保持贴地"
                else -> "对准扫头，${freeHand}手捏合"
            }
            if(confirm && fit!=null) {
                offset=fit
                gripStage=GripStage.CHECK
                gripHint="试推，核对圆环位置"
            }
            return
        }
        val filtered=filter.update(hand?.let { anchor.estimate(it,f) },now)
        if(filtered==null) {
            lift()
            gripHint=when {
                hand==null -> "握持手丢失，已停笔"
                !hand.bent -> "请重新握紧工具"
                else -> "回到贴地姿势或重校"
            }
            return
        }
        val uv=f.uv(filtered.x,f.y,filtered.z)
        handAim=uv
        if(gripStage==GripStage.CHECK) {
            gripHint="试推核对，${freeHand}手捏合开扫"
            if(confirm) {
                gripStage=GripStage.SWEEP
                lift()
                usedGrip=true
            }
            return
        }
        gripHint="扫头估算 · 保持直推"
        sweep(uv,estimate=true)
    }
    var controller by mutableStateOf(false)
    var tool by mutableStateOf<Tool?>(null)
    var configuring by mutableStateOf(false)
    var implementIndex by mutableIntStateOf(0)
    val toolNames=Implement.entries.map { it.title }
    var toolMenu by mutableStateOf(false)
    var useTracker by mutableStateOf(false)
    var trackerHint by mutableStateOf("")
    var trackerLock=HeadLock()
    var trackerPose:HeadPose?=null
    var trackerCalibrated by mutableStateOf(false)
    var usedTracker by mutableStateOf(false)
        private set
    fun chooseImplement(device:Implement) {
        // A tap takes precedence over a pending permission or camera result.
        if(request==CAMERA) {
            request=""
            message=""
        }
        implementIndex=device.ordinal
        widthCm=device.widthCm
    }
    fun completeRecognition(device:Implement?) {
        if(request!=CAMERA || page!=Page.SETUP || !toolMenu) return
        if(device!=null) chooseImplement(device)
        request=""
        message=if(device==null) "未能可靠辨认，请手选工具" else "识别为${device.title}，请核对后开始"
    }
    fun startWithTool() {
        if(page!=Page.SETUP || request.isNotEmpty()) return
        tool=null
        choices=mapOf(Area.FLOOR to (choices[Area.FLOOR] ?: Dirt.LEAVES))
        val tracker=useTracker
        if(start()) {
            if(tracker) startTracker() else grip(true)
        }
    }
    var widthCm by mutableIntStateOf(30)
    var offsetCm by mutableIntStateOf(0)
    var latest:ToolPose?=null
    var poseTime=0L
    val radius get()=if(cloth) .09f else (if(holding || useTracker) widthCm else tool?.widthCm ?: 56)*.005f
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
    private var savedLayout by mutableStateOf(baseline)
    var pick by mutableStateOf<HeldPiece?>(null)
    var selected by mutableIntStateOf(0)
    var assisted by mutableStateOf(false)
    var heading by mutableFloatStateOf(0f)
    var user by mutableStateOf(Point(0f,0f))
    var earned by mutableIntStateOf(0)
    var encouragement by mutableStateOf("")
    var sorted by mutableIntStateOf(0)
    private val ideals=IdealStore(prefs)
    val arrangement=RoomComparison(ideals)
    var roomSlot by mutableIntStateOf(0)
        private set
    var planSlot by mutableIntStateOf(0)
        private set
    val roomTitle get()="房间 ${roomSlot+1}"
    val planTitle get()="方案 ${"ABC"[planSlot]}"
    fun selectRoom(slot:Int) {
        if(page!=Page.SETTINGS || slot !in 0..2 || slot==roomSlot) return
        roomSlot=slot
        prefs.edit { putInt("hero.${hero.id}.room",slot) }
        ideals.slot=slot
        planSlot=0
        exclusions=emptyList()
        message=if(ideals.load(hero.id)==null) "$roomTitle 暂无整理目标，换房后请重新扫描" else "$roomTitle 已保存整理目标，换房后请重新扫描"
        // A template is never sufficient evidence of the current floor.
        room=Room.studio()
        baseline=room.withProxies()
        layout=baseline
        selected=0
        shellVisible=false
        rehearsal=false
    }
    fun nextPlan() {
        if(!design || pick!=null || paused || dialog!=null) return
        planSlot=(planSlot+1)%3
        message=if(prefs.contains(layoutKey)) "$planTitle 已有存档，点载入查看" else "$planTitle 为空，可保存当前布局"
    }
    var music by mutableStateOf(prefs.getBoolean("music",true))
        private set
    var recapSound by mutableStateOf(prefs.getBoolean("recapSound",true))
        private set
    var recapBody by mutableStateOf(prefs.getBoolean("recapBody",true))
        private set
    var themeFade by mutableStateOf(prefs.getBoolean("fade",true))
        private set
    var lighting by mutableIntStateOf(prefs.getInt("lighting",100).coerceIn(60,100))
        private set
    fun changeLight() {
        lighting=when(lighting) { 100->80; 80->60; else->100 }
        prefs.edit { putInt("lighting",lighting) }
    }
    var themeSwipe by mutableStateOf(prefs.getBoolean("swipe",true))
        private set
    fun toggleEffects(key:String) {
        val next=when(key) {
            "music"->!music
            "recapSound"->!recapSound
            "recapBody"->!recapBody
            "fade"->!themeFade
            "swipe"->!themeSwipe
            else->return
        }
        prefs.edit { putBoolean(key,next) }
        when(key) {
            "music"->music=next
            "recapSound"->recapSound=next
            "recapBody"->recapBody=next
            "fade"->themeFade=next
            "swipe"->themeSwipe=next
        }
    }
    var environments by mutableStateOf(false)
    // Progressive may mask the floor outside the immersion portal. A dedicated
    // mixed session keeps the whole work plane visible in the emulator.
    var fullFloor by mutableStateOf(prefs.getBoolean("fullFloor",simulatedDevice))
        private set
    fun toggleFloor() {
        fullFloor=!fullFloor
        prefs.edit { putBoolean("fullFloor",fullFloor) }
    }
    val mixed get()=fullFloor && (page==Page.PLAY || page==Page.ORGANIZE || page==Page.RESULT || page==Page.STATS)
    var crownLevel by mutableIntStateOf(0)
        private set
    fun crown(value:Int) {
        crownLevel=value.coerceIn(0,100)
        if(!design) coverage=if(mixed) 20 else crownLevel
        if(mixed) return
        if(crownLevel>50 && playing) pauseMenu()
        if(crownLevel==0 && page==Page.PLAY) lift()
    }
    private var quick=false
    private val preferenceKey get()="hero.${hero.id}.cleaning"
    private fun previousChoices():Map<Area,Dirt> {
        val saved=prefs.getString(preferenceKey,"").orEmpty().split(",")
        return room.surfaces.filter { it.area.cleanable }.mapNotNull { surface->
            val entry=saved.firstOrNull { it.startsWith(surface.area.name+"=") }
            val dirt=Dirt.entries.find { it.name==entry?.substringAfter("=") }
            dirt?.let { surface.area to it }
        }.toMap().ifEmpty { mapOf(Area.FLOOR to Dirt.LEAVES) }
    }
    fun openMode(target:Page) {
        if(page!=Page.LOBBY || dialog!=null) return
        quick=target==Page.PLAY
        if(target==Page.ORGANIZE) {
            guide=GuideMotion()
            arrangement.begin(hero.id,roomSlot)
            startClock()
            sorted=0
            if(!simulatedDevice || room.demo || arrangement.ideal!=null) {
                rescanArrangement()
                return
            }
            arrangement.inspect(room)
        }
        changePage(if(quick) Page.SETUP else target)
        if(page==Page.SCAN) request=SPACE
        else if(quick) { quick=false; start() }
    }
    fun rescanArrangement() {
        if(arrangement.example && page==Page.ORGANIZE) {
            arrangement.receive(arrangement.ideal!!)
            if(!arrangement.confirmed) arrangement.confirm()
            message="示例复扫完成，未写入个人记录"
            return
        }
        askScan(Page.ORGANIZE)
        request=SPACE
    }
    val canSetTarget get()=design && !room.demo && baseline.isNotEmpty() && baseline.all { it in room.furniture }
    fun saveIdeal() {
        if(canSetTarget) {
            val objects=room.furniture.map { item->layout.getOrNull(baseline.indexOf(item)) ?: item }
            ideals.save(hero.id,Blueprint.capture(room.copy(detected=objects)))
            savedLayout=layout
            message="试摆方案已设为整理目标，回大厅选择整理即可对比"
            dialog=null
            return
        }
        if(room.demo || page!=Page.ORGANIZE || arrangement.current?.items.isNullOrEmpty()) return
        arrangement.save(hero.id)
        dialog=null
        message="已保存理想房间，变化后再扫描即可对比"
    }
    private fun enterScannedMode() {
        if(scanNext==Page.ORGANIZE) {
            if(scanFrom==Page.LOBBY) startClock()
            if(rehearsal) arrangement.sample(room)
            else arrangement.inspect(room)
        }
        changePage(scanNext)
        if(quick && page==Page.SETUP) { quick=false; start() }
    }
    var guide=GuideMotion()
    var cloth by mutableStateOf(false)
    val clothFilter=ClothContact()
    var usedCloth by mutableStateOf(false)
    var sortingResult by mutableStateOf(false)
    var sortingPractice by mutableStateOf(false)
    var statTab by mutableIntStateOf(0)
    fun weeklyGoal(by:Int) { saveHero(hero.copy(weeklyMinutes=(hero.weeklyMinutes+by).coerceIn(5,300))) }
    fun portrait(n:Int) { if(n in 0..3) saveHero(hero.copy(face=n)) }
    val isPreview get()=if(sortingResult) sortingPractice else practice && (!usedGrip || assisted || simulatedDevice || !gripOnly)
    val motionTime get()=when {
        sortingResult -> guide.ms
        isPreview -> round.motionMs
        else -> round.activeMs
    }
    val energy get()=when {
        sortingResult -> Chore.TIDY.energy(guide.ms,hero.weight)
        isPreview -> round.reference.entries.sumOf { (c,ms)->c.energy(ms,hero.weight) }
        else -> round.kcal(hero.weight)
    }
    val activityType get()=if(sortingResult) Chore.TIDY else
        (if(isPreview) round.reference else round.work).maxByOrNull { it.value }?.key ?:
            Chore.forSurface(mask.surface.area,if(usedGrip || usedTracker) Implement.entries[implementIndex] else null)
    val energySource get()=when {
        sortingResult && sortingPractice -> "模拟整理"
        sortingResult -> "引导期间移动"
        confirmedChore -> "本人确认"
        isPreview -> "练习参考"
        usedGrip -> "握杆估算"
        usedCloth -> "贴面擦拭"
        usedTracker -> "追踪器"
        else -> "校准工具"
    }
    private var began=0L
    private var elapsed=0L
    val design get()=page==Page.DESIGN
    val playing get()=page==Page.PLAY && !paused && dialog==null && !scanning
    var confirmedChore by mutableStateOf(false)
        private set
    private var gripOnly=true
    private var settledDay:LocalDate?=null
    val canConfirmChore get()=page==Page.RESULT && !sortingResult && dialog==null && !simulatedDevice &&
        !room.demo && !confirmedChore && usedGrip && gripOnly && round.activeMs>=1000 && settledDay!=null
    val practice get()=!confirmedChore && (room.demo || simulatedDevice || assisted || usedGrip || (tool==null && !usedTracker && !usedCloth))
    val calorie get()=energyText(energy)
    val clearedArea get()=round.masks.sumOf { it.sweptArea }
    private val legacyLayoutKey get()="hero.${hero.id}.layout_"+(room.surfaces+baseline.filter { it.area==Area.CHAIR }).joinToString { "${it.area}:${(it.width*10).roundToInt()}:${(it.depth*10).roundToInt()}" }

    val layoutKey get()=legacyLayoutKey+if(roomSlot==0 && planSlot==0) "" else ".room$roomSlot.plan$planSlot"
    private fun saveHero(h:Hero) {
        profiles.save(h)
        hero=h
        heroes=profiles.all()
    }
    fun create() {
        face=heroes.size%4
        starter=Glove.MINT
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
        shellVisible=result.shell!=null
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
            val h=Hero(heroes.size,name,face,glove=starter.takeIf { it.level==1 } ?: Glove.MINT)
            saveHero(h)
            login(h)
        } else enterScannedMode()
    }
    val lastPlayer get()=heroes.firstOrNull { it.id==prefs.getInt("lastPlayer",-1) }
    fun quickPlay(h:Hero) {
        if(page!=Page.ROLES || h !in heroes) return
        login(h)
        if(dialog==null) openMode(Page.PLAY)
    }
    fun login(h:Hero) {
        if(h !in heroes) return
        today=date()
        val welcome=Festival.on(today)!=null && h.welcomed!=today.toString()
        prefs.edit { putInt("lastPlayer",h.id) }
        saveHero(h.enter(today))
        roomSlot=prefs.getInt("hero.${h.id}.room",0).coerceIn(0,2)
        ideals.slot=roomSlot
        planSlot=0
        showGlove=prefs.getBoolean("hero.${h.id}.gauntlet",true)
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
        if(holding && target!=Page.PLAY) grip(false)
        if(cloth && target!=Page.PLAY) enableCloth(false)
        selection=null
        toolMenu=false
        if(target==Page.SETUP) { tool=null; configuring=false; useTracker=false }
        if(target==Page.LOBBY && room.demo) rehearsal=false
        if(target==Page.SETUP || target==Page.DESIGN) {
            if(room.demo && !rehearsal) { askScan(target); return }
        }
        lift()
        preview=false
        pick=null
        gaze=-1
        if(target==Page.DESIGN) {
            coverage=100
            savedLayout=layout
        }
        if(target!=Page.RESULT) paused=false
        if(target==Page.STATS) statTab=0
        page=target
        if(target!=Page.DESIGN) coverage=if(mixed) 20 else crownLevel
        compact=target==Page.DESIGN
        dialog=null
        if(target==Page.ROLES) { tracked=false; rehearsal=false; selection=null }
        environments=false
        message=when(target) {
            Page.DESIGN -> "看向家具，右手捏合提起，左手捏合旋转"
            Page.PLAY -> when {
                simulatedDevice -> "拖动左侧地图清扫，或播放演示"
                tool!=null -> "按住右手柄侧握键清扫，请先原地测试直推和抬起"
                else -> "收起控制台后，右手瞄准污渍，捏合并扫动"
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
            Dialog.EXIT,Dialog.HOLIDAY,Dialog.REPLACE_IDEAL -> dialog=null
            Dialog.DISCARD -> dialog=Dialog.LEAVE
            Dialog.OVERWRITE -> dialog=null
            Dialog.OVERWRITE_AND_EXIT -> dialog=Dialog.DISCARD
            Dialog.LEAVE -> resumeMode()
            null -> when(page) {
                Page.ROLES -> dialog=Dialog.EXIT
                Page.LOBBY -> when {
                    compact -> compact=false
                    environments -> environments=false
                    else -> changePage(Page.ROLES)
                }
                Page.CREATE -> changePage(Page.ROLES)
                Page.SCAN -> { quick=false; changePage(scanFrom) }
                Page.SETUP -> if(toolMenu) { toolMenu=false; message="" } else if(configuring) { configuring=false; message="" } else changePage(Page.LOBBY)
                Page.DESIGN -> if(!compact) compact=true else if(layout!=savedLayout || pick!=null) pauseMenu() else changePage(Page.LOBBY)
                Page.RESULT -> dialog=Dialog.ENCOURAGE
                Page.PLAY -> pauseMenu()
                Page.ORGANIZE -> when {
                    compact -> compact=false
                    arrangement.annotation!=null -> { arrangement.annotation=null; selection=null }
                    arrangement.restored>0 -> finishSorting()
                    else -> changePage(Page.LOBBY)
                }
                else -> changePage(Page.LOBBY)
            }
        }
    }
    fun switchTheme(next:Realm) {
        realm=next
        round.realm=next
    }
    fun nextTheme() {
        if(dialog!=null || request.isNotEmpty() || scanning) return
        if(canPreview || page==Page.PLAY || page==Page.ORGANIZE)
            switchTheme(Realm.entries[(realm.ordinal+1)%Realm.entries.size])
    }
    private fun startClock() { began=SystemClock.elapsedRealtime(); elapsed=0; paused=false }
    fun elapsedSeconds()=(elapsed + if(paused || began==0L) 0L else SystemClock.elapsedRealtime()-began)/1000
    val hasProgress get()=when(page) {
        Page.PLAY -> round.remaining<round.total
        Page.ORGANIZE -> arrangement.restored>0
        Page.DESIGN -> layout!=savedLayout
        else -> false
    }
    fun pauseMenu() {
        if(page!=Page.PLAY && page!=Page.ORGANIZE && !design) return
        if(request.isNotEmpty() || scanning) return
        if(!paused) pause()
        pick=null
        gaze=-1
        dialog=Dialog.LEAVE
    }
    fun resumeMode() {
        if(dialog!=Dialog.LEAVE) return
        if(paused) pause()
        if(!paused) dialog=null
    }
    fun leaveMode(discard:Boolean=false) {
        if(dialog!=Dialog.LEAVE && dialog!=Dialog.DISCARD) return
        if(hasProgress && !discard) { dialog=Dialog.DISCARD; return }
        if(design && discard) layout=savedLayout
        changePage(Page.LOBBY)
    }
    fun pause() {
        if(paused && !design && coverage>50) return
        if(holding) grip(false)
        val now=SystemClock.elapsedRealtime()
        clothFilter.release()
        if(page==Page.ORGANIZE) guide.sample(null,now)
        if(!paused && began!=0L) elapsed+=now-began else if(paused && began!=0L) began=now
        paused=!paused
        if(!paused && dialog==Dialog.LEAVE) dialog=null
        lift()
        preview=false
    }
    fun lift() { round.lift(); cursor=null; handAim=null }
    fun start():Boolean {
        if((room.demo && !rehearsal) || page!=Page.SETUP) return false
        val game=Round(room,choices,date().toEpochDay().toInt(),exclusions)
        if(game.masks.isEmpty()) { message="没有可用区域，请重新扫描"; return false }
        if(!rehearsal) prefs.edit { putString(preferenceKey,choices.entries.joinToString(",") { it.key.name+"="+it.value.name }) }
        active=0
        singlePass=false
        round=game
        lastSound=0L
        game.realm=realm
        assisted=false
        usedGrip=false
        usedCloth=false
        cloth=false
        sortingResult=false
        sortingPractice=false
        usedTracker=false
        confirmedChore=false
        gripOnly=true
        settledDay=null
        useTracker=false
        revision++
        startClock()
        began=0L
        changePage(Page.PLAY)
        compact=true
        return true
    }
    fun enableCloth(value:Boolean) {
        lift()
        clothFilter.release()
        cloth=value && mask.surface.area!=Area.FLOOR
        if(cloth && !tracked) request=HAND
    }
    fun selectMask(i:Int) { enableCloth(false); preview=false; active=i; revision++ }
    fun sweep(p: Point, physical:Boolean=false,estimate:Boolean=false) {
        if(cloth && (!physical || !compact || coverage==0)) return
        if(useTracker && (!physical || !trackerCalibrated || coverage==0 || !compact)) return
        if(coverage>50 || !playing || holding!=estimate || (tool!=null && !physical && !simulatedDevice)) return
        val now=SystemClock.elapsedRealtime()
        val was=mask
        val measured=estimate || (physical && (tool!=null || useTracker || cloth) && !simulatedDevice)
        val type=Chore.forSurface(was.surface.area,if(estimate || useTracker) Implement.entries[implementIndex] else null)
        val amount=round.stroke(was,p,now,measured,radius,type)
        cursor=p
        if(!measured && amount>0) assisted=true
        if(amount>0) {
            if(useTracker) usedTracker=true
            if(cloth) usedCloth=true
            if(!estimate) gripOnly=false
            if(began==0L) began=now
            revision++
            if(now-lastSound>175 || round.remaining==0) lastSound=now
        }
        if(round.remaining==0) finishCleaning()
        else if(was.left==0) {
            lift()
            enableCloth(false)
            active=round.masks.indexOfFirst { it.left>0 }
        }
    }
    fun finishCleaning() {
        if(page!=Page.PLAY || round.remaining==round.total) return
        if(!paused) pause()
        today=date()
        sortingResult=false
        settledDay=today
        earned=if(practice) 0 else max(1,round.percent)
        val line="$energySource   ${round.percent}%   ·   ${clockText(elapsedSeconds())}   ·   ${decimal(clearedArea)} m²   ·   ≈ $calorie kcal"
        val history=hero.record(today,line,earned,real=!practice)
        saveHero(if(practice) history else history.logWorkout(today,motionTime,energy,clearedArea))
        congratulate()
        changePage(Page.RESULT)
    }
    // Promote only a continuous, user-confirmed real tool session. Keep one
    // history item and label its provenance, even when no tracker is present.
    fun confirmChore() {
        if(!canConfirmChore) return
        val day=settledDay ?: return
        confirmedChore=true
        earned=max(1,round.percent)
        val line="本人确认打扫   ${round.percent}%  ·  ${clockText(elapsedSeconds())}  ·  单手估算 ≈ $calorie kcal"
        saveHero(hero.copy(records=hero.records.drop(1)).record(day,line,earned,real=true)
            .logWorkout(day,motionTime,energy,clearedArea))
        congratulate()
    }
    private fun congratulate() {
        encouragement=when {
            practice && round.percent==100 -> "最后一小块也被你找到了！这次练习清除了全部污渍，最高 ${round.peak} 连击。"
            practice && hero.records.size==1 -> "第一次出发就清出了 ${decimal(clearedArea)} 平方米！今天你已经迈出了最难的第一步。"
            practice -> "你刚刚清出了 ${decimal(clearedArea)} 平方米，拿到 ${round.peak} 连击。哪怕只扫一条，也值得为自己高兴。"
            earned>0 && (hero.xp-earned)/100<hero.xp/100 && hero.cleaned>1 -> "升级到 Lv. ${hero.level}！这七天你打扫了 ${hero.week(today)} 次。去个人主页看看你的新进度吧。"
            hero.cleaned==1 -> "今天是你第一次戴上头显打扫，恭喜你！最难的第一步，你已经做到了。"
            hero.streak>1 -> "你已经连续打扫了 ${hero.streak} 天！最近 7 天一共动手 ${hero.week(today)} 次，太棒了！"
            else -> "最近 7 天，你已经打扫了 ${hero.week(today)} 次。每次动手，家里就多一块干净的地方！"
        }
    }
    fun finishSorting() {
        if(page!=Page.ORGANIZE || arrangement.restored==0) return
        if(!paused) pause()
        sorted=arrangement.restored
        sortingResult=true
        sortingPractice=arrangement.example || simulatedDevice
        earned=if(sortingPractice) 0 else sorted*5
        today=date()
        if(!sortingPractice) {
            val line="整理   $sorted 件   ·   ${clockText(elapsedSeconds())}   ·   ≈ $calorie kcal"
            saveHero(hero.record(today,line,earned,items=sorted).logWorkout(today,motionTime,energy,0.0,sorted))
        }
        encouragement=if(sortingPractice) "你完成了 $sorted 件家具的归位演练。下次就从最碍事的那件开始吧！"
            else "复扫确认 $sorted 件家具回到了原位。给自己留出的这片空间，值得庆祝！"
        changePage(Page.RESULT)
    }
    fun move(u:Float,v:Float) {
        if(!design || paused || dialog!=null) return
        val item=layout.getOrNull(selected) ?: return
        val target=room.floor.world(u,v)
        val moved=item.copy(x=target.x,z=target.z)
        if(!canPlace(selected,moved)) {
            message="与家具重叠或超出边界  ·  已保留上一个位置"; return
        }
        layout=layout.toMutableList().also { it[selected]=moved }
        message="虚拟${item.area.title}已移动  ·  现实家具仍在原位"
    }
    fun nudge(dx:Float,dz:Float) {
        val item=layout[selected]
        val pt=room.floor.uv(item.x+dx,item.y,item.z+dz)
        move(pt.x,pt.z)
    }
    private fun encodedLayout():String {
        val f=room.floor
        return layout.mapIndexed { i,item ->
            val original=baseline[i]
            val angle=item.yaw-original.yaw
            listOf(item.x-f.x,item.z-f.z,angle,original.area.name,original.width,original.depth).joinToString(",")
        }.joinToString(";")
    }
    fun requestSave(exit:Boolean=false) {
        if(!design || pick!=null || (if(exit) dialog!=Dialog.DISCARD else dialog!=null)) return
        val previous=prefs.getString(layoutKey,null)
        if(previous!=null && previous!=encodedLayout()) {
            dialog=if(exit) Dialog.OVERWRITE_AND_EXIT else Dialog.OVERWRITE
            return
        }
        save()
        if(exit) leaveMode()
    }
    fun confirmOverwrite() {
        if(!design || (dialog!=Dialog.OVERWRITE && dialog!=Dialog.OVERWRITE_AND_EXIT)) return
        val exit=dialog==Dialog.OVERWRITE_AND_EXIT
        dialog=if(exit) Dialog.DISCARD else null
        save()
        if(exit) leaveMode()
    }
    fun save() {
        prefs.edit { putString(layoutKey,encodedLayout()) }
        savedLayout=layout
        message="$roomTitle · $planTitle 已保存，清扫边界保持不变"
    }
    fun restore() {
        if(!design || paused || dialog!=null) return
        val entries=prefs.getString(layoutKey,null)?.split(";")?.takeIf { it.size==baseline.size }
        if(entries==null) { message="当前房型还没有已存方案"; return }
        val result=baseline.mapIndexed { i,item ->
            val v=entries[i].split(",")
            fun number(j:Int)=v.getOrNull(j)?.toFloatOrNull()?.takeIf { it.isFinite() }
            fun mismatch() { message="家具或房间尺寸已变化，保留当前布局" }
            if(v.size>=6 && (v[3]!=item.area.name || abs((number(4) ?: 0f)-item.width)>.08f ||
                        abs((number(5) ?: 0f)-item.depth)>.08f)) return mismatch()
            val x=room.floor.x+(number(0) ?: return mismatch())
            val z=room.floor.z+(number(1) ?: return mismatch())
            val yaw=number(2) ?: return mismatch()
            val turns=((yaw-if(v.size>=6) 0f else item.yaw)*2/PI).roundToInt()
            // Preserve untouched measured pieces exactly. Some partially
            // occluded scan boxes overlap by design, unlike an edited piece.
            if(abs(item.x-x)<.001f && abs(item.z-z)<.001f && turns%4==0) item
            else HeldPiece(i,x,z,turns).landing(item)
        }
        val obstacles=result+room.furniture.filterNot { it in baseline }
        if(result.indices.all { i->result[i]==baseline[i] || result[i].fitsInside(room.floor,obstacles) }) { layout=result; savedLayout=result; message="已载入布局 · $planTitle" }
        else message="与本次扫描范围不符，无法载入"
    }
}

fun clockText(seconds:Long)=String.format(java.util.Locale.US,"%02d:%02d",seconds/60,seconds%60)
