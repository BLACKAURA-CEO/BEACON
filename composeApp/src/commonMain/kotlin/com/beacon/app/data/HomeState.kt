package com.beacon.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.beacon.app.ui.theme.BeaconColors
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object HomeState {
    var fullName by mutableStateOf("Beacon User")
    var statusMessage by mutableStateOf("Active & Protected")
    var statusColor by mutableStateOf(BeaconColors.SuccessGreen)
    var lastCheckIn by mutableStateOf(0L)
    var todayCheckInCount by mutableStateOf(0)
    var checkInIntervalMinutes by mutableStateOf(1440)
    
    // For reactive observing if needed outside compose
    private val _refreshTrigger = MutableStateFlow(0)
    val refreshTrigger: StateFlow<Int> = _refreshTrigger

    fun triggerRefresh() {
        _refreshTrigger.value += 1
    }
}
