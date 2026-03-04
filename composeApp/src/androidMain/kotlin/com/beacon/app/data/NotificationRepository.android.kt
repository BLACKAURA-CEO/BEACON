package com.beacon.app.data

import com.google.firebase.messaging.FirebaseMessaging
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await

actual object NotificationRepository {
    actual suspend fun getToken(): String? {
        return try {
            FirebaseMessaging.getInstance().token.await()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    actual suspend fun syncToken() {
        try {
            val user = Firebase.auth.currentUser
            if (user != null) {
                val token = getToken()
                if (token != null) {
                    val db = Firebase.firestore
                    // Merge true to avoid overwriting other fields
                    db.collection("users").document(user.uid).update(mapOf("fcmToken" to token))
                    println("FCM Token synced: $token")
                }
            }
        } catch (e: Exception) {
            println("Error syncing FCM token: $e")
        }
    }
}
