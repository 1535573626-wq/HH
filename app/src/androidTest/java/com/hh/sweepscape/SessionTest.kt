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
        val s=Session(prefs)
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
        s.changePage(Page.ORGANIZE)
        repeat(3) { s.putAway() }
        assertEquals(15,s.hero.xp)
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
        assertEquals(3,restored.heroes.last().sorted)
    }

    @Test fun partialPracticeOnlySettlesOnceAndRestoresBackground() {
        val prefs=context.getSharedPreferences("test-partial",0)
        prefs.edit().clear().commit()
        val s=Session(prefs)
        s.create()
        s.confirmName()
        s.scanned(Room.studio().copy(demo=false))
        s.turn(105)
        assertEquals(100,s.opacity)
        s.changePage(Page.SETUP)
        s.start()
        assertEquals(0,s.opacity)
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
        assertEquals(100,s.opacity)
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

    @Test fun tripoVariantsPackaged() {
        for(type in listOf("leaves","mud","confetti","cat_hair")) for(i in 1..4) {
            context.assets.open("tripo/stain_${type}_v$i.glb").use {
                assertEquals("glTF",String(it.readNBytes(4)))
            }
        }
    }
}
