package com.hh.sweepscape

import com.hh.sweepscape.content.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HeroTest {
    private val day=LocalDate.of(2026,10,31)
    private val hero=Hero(0,"Robin",1)

    @Test fun holidayOnlyOnDateAndGiftRemains() {
        assertNull(Festival.on(day.minusDays(1)))
        assertNull(Festival.on(day.plusDays(1)))
        assertEquals(Festival.HALLOWEEN,Festival.on(day))
        assertEquals(Festival.CHRISTMAS,Festival.on(LocalDate.of(2026,12,25)))
        assertFalse(hero.owns(Glove.PUMPKIN))
        val h=hero.enter(day)
        assertEquals(day.toString(),h.welcomed)
        assertEquals(h,h.enter(day))
        assertTrue(h.enter(day.plusDays(2)).owns(Glove.PUMPKIN))
    }

    @Test fun rollingWeekCountsSessionsAndStreakCountsDistinctDays() {
        val h=hero.record(day,"实景",70,true).record(day,"实景",20,true)
            .record(day.plusDays(1),"实景",10,true).record(day.plusDays(2),"练习",0)
        assertEquals(2,h.streak)
        assertEquals(3,h.week(day.plusDays(6)))
        assertEquals(1,h.week(day.plusDays(7)))
        assertEquals(2,h.level)
        assertTrue(h.owns(Glove.SKY))
        assertFalse(h.owns(Glove.GOLD))
        assertEquals(1,h.record(day.plusDays(3),"实景",100,true).streak)
    }

    @Test fun allAccessibleFloorCellsStartDirtyAndOnePassExposesStrip() {
        val floor=Room.studio().floor
        val m=Mask(floor,Dirt.DUST,emptyList(),15)
        assertEquals(m.cells.size,m.total)
        m.erase(Point(.5f,0f),Point(.5f,1f),.15f)
        for(y in 0 until m.rows) {
            val center=y*m.cols+m.cols/2
            assertEquals(0,m.cells[center].toInt())
            assertTrue(m.cells[center-10]>0 && m.cells[center+10]>0)
        }
    }

    @Test fun calibratedOffsetRotatesAndLiftingBreaksContact() {
        val f=Room.studio().floor
        val head=Tool(.7f,50,30)
        val sample=ToolPose(f.x,.7f,f.z,0f,-.8f)
        val p=head.contact(sample,f)!!
        assertEquals(.5f,p.x,.001f)
        assertEquals(.5f-.5f/f.depth,p.z,.001f)
        val q=head.contact(sample.copy(dx=1f,dz=0f),f)!!
        assertEquals(.5f+.5f/f.width,q.x,.001f)
        assertNull(head.contact(sample.copy(height=.8f),f))
        assertNull(head.contact(sample.copy(dz=0f),f))
        assertNull(head.contact(sample.copy(z=20f),f))
    }

    @Test fun manualExclusionsNeverCountTowardDirtyArea() {
        val room=Room.studio()
        val gap=room.floor.copy(width=.6f,depth=.6f)
        val m=Round(room,mapOf(Area.FLOOR to Dirt.DUST),1,listOf(gap)).masks.single()
        val start=m.left
        assertEquals(0,m.erase(Point(.5f,.5f),Point(.5f,.5f),.25f))
        assertEquals(start,m.left)
        assertTrue(start>0)
    }
}
