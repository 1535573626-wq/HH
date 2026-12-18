package com.hh.sweepscape

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hh.sweepscape.content.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*

@RunWith(AndroidJUnit4::class)
class SessionTest {
    private val context=InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun calibratedGripNeedsExplicitConfirmationAndNeverDuplicatesARecord() {
        for(sim in listOf(true,false)) {
            val prefs=context.getSharedPreferences("test-chore",0)
            prefs.edit().clear().commit()
            val s=Session(prefs,sim)
            s.create()
            s.confirmName()
            s.scanned(Room.studio().copy(demo=false))
            s.crown(25)
            s.changePage(Page.SETUP)
            s.choices=mapOf(Area.FLOOR to Dirt.DUST)
            s.tracked=true
            s.startWithTool()
            val palm=Palm(0f,.82f,-1f,true)
            s.focus=Point(0f,-1.65f)
            s.focusTime=100L
            s.gripFrame(palm,0f,100L)
            s.gripFrame(palm,1f,120L)
            repeat(5) { s.gripFrame(palm,0f,140L+it*20) }
            s.gripFrame(palm,1f,240L)
            assertTrue(s.usedGrip)
            s.sweep(Point(.5f,.5f),estimate=true)
            s.round.lift()
            repeat(15) { s.round.stroke(s.mask,Point(.5f+it*.01f,.5f),it*100L,true) }
            s.finishCleaning()
            assertTrue(s.practice)
            assertEquals(!sim,s.canConfirmChore)
            s.confirmChore()
            s.confirmChore()
            assertEquals(1,s.hero.records.size)
            assertEquals(if(sim) 0 else 1,s.hero.cleaned)
            assertEquals(!sim,s.hero.records.single().contains("本人确认"))
            assertFalse(s.canConfirmChore)
            assertEquals(if(sim) 0 else 1,s.hero.activity.sumOf { it.sessions })
        }
    }

    @Test fun trackedToolRequiresCalibrationAndVisibleFloor() {
        val prefs=context.getSharedPreferences("test-tracked-tool",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,false)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.crown(20)
        s.changePage(Page.SETUP)
        s.chooseImplement(Implement.BROOM)
        s.useTracker=true
        s.choices=mapOf(Area.FLOOR to Dirt.DUST,Area.TABLE to Dirt.MUD)
        s.startWithTool()
        assertTrue(s.useTracker)
        assertFalse(s.holding)
        assertEquals(.18f,s.radius,.001f)
        assertEquals(1,s.round.masks.size)
        val c=Point(.5f,.5f)
        s.sweep(c,true)
        s.trackerPose=HeadPose(7,Point(0f,0f),.08f,android.os.SystemClock.elapsedRealtime())
        s.calibrateTracker()
        assertTrue(s.trackerCalibrated)
        s.sweep(c)
        s.crown(0)
        s.sweep(c,true)
        s.crown(65)
        assertTrue(s.paused)
        s.sweep(c,true)
        assertEquals(0,s.mask.sweptCells)
        s.crown(20)
        s.pause()
        s.sweep(c,true)
        assertTrue(s.clearedArea>0)
        assertFalse(s.practice)
        s.finishCleaning()
        assertEquals(1,s.hero.cleaned)
        s.changePage(Page.SETUP)
        assertFalse(s.useTracker)
    }

    @Test fun layoutsAndThemesPreserveCleaning() {
        val prefs=context.getSharedPreferences("test-session",0)
        prefs.edit().clear().commit()
        val s=Session(prefs)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.changePage(Page.SETUP)
        assertTrue(s.start())
        s.sweep(Point(.1f,.4f))
        s.sweep(Point(.9f,.4f))
        val before=s.mask.cells.copyOf()
        val score=s.round.score
        val initial=s.realm
        s.nextTheme()
        assertNotEquals(initial,s.realm)
        assertEquals(s.realm,s.round.realm)
        assertArrayEquals(before,s.mask.cells)
        s.switchTheme(Realm.VILLA)
        s.changePage(Page.DESIGN)
        s.nudge(.25f,0f)
        assertNotEquals(s.baseline,s.layout)
        s.save()
        val restored=Session(prefs)
        restored.login(restored.heroes.single())
        restored.changePage(Page.DESIGN)
        assertEquals(Page.SCAN,restored.page)
        restored.scanned(Room.studio().copy(demo=false))
        restored.restore()
        assertEquals(s.layout,restored.layout)
        s.changePage(Page.PLAY)
        assertEquals(score,s.round.score)
        assertArrayEquals(before,s.mask.cells)
        assertEquals(s.baseline,s.room.furniture)
    }

