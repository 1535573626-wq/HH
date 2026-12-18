package com.hh.sweepscape

import com.hh.sweepscape.content.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteOrder

class RoomCloudTest {
    private val a=Vertex(0f,0f,0f)
    private val patch=Facet(a,Vertex(1f,0f,0f),Vertex(0f,0f,1f),ShellPart.FLOOR)
    @Test fun exportIsBoundedLittleEndianAndPreservesMeasuredCoordinates() {
        val cloud=RoomShell.build(listOf(patch))!!
        val b=cloud.ply(Realm.ASTRAL,0f)
        assertTrue(b.isDirect)
        assertEquals(ByteOrder.LITTLE_ENDIAN,b.order())
        val header=StringBuilder()
        while(!header.endsWith("end_header\n")) header.append(b.get().toInt().toChar())
        assertTrue(header.contains("format binary_little_endian 1.0"))
        assertTrue(header.contains("element vertex 512\n"))
        assertEquals(512*RoomShell.STRIDE,b.remaining())
        repeat(512) {
            val x=b.float; val y=b.float; val z=b.float
            assertEquals(0f,y,0f)
            assertTrue(x>=0 && z>=0 && x+z<=1.0001f)
            repeat(59) { assertTrue(b.float.isFinite()) }
        }
        assertFalse(b.hasRemaining())
    }
    @Test fun rejectsInvalidGeometryAndLimitsMemory() {
        assertNull(RoomShell.build(listOf(Facet(a,a,a,ShellPart.FLOOR))))
        assertNull(RoomShell.build(listOf(Facet(a,Vertex(Float.NaN,1f,1f),a,ShellPart.WALL))))
        val many=RoomShell.build(List(2000) { patch })!!
        assertTrue(many.ply(Realm.NEON,0f).remaining()<=RoomShell.STRIDE*RoomShell.MAX_POINTS+2048)
    }
}
