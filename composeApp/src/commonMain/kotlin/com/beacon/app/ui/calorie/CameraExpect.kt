package com.beacon.app.ui.calorie

import androidx.compose.runtime.Composable

// Expect declarations for platform-specific camera functionality
@Composable
expect fun CameraPreview(
    onImageCaptured: (String) -> Unit,
    onError: (Exception) -> Unit
)

@Composable
expect fun rememberCameraPermissionLauncher(
    onPermissionResult: (Boolean) -> Unit
): () -> Unit

@Composable
expect fun rememberGalleryLauncher(
    onImageSelected: (String) -> Unit
): () -> Unit
