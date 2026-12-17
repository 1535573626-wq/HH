package com.hh.sweepscape

import com.hh.sweepscape.content.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.ceil

class RoundTest {
    private val room=Room.studio()
    private fun game()=Round(room,mapOf(Area.FLOOR to Dirt.MUD),123)

    @Test fun themeNeverRecreatesDirtOrScore() {
        val game=game()
        val m=game.masks.single()
        game.stroke(m,Point(0f,.4f),0,false)
        game.stroke(m,Point(1f,.4f),100,false)
        assertTrue(game.percent in 1..99)
        val before=m.cells.copyOf()
        val points=game.score
        for(t in Realm.entries) {
            game.realm=t
            assertArrayEquals(before,m.cells)
            assertEquals(points,game.score)
        }
    }
    @Test fun cleaningSamePathTwiceGivesNoAdditionalPoints() {
        val g=game()
        val m=g.masks.single()
        fun runPass() {
            g.stroke(m,Point(.1f,.4f),0,false)
            g.stroke(m,Point(.9f,.4f),80,false)
        }
        runPass()
        val score=g.score
        assertTrue(score>0)
        runPass()
        assertEquals(score,g.score)
    }
    @Test fun lostTrackingDoesNotCreateCleaningBridge() {
        val a=game().masks.single()
        val g=game()
        val b=g.masks.single()
        val p=Point(.1f,.4f)
        val q=Point(.9f,.4f)
        g.stroke(b,p,0,true)
        g.stroke(b,q,1000,true)
        a.erase(p,p,.15f)
        a.erase(q,q,.15f)
        assertArrayEquals(a.cells,b.cells)
        assertEquals(0L,g.activeMs)
    }
    @Test fun allZonesAndDirtTypesFinishWithDemoPattern() {
        for(dirt in Dirt.entries) {
            val g=Round(room,Area.entries.associateWith { dirt },331)
            assertEquals(3,g.masks.size)
            for(m in g.masks) {
                val n=ceil(m.surface.depth/.43f).toInt()
                for(j in 0 until n) {
                    val v=(j+.5f)/n
                    g.stroke(m,Point(0f,v),0,false)
                    g.stroke(m,Point(1f,v),100,false)
                }
            }
            assertEquals(100,g.percent)
            assertEquals(0L,g.activeMs)
            assertEquals(0.0,g.kcal(65),0.0)
        }
    }
    @Test fun excludesFurnitureFromFloorAndPreventsOverlap() {
        val m=game().masks.single()
        for(i in m.cells.indices) if(m.cells[i]>0) {
            val p=m.surface.world((i%m.cols+.5f)/m.cols,(i/m.cols+.5f)/m.rows)
            assertFalse(room.furniture.any { it.contains(p) })
        }
        val (sofa,table)=room.furniture
        assertTrue(sofa.fitsInside(room.floor,room.furniture))
        assertFalse(sofa.copy(x=table.x,z=table.z).fitsInside(room.floor,room.furniture))
        assertFalse(sofa.copy(x=room.floor.width/2).fitsInside(room.floor,room.furniture))
    }
    @Test fun excludesOutsideOfTriangle() {
        val f=room.floor.copy(triangles=listOf(Point(0f,0f),Point(1f,0f),Point(0f,-1f)))
        assertTrue(f.inside(Point(.25f,-.25f)))
        assertFalse(f.inside(Point(.75f,-.75f)))
    }
    @Test fun demoAndPausesDoNotAddExerciseTime() {
        val g=game()
        val m=g.masks.single()
        g.stroke(m,Point(.1f,.4f),0,false)
        g.lift()
        g.stroke(m,Point(.2f,.4f),500,true)
        g.stroke(m,Point(.21f,.4f),600,true)
        g.stroke(m,Point(.21f,.4f),700,true)
        g.lift()
        g.stroke(m,Point(.3f,.4f),800,true)
        assertEquals(100L,g.activeMs)
        assertEquals(3.0*60/36000,g.kcal(60),.000001)
    }

    @Test fun semanticFurnitureClustersStaySeparate() {
        val vertices=(0..10).flatMap { x-> (0..8).map { z->Vertex(.1f*x,.7f,-.1f*z) } }
        val item=furnitureFromMesh(Area.TABLE,vertices+vertices.take(22).map { it.copy(x=it.x-2) },room.floor)!!
        assertEquals(.5f,item.x,.01f)
        assertEquals(1f,item.width,.01f)
        assertEquals(.7f,item.y,.01f)
        assertNull(furnitureFromMesh(Area.TABLE,vertices.take(3),room.floor))
    }
    @Test fun missingFurnitureUsesPreviewOnly() {
        val empty=Room(listOf(room.floor),false)
        val pieces=empty.withProxies()
        assertEquals(2,pieces.size)
        assertTrue(pieces.all { it.fitsInside(empty.floor,pieces) })
        assertTrue(empty.furniture.isEmpty())
        assertEquals(1,empty.surfaces.size)
    }
    @Test fun eachZoneHasIndependentProgress() {
        val g=Round(room,mapOf(Area.FLOOR to Dirt.MUD,Area.WINDOW to Dirt.LAVA),3)
        val wall=g.masks.last()
        val before=wall.cells.copyOf()
        g.stroke(g.masks.first(),Point(.75f,.74f),0,false)
        assertArrayEquals(before,wall.cells)
        assertEquals(wall.total,wall.left)
    }
}
