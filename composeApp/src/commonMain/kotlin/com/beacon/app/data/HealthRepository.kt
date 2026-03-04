package com.beacon.app.data

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

object HealthRepository {
    private val db = Firebase.firestore
    private val auth = Firebase.auth
    
    private var lastSavedSteps = 0
    private var lastSaveTime = 0L
    private var currentUserId: String? = null

    suspend fun syncSteps(currentSteps: Int) {
        val user = auth.currentUser ?: return
        val uid = user.uid
        
        // Reset in-memory cache if user changed
        if (currentUserId != uid) {
            lastSavedSteps = 0
            lastSaveTime = 0L
            currentUserId = uid
        }
        
        // Throttling: Save only if > 50 steps differ OR > 1 min passed
        val now = Clock.System.now().toEpochMilliseconds()
        if (currentSteps - lastSavedSteps < 50 && now - lastSaveTime < 60_000) {
            return
        }

        try {
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
            val docRef = db.collection("steps").document(uid).collection("daily").document(today)
            
            // We use merge to not overwrite other fields if any
            // Note: Pedometer usually returns total steps since boot. 
            // Real app needs logic to reset at midnight or track offset.
            // For MVP, we just save the raw value or incremental if we had a proper manager.
            // Assuming Pedometer provides "steps today" (iOS does, Android resets on boot).
            // Simplified logic: Just update 'steps' field.
            
            docRef.set(mapOf(
                "steps" to currentSteps,
                "lastUpdated" to now
            ), merge = true)

            // P-SIGNAL: Walking is a sign of life. Update user's last signal.
            db.collection("users").document(uid).update(
                mapOf(
                    "lastSignalTimestamp" to now,
                    "status" to "safe"
                )
            )

            lastSavedSteps = currentSteps
            lastSaveTime = now
            println("Steps synced: $currentSteps")
        } catch (e: Exception) {
            println("Failed to sync steps: $e")
        }
    }
}
