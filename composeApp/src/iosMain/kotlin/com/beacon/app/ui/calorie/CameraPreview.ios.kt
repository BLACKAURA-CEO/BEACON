package com.beacon.app.ui.calorie

import androidx.compose.runtime.Composable

// iOS stub implementations - to be implemented later
@Composable
actual fun CameraPreview(
    onImageCaptured: (String) -> Unit,
    onError: (Exception) -> Unit
) {
    // TODO: Implement iOS camera using AVFoundation
}

@Composable
actual fun rememberCameraPermissionLauncher(
    onPermissionResult: (Boolean) -> Unit
): () -> Unit {
    return {
        // TODO: Implement iOS camera permission
        onPermissionResult(false)
    }
}

@Composable
actual fun rememberGalleryLauncher(
    onImageSelected: (String) -> Unit
): () -> Unit {
    return {
        // TODO: Implement iOS gallery picker
    }
}
