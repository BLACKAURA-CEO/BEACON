package com.beacon.app.sensor

expect class Pedometer() {
    fun start(onStep: (Int) -> Unit)
    fun stop()
}
