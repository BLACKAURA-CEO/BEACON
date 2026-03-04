package com.beacon.app.ui.calorie

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
actual fun DisplayBase64Image(
    base64String: String,
    modifier: Modifier
) {
    // iOS implementation - placeholder for now
    Box(
        modifier = modifier.background(Color.Gray),
        contentAlignment = Alignment.Center
    ) {
        Text("iOS Image Display - TODO", color = Color.White)
    }
}
