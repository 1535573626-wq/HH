package com.hh.sweepscape.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.hh.sweepscape.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
