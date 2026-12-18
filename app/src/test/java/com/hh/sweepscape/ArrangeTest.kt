package com.hh.sweepscape

import com.hh.sweepscape.content.*
import org.junit.Assert.*
import org.junit.Test

class ArrangeTest {
    private val chair=Footprint(Area.CHAIR,-1f,.5f,.5f,.5f,.8f)
    private val other=chair.copy(x=1f)
    private val anchor=Footprint(Area.WINDOW,2.8f,0f,1f,1f,1.4f)
    private val plan=Blueprint(5.6f,4f,listOf(chair,other),listOf(anchor))

    @Test fun preservesBothChairsAndPairsTheStationaryOneFirst() {
        val current=plan.copy(items=listOf(other,chair.copy(x=.6f)))
        val outcome=compareRoom(plan,current)
        assertEquals(setOf(1),outcome.inPlace)
        assertEquals(Difference.MOVED,outcome.changes.single().kind)
        assertEquals(chair,outcome.changes.single().before)
    }

    @Test fun ambiguousFurnitureNeverGeneratesMoveInstructions() {
        val current=plan.copy(items=listOf(other.copy(x=0f),chair.copy(z=1.5f)))
        assertTrue(compareRoom(plan,current).changes.all { it.kind==Difference.UNCERTAIN })
        val incomplete=plan.copy(items=listOf(chair.copy(z=-1f)))
        assertTrue(compareRoom(plan,incomplete).changes.none { it.kind==Difference.MOVED })
    }

    @Test fun noReturnFromMissingFurnitureOrOtherKinds() {
        val now=plan.copy(items=listOf(chair.copy(x=-.94f),other.copy(area=Area.PLANT)))
        val outcome=compareRoom(plan,now)
        assertEquals(setOf(0),outcome.inPlace)
        assertEquals(setOf(Difference.EXTRA,Difference.UNSEEN),outcome.changes.map { it.kind }.toSet())
    }

    @Test fun refusesUnknownReferenceOrDifferentBoundsAndHandlesQuarterTurns() {
        assertNull(plan.alignment(plan.copy(markers=emptyList())))
        assertNull(plan.alignment(plan.copy(width=4.9f)))
        for(i in 0..3) assertEquals(i,plan.alignment(plan.turns(i)))
        val room=Room.studio()
        val shifted=room.copy(surfaces=room.surfaces.map { it.copy(x=it.x+4f,z=it.z-3f) })
        val a=Blueprint.capture(room)
        val b=Blueprint.capture(shifted)
        assertEquals(0,a.alignment(b))
        assertEquals(2,compareRoom(a,b).inPlace.size)
    }

    @Test fun disconnectedMeshClustersKeepBothFurnitureFootprints() {
        val points=(0..6).flatMap { x->(0..7).map { z->Vertex(x*.1f,.45f,-z*.1f) } }
        val result=clustersFromMesh(Area.CHAIR,points+points.map { it.copy(x=it.x-2) },Room.studio().floor)
        assertEquals(2,result.size)
    }

    @Test fun avoidsGuidingIntoOccupiedSpaceOrUnscannedFloor() {
        val change=Change(Difference.MOVED,0,chair,other)
        val floor=Room.studio().floor
        assertNull(change.guideProblem(floor,listOf(other)))
        assertNotNull(change.guideProblem(floor,listOf(other,chair.copy(area=Area.TABLE))))
        assertNotNull(change.guideProblem(floor.copy(width=1f),listOf(other)))
        val missing=floor.copy(triangles=listOf(Point(0f,0f),Point(1f,0f),Point(1f,1f)))
        assertNotNull(change.guideProblem(missing,listOf(other)))
    }

    @Test fun combinesMeasuredPatchesWithoutPaintingAcrossGapsOrTables() {
        val a=Surface(Area.FLOOR,-1f,0f,0f,1f,1f)
        val b=a.copy(x=1f,y=.02f)
        val table=Surface(Area.TABLE,1f,.73f,1.8f,1.2f,.7f)
        val floor=capturedFloor(listOf(a,b,a.copy(x=0f,y=.2f)),listOf(table))!!
        assertTrue(floor.inside(Point(-1f,0f)))
        assertTrue(floor.inside(Point(1f,0f)))
        assertFalse(floor.inside(Point(0f,0f)))
        assertTrue(floor.contains(Point(table.x,table.z)))
        assertFalse(floor.inside(Point(table.x,table.z)))
    }
}
