package com.beacon.app

import android.app.Application
import com.beacon.app.sensor.AppContext

class BeaconApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContext.init(this)
    }
}
