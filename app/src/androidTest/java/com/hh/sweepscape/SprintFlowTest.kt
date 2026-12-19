package com.hh.sweepscape

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hh.sweepscape.content.*
import java.time.LocalDate
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SprintFlowTest {
    private val ctx=InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs=ctx.getSharedPreferences("sprint-flow-test",0)
    private val day=LocalDate.of(2026,10,30)
    private lateinit var s:Session

    @Before fun init() {
        prefs.edit().clear().commit()
        s=Session(prefs,true) { day }
        s.create()
        s.face=1
        s.starter=Glove.CORAL
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
    }

    @Test fun wardrobeSurvivesRestartAndGiftIsPersonal() {
        assertEquals(Glove.CORAL,s.hero.glove)
        s.portrait(3)
        s.equip(Glove.PUMPKIN)
        assertEquals(Glove.CORAL,s.hero.glove)
        val october=Session(prefs,true) { day.plusDays(1) }
        october.login(october.heroes.first())
        assertEquals(Dialog.HOLIDAY,october.dialog)
        october.equip(Glove.PUMPKIN)
        october.login(october.heroes.first())
        assertNull(october.dialog)
        val later=Session(prefs,true) { day.plusDays(2) }
        later.login(later.heroes.first())
        assertEquals(3,later.hero.face)
        assertEquals(Glove.PUMPKIN,later.hero.glove)
        assertTrue(later.hero.owns(Glove.PUMPKIN))
        later.create()
        later.confirmName()
        later.scanned(Room.studio().copy(demo=false))
        assertFalse(later.hero.owns(Glove.PUMPKIN))
        assertEquals(Glove.MINT,later.hero.glove)
    }

    @Test fun pauseStopsScoringAndProtectsProgress() {
        s.openMode(Page.PLAY)
        s.sweep(Point(.5f,.5f))
        assertTrue(s.hasProgress)
        val left=s.round.remaining
        s.pauseMenu()
        assertTrue(s.paused)
        assertEquals(Dialog.LEAVE,s.dialog)
        s.sweep(Point(.45f,.6f))
        assertEquals(left,s.round.remaining)
        s.leaveMode()
        assertEquals(Dialog.DISCARD,s.dialog)
        s.back()
        s.resumeMode()
        assertTrue(s.playing)
        s.pauseMenu()
        s.leaveMode()
        s.leaveMode(true)
        assertEquals(Page.LOBBY,s.page)
        assertTrue(s.hero.records.isEmpty())
    }

    @Test fun designPauseCancelsHeldPieceAndCanResumeAtFullImmersion() {
        s.openMode(Page.DESIGN)
        s.preview(0,Point(0f,-1f),true)
        assertNotNull(s.pick)
        s.pauseMenu()
        assertNull(s.pick)
        s.resumeMode()
        assertFalse(s.paused)
        assertEquals(100,s.coverage)
        s.preview(0,Point(0f,-1f),true)
        s.drop(true)
        assertTrue(s.hasProgress)
        s.pauseMenu()
        s.leaveMode()
        assertEquals(Dialog.DISCARD,s.dialog)
        s.save()
        s.leaveMode()
        assertEquals(Page.LOBBY,s.page)
        assertTrue(prefs.contains(s.layoutKey))
    }

    @Test fun organizeAndMusicDoNotLeakIntoNextMode() {
        s.toggleEffects("music")
        assertFalse(Session(prefs,true).music)
        s.openMode(Page.ORGANIZE)
        s.pauseMenu()
        assertTrue(s.paused)
        s.leaveMode()
        assertEquals(Page.LOBBY,s.page)
        s.openMode(Page.PLAY)
        assertTrue(s.playing)
        s.pauseMenu()
        s.leaveMode()
        assertEquals(Page.LOBBY,s.page)
    }

    @Test fun packagedAssetsCoverAllKitsDirtAndTools() {
        val files=buildSet {
            for(i in 0..3) for(g in Glove.entries) add(runner(i,g))
            addAll(listOf("window","table","floor","cloth","vacuum","washer","broom"))
            for(d in Dirt.entries) {
                add(d.previewModel)
                repeat(4) { add(d.previewModel.removePrefix("mini_")+"_pile"+it) }
            }
        }
        for(file in files) ctx.assets.open("mini/$file.glb").use {
            val header=ByteArray(4)
            assertEquals(4,it.read(header))
            assertEquals("glTF",String(header))
        }
        ctx.resources.openRawResource(R.raw.daybreak).use { assertTrue(it.available()>100000) }
    }

    @Test fun handPickWinsOverCameraAndUncertainFramesKeepTheChoice() {
        s.openMode(Page.SETUP)
        s.toolMenu=true
        s.request=CAMERA
        s.chooseImplement(Implement.WASHER)
        assertTrue(s.request.isEmpty())
        s.completeRecognition(Implement.BROOM)
        assertEquals(Implement.WASHER.ordinal,s.implementIndex)
        assertEquals(Implement.WASHER.widthCm,s.widthCm)
        s.request=CAMERA
        s.completeRecognition(null)
        assertTrue(s.request.isEmpty())
        assertEquals(Implement.WASHER.ordinal,s.implementIndex)
        s.request=CAMERA
        s.completeRecognition(Implement.BROOM)
        assertEquals(Implement.BROOM.ordinal,s.implementIndex)
        assertEquals(Implement.BROOM.widthCm,s.widthCm)
    }

    @Test fun pausedSaveMustNotOverwriteWithoutTheSecondConfirmation() {
        s.openMode(Page.DESIGN)
        s.requestSave()
        val original=prefs.getString(s.layoutKey,null)
        assertNotNull(original)
        s.nudge(.25f,0f)
        assertTrue(s.hasProgress)
        val moved=s.layout
        s.requestSave()
        assertEquals(Dialog.OVERWRITE,s.dialog)
        s.back()
        assertNull(s.dialog)
        s.pauseMenu()
        s.nudge(-.25f,0f)
        s.nextPlan()
        s.restore()
        assertEquals(0,s.planSlot)
        assertEquals(moved,s.layout)
        s.leaveMode()
        s.requestSave(exit=true)
        assertEquals(Dialog.OVERWRITE_AND_EXIT,s.dialog)
        s.back()
        assertEquals(Dialog.DISCARD,s.dialog)
        assertEquals(original,prefs.getString(s.layoutKey,null))
        s.requestSave(exit=true)
        s.confirmOverwrite()
        assertEquals(Page.LOBBY,s.page)
        assertNotEquals(original,prefs.getString(s.layoutKey,null))
        assertTrue(s.hero.records.isEmpty())
    }

    @Test fun demoStrokeSurvivesAllThemesAndNeverBridgesAPause() {
        s.openMode(Page.PLAY)
        s.sweep(Point(.15f,.51f))
        val cleared=s.mask.cells.copyOf()
        val score=s.round.score
        repeat(Realm.entries.size) {
            s.nextTheme()
            assertTrue(s.mask.cells.contentEquals(cleared))
            assertEquals(score,s.round.score)
        }
        s.pauseMenu()
        s.resumeMode()
        s.sweep(Point(.85f,.51f))
        assertEquals(0.0,s.round.travelMeters,.0001)
        s.pauseMenu()
        s.finishCleaning()
        s.finishCleaning()
        assertEquals(Page.RESULT,s.page)
        assertEquals(1,s.hero.records.size)
        assertTrue(s.hero.activity.isEmpty())
        assertEquals(0,s.hero.xp)
        assertEquals(Glove.CORAL,s.hero.glove)
        s.back()
        assertEquals(Dialog.ENCOURAGE,s.dialog)
        assertTrue(s.encouragement.isNotBlank())
        s.back()
        assertEquals(Page.LOBBY,s.page)
    }

    @Test fun knownLegacyKeysSurviveTheWardrobeUpgrade() {
        prefs.edit().clear().putInt("heroes",1).putString("hero.0.name","旧队员")
            .putInt("hero.0.face",2).putInt("hero.0.xp",326).putString("hero.0.glove","GOLD")
            .putString("hero.0.records","第一次练习").putInt("hero.0.kg",71).commit()
        val next=Session(prefs,true) { day }
        next.login(next.heroes.single())
        assertEquals(Glove.GOLD,next.hero.glove)
        assertEquals(2,next.hero.face)
        next.portrait(3)
        next.equip(Glove.CORAL)
        val reloaded=Session(prefs,true) { day }.heroes.single()
        assertEquals(326,reloaded.xp)
        assertEquals(71,reloaded.weight)
        assertEquals(listOf("第一次练习"),reloaded.records)
        assertEquals(Glove.CORAL,reloaded.glove)
        assertEquals(3,reloaded.face)
    }
}
