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
}