    @Test fun firstScanRequiredThenReuseAndBackToExit() {
        val prefs=context.getSharedPreferences("test-scan",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,simulatedDevice=false)
        s.create()
        s.confirmName()
        s.reuseRoom()
        s.scanned(Room.studio())
        assertEquals(Page.SCAN,s.page)
        assertTrue(s.heroes.isEmpty())
        s.scanned(Room.studio().copy(demo=false))
        assertEquals(Page.LOBBY,s.page)
        s.dialog=null
        s.weigh(3)
        s.create()
        s.confirmName()
        assertTrue(s.reuse)
        s.reuseRoom()
        assertEquals(Page.LOBBY,s.page)
        s.dialog=null
        assertEquals(65,s.hero.weight)
        val captured=s.room
        s.openMode(Page.ORGANIZE)
        if(!s.simulatedDevice) {
            assertEquals(Page.SCAN,s.page)
            assertEquals(SPACE,s.request)
            s.request=""
            s.scanned(captured)
        }
        s.saveIdeal()
        val shifted=captured.copy(detected=captured.furniture.map { it.copy(z=it.z+.61f) })
        s.askScan(Page.ORGANIZE)
        s.scanned(shifted)
        assertEquals(2,s.arrangement.comparison!!.changes.size)
        assertEquals(0,s.arrangement.restored)
        s.askScan(Page.ORGANIZE)
        s.scanned(captured)
        assertEquals(2,s.arrangement.restored)
        s.finishSorting()
        s.finishSorting()
        assertEquals(10,s.hero.xp)
        s.back()
        assertEquals(Dialog.ENCOURAGE,s.dialog)
        s.back()
        assertEquals(Page.LOBBY,s.page)
        s.back()
        assertEquals(Page.ROLES,s.page)
        s.back()
        assertEquals(Dialog.EXIT,s.dialog)
        s.back()
        assertNull(s.dialog)
        val restored=Session(prefs)
        assertEquals(68,restored.heroes.first().weight)
        assertEquals(0,restored.heroes.first().xp)
        assertEquals(2,restored.heroes.last().sorted)
    }

    @Test fun partialPracticeOnlySettlesOnceAndRestoresBackground() {
        val prefs=context.getSharedPreferences("test-partial",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,simulatedDevice=false)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.crown(105)
        assertEquals(100,s.coverage)
        s.crown(22)
        s.changePage(Page.SETUP)
        s.start()
        assertEquals(22,s.coverage)
        s.finishCleaning()
        assertEquals(Page.PLAY,s.page)
        s.sweep(Point(.2f,.4f))
        s.finishCleaning()
        s.finishCleaning()
        assertEquals(Page.RESULT,s.page)
        assertEquals(1,s.hero.records.size)
        assertEquals(0,s.hero.cleaned)
        assertEquals(0,s.hero.xp)
        s.back()
        assertEquals(Dialog.ENCOURAGE,s.dialog)
        s.back()
        assertEquals(22,s.coverage)
    }

    @Test fun dailyWelcomeAndSkinBelongToOneHero() {
        val prefs=context.getSharedPreferences("test-gifts",0)
        prefs.edit().clear().commit()
        var d=java.time.LocalDate.of(2026,10,31)
        val s=Session(prefs,true) { d }
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        assertEquals(Dialog.HOLIDAY,s.dialog)
        s.equip(Glove.PUMPKIN)
        s.login(s.heroes.single())
        assertNull(s.dialog)
        d=d.plusDays(1)
        val tomorrow=Session(prefs,true) { d }
        tomorrow.login(tomorrow.heroes.single())
        assertNull(tomorrow.dialog)
        assertEquals(Glove.PUMPKIN,tomorrow.hero.glove)
        tomorrow.create()
        tomorrow.confirmName()
        tomorrow.scanned(Room.studio().copy(demo=false))
        assertFalse(tomorrow.hero.owns(Glove.PUMPKIN))
    }

