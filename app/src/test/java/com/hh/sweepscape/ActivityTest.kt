package com.hh.sweepscape

import com.hh.sweepscape.content.*
import java.time.LocalDate
import kotlin.math.PI
import org.junit.Assert.*
import org.junit.Test

class ActivityTest {
    private val date=LocalDate.of(2026,12,18)
    private val hero=Hero(0,"A",1)
    @Test fun practiceHasAReferenceButNoPhysicalEnergy() {
        val g=Round(Room.studio(),mapOf(Area.FLOOR to Dirt.DUST),3)
        val f=g.masks.single()
        for(i in 0..10) g.stroke(f,Point(.1f+i*.01f,.6f),i*100L,false)
        assertEquals(1000L,g.motionMs)
        assertEquals(1000L,g.reference[Chore.VACUUM])
        assertEquals(0.0,g.kcal(65),.00001)
        assertEquals(.56,g.travelMeters,.001)
        g.lift()
        for(i in 0..10) g.stroke(f,Point(.2f+i*.01f,.6f),1200+i*100L,true,chore=Chore.MOP)
        assertEquals(1000L,g.activeMs)
        assertEquals(3.5*65/3600,g.kcal(65),.00001)
        g.stroke(f,Point(.3f,.6f),2300L,true)
        g.stroke(f,Point(.9f,.6f),2400L,true)
        g.stroke(f,Point(.92f,.6f),2900L,true)
        assertEquals(1000L,g.activeMs)
    }

    @Test fun choresRespectSurfaceAndTool() {
        assertEquals(Chore.GLASS,Chore.forSurface(Area.WINDOW,Implement.BROOM))
        assertEquals(Chore.TABLE,Chore.forSurface(Area.TABLE,null))
        assertEquals(Chore.SWEEP,Chore.forSurface(Area.FLOOR,Implement.BROOM))
        assertEquals(Chore.MOP,Chore.forSurface(Area.FLOOR,Implement.WASHER))
        assertEquals(0.0,Chore.MOP.energy(-5,60),0.0)
        assertEquals(90.0,Chore.VACUUM.energy(1800000,60),.00001)
        assertEquals("<0.1",energyText(.01))
    }

    @Test fun movingWeekAggregatesByCalendarDayAndRetainsFourWeeks() {
        var h=hero
        for(i in 31 downTo 0) h=h.logWorkout(date.minusDays(i.toLong()),1000,1.25,2.0)
        h=h.logWorkout(date,2000,3.0,0.0,2)
        assertEquals(28,h.activity.size)
        val week=h.activityWeek(date)
        assertEquals(7,week.size)
        assertEquals(8,week.sumOf { it.sessions })
        assertEquals(9000,week.sumOf { it.ms })
        assertEquals(2,week.last().restored)
        assertEquals(4.25,week.last().kcal,.0001)
        assertEquals(0,h.activityWeek(date.plusDays(7)).sumOf { it.sessions })
        assertEquals(week.last(),ActivityDay.read(week.last().encode()))
        assertNull(ActivityDay.read("bad"))
        assertNull(ActivityDay.read("1,3,NaN,1,1,1"))
        assertNull(ActivityDay.read("1,-1,2,1,1,1"))
    }

    @Test fun guideExcludesJitterLostTrackingAndScanWait() {
        val guide=GuideMotion()
        guide.sample(Point(.1f,0f),10)
        guide.sample(Point(.101f,0f),90)
        guide.sample(Point(.16f,0f),170)
        guide.sample(null,250)
        guide.sample(Point(1f,0f),330)
        guide.sample(Point(2f,0f),410)
        guide.sample(Point(2.05f,0f),1200)
        assertEquals(80L,guide.ms)
    }

    @Test fun stableWorldMaterialsAreVariedAndRespectTransparency() {
        for(type in listOf(Dirt.LAVA,Dirt.MUD,Dirt.WATER,Dirt.DUST)) {
            val values=List(120) { Pigment.color(type,it*.012f,it*.009f) }
            assertTrue(values.distinct().size>20)
            assertEquals(values,List(120) { Pigment.color(type,it*.012f,it*.009f) })
            if(type==Dirt.WATER) assertTrue(values.all { it ushr 24 < 255 })
        }
    }

    @Test fun palmNeedsStableContactOnTheActualSurface() {
        val cloth=ClothContact()
        val top=Surface(Area.TABLE,0f,.7f,0f,1f,1f)
        val p=Vertex(0f,.73f,0f)
        assertNull(cloth.sample(top,p,10))
        assertNull(cloth.sample(top,p,40))
        assertEquals(Point(.5f,.5f),cloth.sample(top,p,70))
        assertNull(cloth.sample(top,Vertex(0f,1f,0f),110))
        assertNull(cloth.sample(top,p,130))
        assertNull(cloth.sample(top,Vertex(.53f,.72f,0f),160))
        val window=Surface(Area.WINDOW,2f,1f,0f,1f,1f,(-PI/2).toFloat())
        val onWindow=Vertex(1.96f,1f,0f)
        assertNull(cloth.sample(window,onWindow,180))
        assertNull(cloth.sample(window,onWindow,200))
        assertNotNull(cloth.sample(window,onWindow,230))
        assertNull(cloth.sample(window,Vertex(2.05f,1f,0f),255))
        assertNull(cloth.sample(window,onWindow,500))
    }
}
