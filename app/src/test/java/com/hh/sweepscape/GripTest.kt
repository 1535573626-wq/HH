package com.hh.sweepscape

import com.hh.sweepscape.content.*
import org.junit.Assert.*
import org.junit.Test

class GripTest {
    private val floor=Room.studio().floor
    private val hand=Palm(.15f,.88f,0f,true)
    private val head=Point(.12f,-.76f)

    @Test fun calibratedGripMovesWithHandAndRejectsInvalidContact() {
        val offset=GripOffset.fit(hand,head,floor)!!
        val p=offset.estimate(hand.copy(z=-.25f),floor)!!
        assertEquals(head.x,p.x,.001f)
        assertEquals(head.z-.25f,p.z,.001f)
        assertNull(offset.estimate(hand.copy(bent=false),floor))
        assertNull(offset.estimate(hand.copy(y=1.12f),floor))
        assertNull(offset.estimate(hand.copy(x=2f),floor))
        assertNull(GripOffset.fit(hand,Point(-3f,-3f),floor))
        assertNull(GripOffset.fit(hand.copy(bent=false),head,floor))
    }

    @Test fun lossOrJumpNeedsNewStableSamples() {
        val filter=GripFilter()
        repeat(3) { assertNull(filter.update(head,it*20L)) }
        assertEquals(head,filter.update(head,60L))
        assertNull(filter.update(null,80L))
        assertNull(filter.update(head,100L))
        repeat(4) { filter.update(head,120L+20L*it) }
        assertNull(filter.update(Point(1f,-2f),200L))
        assertNull(filter.update(head,500L))
    }
}
