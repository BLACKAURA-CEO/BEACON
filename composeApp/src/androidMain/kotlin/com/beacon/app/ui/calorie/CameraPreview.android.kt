package com.beacon.app.ui.calorie

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream

// Simplified camera preview - placeholder for now
@Composable
actual fun CameraPreview(
    onImageCaptured: (String) -> Unit,
    onError: (Exception) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        androidx.compose.material.Text(
            "Camera Preview (Placeholder)\nPlease use Gallery",
            color = androidx.compose.ui.graphics.Color.White
        )
    }
}

@Composable
actual fun rememberCameraPermissionLauncher(
    onPermissionResult: (Boolean) -> Unit
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        onPermissionResult(isGranted)
    }
    
    return {
        launcher.launch(Manifest.permission.CAMERA)
    }
}

@Composable
actual fun rememberGalleryLauncher(
    onImageSelected: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                
                // 1. Decode bounds to get original info
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(inputStream, null, options)
                inputStream?.close()
                
                // 2. Calculate inSampleSize (target max 1280px)
                val targetSize = 1280
                var inSampleSize = 1
                if (options.outHeight > targetSize || options.outWidth > targetSize) {
                    val halfHeight = options.outHeight / 2
                    val halfWidth = options.outWidth / 2
                    while (halfHeight / inSampleSize >= targetSize && halfWidth / inSampleSize >= targetSize) {
                        inSampleSize *= 2
                    }
                }
                
                // 3. Decode actual bitmap with sample size
                val inputStream2 = context.contentResolver.openInputStream(it)
                val finalOptions = BitmapFactory.Options().apply { 
                    this.inSampleSize = inSampleSize
                }
                val bitmap = BitmapFactory.decodeStream(inputStream2, null, finalOptions)
                inputStream2?.close()
                
                // 4. Convert to base64
                if (bitmap != null) {
                    val outputStream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
                    val byteArray = outputStream.toByteArray()
                    val base64 = Base64.encodeToString(byteArray, Base64.NO_WRAP)
                    onImageSelected(base64)
                    bitmap.recycle() // Free memory immediately
                } else {
                    onImageSelected("")
                }
            } catch (e: Exception) {
                onImageSelected("")
            }
        }
    }
    
    return {
        launcher.launch("image/*")
    }
}
