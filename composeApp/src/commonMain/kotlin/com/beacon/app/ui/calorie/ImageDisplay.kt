package com.beacon.app.ui.calorie

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Expect declaration for displaying base64 images
@Composable
expect fun DisplayBase64Image(
    base64String: String,
    modifier: Modifier = Modifier
)
