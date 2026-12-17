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
        s.sweep(Point(.1f,.4f))
        s.sweep(Point(.9f,.4f))
        val before=s.mask.cells.copyOf()
        val score=s.round.score
        s.switchTheme(Realm.TIDE)
        s.changePage(Page.DESIGN)
        s.nudge(.25f,0f)
        assertNotEquals(s.baseline,s.layout)
        s.save()
        val restored=Session(prefs)
        restored.restore()
        assertEquals(s.layout,restored.layout)
        s.changePage(Page.PLAY)
        assertEquals(score,s.round.score)
        assertArrayEquals(before,s.mask.cells)
        assertEquals(s.baseline,s.room.furniture)
    }

    @Test fun tripoVariantsPackaged() {
        for(type in listOf("leaves","mud","confetti","cat_hair")) for(i in 1..4) {
            context.assets.open("tripo/stain_${type}_v$i.glb").use {
                assertEquals("glTF",String(it.readNBytes(4)))
            }
        }
    }
}
