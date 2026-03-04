package com.beacon.app.data

expect object NotificationRepository {
    suspend fun getToken(): String?
    suspend fun syncToken()
}