    @Test fun onlyExistingEmulatorPlayerCanRehearseAfterFailedScan() {
        val prefs=context.getSharedPreferences("test-rehearsal",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,true)
        s.create()
        s.confirmName()
        s.scanFailed=true
        assertFalse(s.canRehearse)
        s.scanned(Room.studio().copy(demo=false))
        for(simulated in listOf(false,true)) {
            val r=Session(prefs,simulated)
            r.login(r.heroes.single())
            r.changePage(Page.SETUP)
            assertFalse(r.canRehearse)
            r.scanFailed=true
            r.rehearse()
            assertEquals(if(simulated) Page.SETUP else Page.SCAN,r.page)
            assertEquals(simulated,r.start())
            assertTrue(r.practice)
        }
    }

    @Test fun calibratedInputSeparatesPracticeFromRealRecords() {
        val prefs=context.getSharedPreferences("test-source",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,false)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.changePage(Page.SETUP)
        s.start()
        s.sweep(Point(.5f,.5f),true)
        s.finishCleaning()
        assertEquals(0,s.hero.cleaned)
        s.changePage(Page.SETUP)
        s.latest=ToolPose(0f,.65f,0f,0f,-1f)
        s.poseTime=android.os.SystemClock.elapsedRealtime()
        s.calibrate()
        assertNotNull(s.tool)
        s.start()
        s.sweep(Point(.5f,.5f),false)
        assertEquals(s.round.total,s.round.remaining)
        s.sweep(Point(.5f,.5f),true)
        assertTrue(s.clearedArea>0)
        s.finishCleaning()
        assertEquals(1,s.hero.cleaned)
        assertTrue(s.encouragement.contains("第一次"))
        assertTrue(s.hero.xp>0)
    }

    @Test fun quickCleanRestoresChoicesWithoutReusingToolOrCoordinates() {
        val prefs=context.getSharedPreferences("test-quick",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,true)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.openMode(Page.SETUP)
        s.choices=mapOf(Area.WINDOW to Dirt.WATER)
        s.start()
        s.changePage(Page.LOBBY)
        s.openMode(Page.PLAY)
        assertEquals(Page.PLAY,s.page)
        assertTrue(s.compact)
        val fresh=Session(prefs,true)
        fresh.login(fresh.heroes.single())
        fresh.dialog=null
        fresh.openMode(Page.PLAY)
        assertEquals(Page.SCAN,fresh.page)
        assertEquals(SPACE,fresh.request)
        fresh.request=""
        fresh.scanned(Room.studio().copy(demo=false))
        assertEquals(Page.PLAY,fresh.page)
        assertEquals(Area.WINDOW,fresh.mask.surface.area)
        assertEquals(Dirt.WATER,fresh.mask.dirt)
        assertNull(fresh.tool)
    }

    @Test fun idealIsPersonalAndProxiesNeverBecomeMeasuredFurniture() {
        val prefs=context.getSharedPreferences("test-ideal",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,true)
        s.create()
        s.confirmName()
        val empty=Room(listOf(Room.studio().floor),false)
        s.scanned(empty)
        s.dialog=null
        s.openMode(Page.ORGANIZE)
        assertTrue(s.arrangement.current!!.items.isEmpty())
        s.saveIdeal()
        assertNull(IdealStore(prefs).load(s.hero.id))
        s.arrangement.annotation=Area.CHAIR
        s.arrangement.mark(empty.floor.copy(width=.6f,depth=.6f),empty.floor)
        s.saveIdeal()
        assertEquals(Area.CHAIR,IdealStore(prefs).load(0)!!.items.single().area)
        assertNull(IdealStore(prefs).load(1))
        val comparison=RoomComparison(IdealStore(prefs))
        comparison.begin(0)
        comparison.receive(Blueprint.capture(empty))
        assertFalse(comparison.confirmed)
        comparison.confirm()
        assertEquals(Difference.UNSEEN,comparison.change!!.kind)
        assertEquals(0,comparison.restored)
    }

