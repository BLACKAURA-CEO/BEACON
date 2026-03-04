package com.beacon.app.data

actual object NotificationRepository {
    actual suspend fun getToken(): String? {
        return null // Not implemented for iOS yet
    }

    actual suspend fun syncToken() {
        // No-op
    }
}
