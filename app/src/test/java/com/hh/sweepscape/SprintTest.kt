package com.hh.sweepscape

import com.hh.sweepscape.content.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SprintTest {
    @Test fun measuredFramesFollowRotationAndLeaveDoorsOpenAtFloorLevel() {
        val door=Surface(Area.DOOR,.25f,1f,.83f,.92f,2f,.68f)
        val window=door.copy(area=Area.WINDOW)
        assertEquals(6,door.jambs().size)
        assertEquals(8,window.jambs().size)
        assertTrue(door.jambs().all { minOf(it.a.y,it.b.y,it.c.y)>=0f })
        for(f in window.jambs()) {
            assertTrue(f.weight>f.area)
            assertFalse(window.cutsWall(f.at(.33f,.33f)))
        }
        assertTrue(door.copy(area=Area.TABLE).jambs().isEmpty())
    }
    @Test fun recommendationMatchesTheSurfaceAndSelectsTheSameToolModel() {
        for(area in listOf(Area.TABLE,Area.WINDOW)) for(dirt in Dirt.entries) {
            assertEquals("cloth",area.recommend(dirt).modelFile())
        }
        assertEquals("washer",Area.FLOOR.recommend(Dirt.MUD).modelFile())
        assertEquals("vacuum",Area.FLOOR.recommend(Dirt.LEAVES).modelFile())
        assertEquals("cloth",Area.FLOOR.recommend(Dirt.WATER).modelFile())
        assertEquals("broom",Implement.BROOM.modelFile())
    }
    @Test fun muscleRegionsFollowRecordedChores() {
        assertTrue(emptySet<Chore>().muscles().isEmpty())
        assertEquals(setOf(Muscle.ARM),setOf(Chore.TABLE).muscles())
        assertEquals(setOf(Muscle.ARM,Muscle.SHOULDER),setOf(Chore.GLASS).muscles())
        assertEquals(Muscle.entries.toSet(),setOf(Chore.TABLE,Chore.MOP).muscles())
        assertTrue(Muscle.LEG in setOf(Chore.TIDY).muscles())
    }
    @Test fun everySurfaceGetsStableVolumetricVariants() {
        for(zone in Room.studio().surfaces.filter { it.area.cleanable }) for(dirt in Dirt.entries) {
            val m=Mask(zone,dirt,emptyList(),113)
            val ids=m.detailCells()
            assertTrue("${zone.area} $dirt",ids.isNotEmpty())
            val poses=ids.mapIndexed { i,c->m.scatter(i,c) }
            assertEquals(poses,ids.mapIndexed { i,c->m.scatter(i,c) })
            if(zone.area==Area.FLOOR) assertTrue(poses.map { it.path }.distinct().size>=4)
            for(p in poses) {
                assertTrue(p.size>0 && p.height>0)
                if(zone.area.upright) {
                    assertEquals(zone.x-.021f,p.x,.0001f)
                    assertTrue(abs(zone.y-p.y)<zone.depth/2)
                    assertEquals(90f,p.pitch,0f)
                } else assertTrue(p.y>zone.y)
            }
        }
    }
    @Test fun splatsAlignToSurfaceAndLeaveTheWindowOpen() {
        val face=Facet(Vertex(0f,0f,0f),Vertex(0f,1f,0f),Vertex(0f,0f,1f),ShellPart.WALL)
        val window=Surface(Area.WINDOW,0f,.31f,.33f,.3f,.3f,PI.toFloat()/2)
        assertFalse(window.cutsWall(Vertex(.5f,.31f,.33f)))
        val b=RoomShell.build(listOf(face))!!.ply(Realm.NEON,0f,listOf(window))
        val header=StringBuilder()
        while(!header.endsWith("end_header\n")) header.append(b.get().toInt().toChar())
        var holes=0
        while(b.hasRemaining()) {
            val p=Vertex(b.float,b.float,b.float)
            val normal=b.float
            assertEquals(1f,normal,.0001f)
            b.position(b.position()+50*4)
            val opacity=b.float
            if(opacity<0) holes++
            assertEquals(window.cutsWall(p),opacity<0)
            val a=b.float; val c=b.float
            assertTrue(b.float<min(a,c))
            val w=b.float; val x=b.float; val y=b.float; val z=b.float
            assertEquals(1f,w*w+x*x+y*y+z*z,.0001f)
            assertEquals(normal,2*(x*z+w*y),.0001f)
        }
        assertTrue(holes in 1..511)
    }
}