    @Test fun cancellingScanRejectsLateResultsAndKeepsOriginalRoom() {
        val prefs=context.getSharedPreferences("test-cancel",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,true)
        s.create()
        s.confirmName()
        s.request=SPACE
        s.scanning=true
        s.back()
        val original=Room.studio().copy(demo=false)
        s.scanned(original)
        assertEquals(Page.CREATE,s.page)
        assertTrue(s.heroes.isEmpty())
        s.confirmName()
        s.scanned(original)
        s.dialog=null
        s.openMode(Page.ORGANIZE)
        s.saveIdeal()
        s.rescanArrangement()
        s.scanning=true
        s.back()
        s.scanned(Room(listOf(original.floor),false))
        assertEquals(Page.ORGANIZE,s.page)
        assertFalse(s.scanning || s.scanFailed || s.canRehearse)
        assertEquals(original,s.room)
        assertEquals(2,s.arrangement.current!!.items.size)
        assertEquals(0,s.arrangement.restored)
    }

    @Test fun designUsesCompactFullSpaceAndRejectsBadDrops() {
        val prefs=context.getSharedPreferences("test-pick",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,false)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.dialog=null
        s.crown(26)
        s.openMode(Page.DESIGN)
        assertTrue(s.compact)
        s.crown(5)
        assertEquals(100,s.coverage)
        s.preview(0,Point(90f,90f))
        s.drop(true)
        assertNull(s.pick)
        assertEquals(s.baseline,s.layout)
        s.preview(0,Point(0f,-1f),true)
        s.drop(false)
        assertEquals(s.baseline,s.layout)
        s.preview(0,Point(0f,-1f),true)
        s.drop(true)
        assertNotEquals(s.baseline,s.layout)
        s.saveIdeal()
        assertNotNull(IdealStore(prefs).load(s.hero.id))
        s.back()
        assertEquals(Page.LOBBY,s.page)
        assertEquals(5,s.coverage)
    }

    @Test fun simulatedReportUsesReferenceOnlyAndPersistsPreferences() {
        val prefs=context.getSharedPreferences("test-week",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,true)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.dialog=null
        s.weeklyGoal(15)
        s.portrait(2)
        s.changePage(Page.SETUP)
        s.choices=mapOf(Area.FLOOR to Dirt.DUST)
        s.start()
        s.crown(98)
        assertTrue(s.mixed)
        assertEquals(20,s.coverage)
        s.sweep(Point(.2f,.6f))
        s.lift()
        repeat(16) { s.round.stroke(s.mask,Point(.3f+it*.01f,.6f),it*100L,false) }
        s.finishCleaning()
        assertEquals(Page.RESULT,s.page)
        assertTrue(s.isPreview)
        assertTrue(s.energy>0)
        assertTrue(s.hero.activity.isEmpty())
        assertTrue(s.hero.records.single().contains("练习参考"))
        val fresh=Session(prefs,true)
        val profile=fresh.lastPlayer!!
        assertEquals(2,profile.face)
        assertEquals(45,profile.weeklyMinutes)
        assertEquals(0,profile.cleaned)
        fresh.quickPlay(profile)
        assertEquals(Page.SCAN,fresh.page)
        assertEquals(SPACE,fresh.request)
    }

    @Test fun roomTargetsAndLayoutSlotsAreIndependent() {
        val prefs=context.getSharedPreferences("test-multiple",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,false)
        val room=Room.studio().copy(demo=false)
        s.create()
        s.confirmName()
        s.scanned(room)
        s.dialog=null
        s.openMode(Page.DESIGN)
        s.save()
        val a=s.layoutKey
        val original=s.layout
        s.nextPlan()
        s.nudge(.25f,0f)
        val moved=s.layout
        assertNotEquals(moved,original)
        s.save()
        assertNotEquals(a,s.layoutKey)
        s.nextPlan()
        s.nextPlan()
        s.restore()
        assertEquals(original,s.layout)
        s.nextPlan()
        s.restore()
        assertEquals(moved,s.layout)
        s.changePage(Page.SETTINGS)
        val ideals=IdealStore(prefs)
        ideals.save(s.hero.id,Blueprint.capture(room))
        s.selectRoom(1)
        assertTrue(s.room.demo)
        s.askScan()
        s.scanned(room)
        assertNotEquals(a,s.layoutKey)
        ideals.slot=1
        assertNull(ideals.load(s.hero.id))
        val fresh=Session(prefs,false)
        fresh.login(fresh.heroes.single())
        assertEquals(1,fresh.roomSlot)
    }

