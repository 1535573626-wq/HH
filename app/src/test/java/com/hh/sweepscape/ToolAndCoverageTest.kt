package com.hh.sweepscape

import com.hh.sweepscape.content.*
import org.junit.Assert.*
import org.junit.Test

class ToolAndCoverageTest {
    private val f=Surface(Area.FLOOR,0f,0f,0f,4f,4f)
    private val p=HeadPose(8,Point(0f,0f),.09f,1000)

    @Test fun labelIndicesAreUnsignedAndRequireClearMargin() {
        val scores=ByteArray(1001)
        scores[463]=180.toByte()
        assertEquals(Implement.BROOM,toolVote(scores))
        scores[883]=200.toByte()
        assertNull(toolVote(scores))
        scores[883]=241.toByte()
        assertEquals(Implement.VACUUM,toolVote(scores))
        scores[999]=255.toByte()
        assertNull(toolVote(scores))
        assertNull(toolVote(scores.copyOf(1000)))
        assertNull(toolVote(ByteArray(1001).apply { this[463]=80 }))
    }

    @Test fun mixedWeakOrIncompleteSamplesDoNotPickATool() {
        val v=Implement.VACUUM
        assertEquals(v,toolConsensus(listOf(v,null,v,v,null)))
        assertNull(toolConsensus(listOf(v,null,null,v,null)))
        assertNull(toolConsensus(listOf(v,v,v,v,Implement.BROOM)))
        assertNull(toolConsensus(listOf(v,v,v,v)))
        assertNull(toolConsensus(List(5) { Implement.WASHER }))
    }

    @Test fun lockRequiresSameIdHeightAndThreeContinuousFrames() {
        val lock=HeadLock()
        assertFalse(lock.calibrate(p.copy(height=.5f),f))
        assertFalse(lock.calibrate(p.copy(p=Point(3f,0f)),f))
        assertTrue(lock.calibrate(p,f))
        assertNull(lock.contact(p,f))
        assertNull(lock.contact(p.copy(time=1016),f))
        assertEquals(Point(.5f,.5f),lock.contact(p.copy(time=1032),f))
        assertNull(lock.contact(p.copy(time=1048,id=7),f))
        assertNull(lock.contact(p.copy(time=1064),f))
        assertNull(lock.contact(p.copy(time=1080,height=.16f),f))
        assertNull(lock.contact(p.copy(time=1096),f))
        assertNull(lock.contact(p.copy(time=1112),f))
        assertNull(lock.contact(p.copy(time=1128,p=Point(1f,0f)),f))
        assertNull(lock.contact(p.copy(time=1500,p=Point(1f,0f)),f))
        lock.breakStroke()
        assertNull(lock.contact(p.copy(time=1516),f))
    }

    @Test fun sweptFootprintIgnoresDirtDensityObstructionsAndRetracing() {
        val obstacle=f.copy(width=1f,depth=1f)
        val masks=Dirt.entries.map { Mask(f,it,listOf(obstacle),2026) }
        for(m in masks) {
            val c=Point(.5f,.5f)
            m.erase(c,c,.3f)
            assertEquals(0,m.sweptCells)
            val a=Point(.1f,.1f)
            val b=Point(.9f,.1f)
            m.erase(a,b,.15f)
            val area=m.sweptArea
            assertEquals(1.03,area,.12)
            m.erase(b,a,.15f)
            assertEquals(area,m.sweptArea,0.0)
        }
        assertEquals(1,masks.map { it.sweptArea }.distinct().size)
    }

    @Test fun lateHintMarksRealResidualThenDisappears() {
        val m=Mask(f,Dirt.DUST,emptyList(),2)
        assertNull(m.gap)
        m.erase(Point(0f,.4f),Point(1f,.4f),1.62f)
        val pt=checkNotNull(m.gap)
        assertTrue(pt.z>.8f)
        assertTrue(m.cells[(pt.z*m.rows).toInt()*m.cols+(pt.x*m.cols).toInt()]>0)
        m.erase(pt,pt,.15f)
        assertNotEquals(pt,m.gap)
        m.erase(Point(0f,.9f),Point(1f,.9f),.5f)
        assertEquals(0,m.left)
        assertNull(m.gap)
    }

    @Test fun workingThemesLeaveAllSpaceBelowTwoMetersClear() {
        val scenes=Realm.entries.map { overhead(it,f).parts }
        assertEquals(4,scenes.map { it.keys }.distinct().size)
        for(parts in scenes) {
            assertTrue(parts.isNotEmpty())
            assertTrue(parts.values.flatten().all { it.y>2f })
        }
    }

    @Test fun designKeepsAndSelectsLargeFurnitureAndPlants() {
        for(a in listOf(Area.BED,Area.PLANT,Area.CABINET)) {
            val obj=Surface(a,0f,.9f,-1f,.8f,.8f)
            val layout=Room(listOf(f),false,listOf(obj)).withProxies()
            assertEquals(listOf(obj),layout)
            assertEquals(0,gazeHit(layout,0f,Vertex(0f,.45f,0f),Vertex(0f,0f,-1f)))
        }
    }

    @Test fun withoutTableSuggestOnlyOneVacancyInAFourChairRow() {
        val row=List(4) { i->Surface(Area.CHAIR,(i-1.5f)*.8f,.8f,if(i==2) .6f else 0f,.48f,.48f) }
        fun target(list:List<Surface>)=Blueprint.capture(Room(listOf(f),false,list)).suggestTidy(f)
        val plan=checkNotNull(target(row))
        assertEquals(0f,plan.items[2].z,.001f)
        assertNull(target(row.drop(1)))
        assertNull(target(row+row[2].copy(z=-.6f)))
        assertNull(target(row+row[2].copy(area=Area.PLANT,z=0f)))
        assertNull(plan.suggestTidy(f))
    }
}
