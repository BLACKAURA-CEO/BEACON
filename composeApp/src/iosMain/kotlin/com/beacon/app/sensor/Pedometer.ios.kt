package com.beacon.app.sensor

import platform.CoreMotion.CMPedometer
import platform.Foundation.NSDate
import platform.Foundation.NSOperationQueue

actual class Pedometer actual constructor() {
    private val pedometer = CMPedometer()
    private val queue = NSOperationQueue()

    actual fun start(onStep: (Int) -> Unit) {
        if (CMPedometer.isStepCountingAvailable()) {
            // Start from beginning of today? Or just updates? 
            // For simplicity, we start updates from now.
            // Ideally we query total steps for today.
            pedometer.startPedometerUpdatesFromDate(NSDate()) { data, error ->
                if (data != null && error == null) {
                    onStep(data.numberOfSteps.intValue)
                }
            }
        } else {
            println("Step counting not available on this device")
        }
    }

    actual fun stop() {
        pedometer.stopPedometerUpdates()
    }
}