    @Test fun emulatorRehearsalCanShowAndVerifyAFreeTargetWithoutXp() {
        val prefs=context.getSharedPreferences("test-guide-demo",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,true)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.dialog=null
        s.openMode(Page.ORGANIZE)
        s.arrangement.sample(s.room)
        val a=s.arrangement
        assertEquals(Difference.MOVED,a.change!!.kind)
        assertNull(a.change!!.guideProblem(s.room.origin,a.current!!.items))
        s.rescanArrangement()
        s.finishSorting()
        assertEquals(1,s.sorted)
        assertEquals(Page.RESULT,s.page)
        assertTrue(s.isPreview)
        assertEquals(0,s.hero.xp)
        assertTrue(s.hero.activity.isEmpty())
        assertTrue(s.hero.records.isEmpty())
    }

    @Test fun overlappingScanBoxesRestoreUnchangedAndRejectInvalidData() {
        val prefs=context.getSharedPreferences("test-float",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,false)
        s.create()
        s.confirmName()
        val f=Surface(Area.FLOOR,1.392f,0f,-1.683f,6.8f,5.7f)
        val first=Surface(Area.CABINET,.135f,.69f,-.46f,.89f,.63f)
        s.scanned(Room(listOf(f),false,listOf(first,first.copy(x=.59f))))
        s.dialog=null
        s.openMode(Page.DESIGN)
        s.save()
        s.restore()
        assertTrue(s.message.startsWith("已载入"))
        assertEquals(s.baseline,s.layout)
        prefs.edit().putString(s.layoutKey,"NaN,0,0;0,0,0").commit()
        s.restore()
        assertTrue(s.message.contains("保留当前布局"))
        assertEquals(s.baseline,s.layout)
    }

    @Test fun palmContactRecordsOnePhysicalWorkoutWithTheCorrectSource() {
        val prefs=context.getSharedPreferences("test-palm",0)
        prefs.edit().clear().commit()
        val s=Session(prefs,false)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.dialog=null
        s.crown(20)
        s.changePage(Page.SETUP)
        s.choices=mapOf(Area.TABLE to Dirt.DUST)
        s.tracked=true
        s.start()
        s.enableCloth(true)
        s.sweep(Point(.4f,.3f))
        assertEquals(0,s.mask.sweptCells)
        s.sweep(Point(.4f,.3f),physical=true)
        s.lift()
        repeat(12) { s.round.stroke(s.mask,Point(.43f+it*.01f,.3f),it*100L,true) }
        s.finishCleaning()
        assertFalse(s.cloth)
        assertEquals(Chore.TABLE,s.activityType)
        assertEquals("贴面擦拭",s.energySource)
        assertEquals(1100L,s.hero.activity.single().ms)
        assertEquals(s.energy,Session(prefs,false).heroes.single().activity.single().kcal,.0001)
    }

    @Test fun newMiniaturesPackagedWithGlbHeader() {
        val names=listOf("vacuum","chair","loft") + Glove.entries.map { "glove${it.ordinal}" } +
            listOf("dust","water","lava").flatMap { family->(0..3).map { "$family$it" } }
        for(name in names) context.assets.open("mini/$name.glb").use {
            assertEquals("glTF",String(it.readNBytes(4)))
        }
    }

    @Test fun tripoVariantsPackaged() {
        for(type in listOf("leaves","mud","confetti","cat_hair")) for(i in 1..4) {
            context.assets.open("tripo/stain_${type}_v$i.glb").use {
                assertEquals("glTF",String(it.readNBytes(4)))
            }
        }
    }
}
