package com.hh.sweepscape

import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class LauncherIconTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun launcherAndSpatialLayersUseHouseHero() {
        val pm = app.packageManager
        val info = pm.getApplicationInfo(app.packageName, PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
        val entry = checkNotNull(pm.getLaunchIntentForPackage(app.packageName)?.component)
        assertEquals(R.mipmap.ic_house_hero, info.icon)
        assertEquals(info.icon, pm.getActivityInfo(entry, PackageManager.ComponentInfoFlags.of(0)).iconResource)

        // The PICO launcher consumes both arrays in front-to-back order.
        fun layers(key: String): List<Int> {
            val ids = app.resources.obtainTypedArray(info.metaData.getInt(key))
            return try { List(ids.length()) { ids.getResourceId(it, 0) } } finally { ids.recycle() }
        }
        val art = layers("icon.3d.list")
        val sdf = layers("icon.sdf.list")
        assertEquals(listOf(R.drawable.icon_3d_layer_1, R.drawable.icon_3d_layer_0), art)
        assertEquals(listOf(R.drawable.icon_3d_sdf_1, R.drawable.icon_3d_sdf_0), sdf)

        fun bitmap(id: Int) = checkNotNull(BitmapFactory.decodeResource(app.resources, id,
            BitmapFactory.Options().apply { inScaled = false })).also {
            assertEquals(1024, it.width)
            assertEquals(1024, it.height)
        }
        val flat = bitmap(info.icon)
        val front = bitmap(art.first())
        val back = bitmap(art.last())
        val edge = bitmap(sdf.first())
        val base = bitmap(sdf.last())
        // The teal outline, central star and smaller green star distinguish this from the SDK sample.
        assertEquals(Color.rgb(3, 93, 100), flat.getPixel(246, 550))
        assertEquals(Color.rgb(3, 93, 100), flat.getPixel(512, 542))
        assertEquals(0, Color.alpha(front.getPixel(308, 550)))
        assertEquals(back.getPixel(308, 550), flat.getPixel(308, 550))
        assertEquals(Color.rgb(0, 163, 131), front.getPixel(766, 264))
        assertEquals(255, Color.alpha(edge.getPixel(512, 542)))
        assertEquals(0, Color.alpha(edge.getPixel(308, 550)))
        assertEquals(255, Color.alpha(base.getPixel(512, 550)))
    }
}
