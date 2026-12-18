package com.hh.sweepscape

import com.hh.sweepscape.content.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SpatialTest {
    private val f=Surface(Area.FLOOR,0f,0f,0f,6f,6f)
    private val table=Surface(Area.TABLE,0f,.76f,-1f,3.6f,1f)
    private val row=listOf(-1f,0f,1f).map { x-> Surface(Area.CHAIR,x,.92f,if(x==0f) .5f else -.16f,.5f,.5f) }
    private fun plan(items:List<Surface>)=Blueprint.capture(Room(listOf(f),false,items))

    @Test fun firstScanSuggestsOnePulledOutSeatOnlyWithEvidence() {
        val current=plan(row+table)
        val goal=checkNotNull(current.suggestTidy(f))
        val moved=compareRoom(goal,current).changes.single()
        assertEquals(Difference.MOVED,moved.kind)
        assertEquals(0f,moved.before!!.x,.001f)
        assertEquals(-.16f,moved.before!!.z,.005f)
        assertNull(goal.suggestTidy(f))
        assertNull(plan(row.drop(1)+table).suggestTidy(f))
        assertNull(plan(row).suggestTidy(f))
        assertNull(plan(row+table+row[0].copy(area=Area.PLANT,x=0f)).suggestTidy(f))
        assertNull(current.suggestTidy(f.copy(triangles=listOf(Point(-3f,-3f),Point(-1f,-1f),Point(-3f,-2f)))))
    }

    @Test fun adjacentSeatsStaySeparateAndCannotShareTriangles() {
        val points=(0..5).flatMap { x->(0..5).map { z->Vertex(x*.1f,.5f,z*.1f) } }
        val seats=clustersFromMesh(Area.CHAIR,points+points.map { it.copy(x=it.x+.64f) },f)
        assertEquals(2,seats.size)
        val fragments=List(6) { listOf(points[0],points[4],points[18]) }.flatten()
        val details=capturedDetails(seats,mapOf(Area.CHAIR to fragments),0f)
        assertEquals(1,details.size)
        assertEquals(fragments.size,details.values.single().size)
        assertTrue(details.values.single().all { abs(it.x)<.34f })
    }

    @Test fun perimeterKeepsUnscannedSpaceBetweenFloorIslands() {
        val a=f.copy(x=-1f,width=1f,depth=1f)
        val b=a.copy(x=1f)
        val lines=capturedFloor(listOf(a,b))!!.perimeter()
        assertTrue(lines.size>100)
        assertTrue(lines.all { abs(it.first.x)>.44f && abs(it.second.x)>.44f })
    }

    @Test fun gazeChoosesClosestVisiblePieceAndDoesNotHitEmptySpace() {
        val items=listOf(table,table.copy(z=1f))
        val o=Vertex(0f,.7f,2.5f)
        assertEquals(1,gazeHit(items,0f,o,Vertex(0f,0f,-1f)))
        assertEquals(-1,gazeHit(items,0f,o,Vertex(0f,0f,1f)))
        assertEquals(-1,gazeHit(items,0f,o.copy(y=.29f),Vertex(0f,0f,-1f)))
    }

    @Test fun placementRotatesFootprintAndChecksOccupiedSpace() {
        val rotated=HeldPiece(0,0f,0f,1).landing(table)
        assertEquals(table.depth,rotated.width,.001f)
        assertEquals(table.width,rotated.depth,.001f)
        assertTrue(rotated.fitsInside(f,emptyList()))
        assertFalse(rotated.fitsInside(f,row))
        assertFalse(rotated.copy(x=3f).fitsInside(f,emptyList()))
    }

    @Test fun leavesAreDenseButCappedIn3DAndOneStrokeRevealsFloor() {
        val m=Mask(f,Dirt.LEAVES,emptyList(),77)
        assertTrue(m.total in 3000..4200)
        val detail=m.detailCells()
        assertEquals(152,detail.size)
        val removed=m.erase(Point(0f,.5f),Point(1f,.5f),.2f)
        assertTrue(removed>100)
        assertEquals(m.total-removed,m.left)
        assertTrue(detail.any { m.cells[it].toInt()==0 })
    }

    @Test fun everyWorldHasDistinctFiniteGeometryAndBoundedBatches() {
        val worlds=Realm.entries.map { theme->architecture(theme,f).parts }
        assertEquals(4,worlds.map { it.keys }.distinct().size)
        worlds.forEach { scene->
            assertTrue(scene.size in 5..45)
            assertTrue(scene.values.sumOf { it.size } in 900..95000)
            scene.values.forEach { vertices->
                assertEquals(0,vertices.size%3)
                assertTrue(vertices.all { it.x.isFinite() && it.y.isFinite() && it.z.isFinite() })
            }
        }
    }
}
