package com.beacon.app.data

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.*
import kotlinx.datetime.*

object CalorieRepository {
    
    private val firestore = Firebase.firestore
    private val auth = Firebase.auth
    
    // In-memory cache for the current day's stats (only for current session)
    private val _currentStats = MutableStateFlow<DailyStats?>(null)
    val currentStats = _currentStats.asStateFlow()

    fun getCurrentDate(): String {
        val now = Clock.System.now()
        val localDateTime = now.toLocalDateTime(TimeZone.currentSystemDefault())
        return "${localDateTime.year}-${localDateTime.monthNumber.toString().padStart(2, '0')}-${localDateTime.dayOfMonth.toString().padStart(2, '0')}"
    }

    fun observeDailyStats(date: String): Flow<DailyStats?> {
        val uid = auth.currentUser?.uid
        
        return if (uid != null) {
            firestore.collection("dailyStats")
                .document(uid)
                .collection("dates")
                .document(date)
                .snapshots
                .map { doc ->
                    if (doc.exists) {
                        try {
                            val stats = doc.data<DailyStats>()
                            if (date == getCurrentDate()) {
                                _currentStats.value = stats
                            }
                            stats
                        } catch (e: Exception) {
                            println("CalorieRepository ERROR: Firestore mapping failed: ${e.message}")
                            null
                        }
                    } else {
                        // No data in Firebase - return empty stats
                        null
                    }
                }
                .catch { e ->
                    println("Calorie observation error: ${e.message}")
                    emit(null)
                }
        } else {
            // No authenticated user - return memory cache only
            if (date == getCurrentDate()) {
                _currentStats
            } else {
                flowOf(null)
            }
        }
    }

    private suspend fun getFirestoreStats(date: String): DailyStats? {
        val uid = auth.currentUser?.uid ?: return null
        return try {
            val doc = firestore.collection("dailyStats")
                .document(uid)
                .collection("dates")
                .document(date)
                .get()
            if (doc.exists) doc.data<DailyStats>() else null
        } catch (e: Exception) {
            println("Failed to get Firestore stats: ${e.message}")
            null
        }
    }

    suspend fun updateDailyStats(date: String, update: (DailyStats) -> DailyStats) {
        val uid = auth.currentUser?.uid ?: throw Exception("User not authenticated")
        
        // Get current data from Firestore
        val current = getFirestoreStats(date) ?: DailyStats(date = date)
        val updated = update(current)
        
        // Update memory cache
        if (date == getCurrentDate()) {
            _currentStats.value = updated
        }

        // Save to Firestore only
        try {
            firestore.collection("dailyStats")
                .document(uid)
                .collection("dates")
                .document(date)
                .set(updated)
        } catch (e: Exception) {
            println("Failed to sync stats to Firestore: $e")
            throw e
        }
    }

    suspend fun addCalorieEntry(entry: CalorieEntry) {
        val today = getCurrentDate()
        updateDailyStats(today) { current ->
            current.copy(
                caloriesIn = current.caloriesIn + entry.calories,
                netCalories = current.netCalories + entry.calories,
                entries = current.entries + entry
            )
        }
        
        // P-SIGNAL: Eating is a sign of life.
        val user = auth.currentUser
        if (user != null) {
            try {
                firestore.collection("users").document(user.uid).update(
                    mapOf(
                        "lastSignalTimestamp" to Clock.System.now().toEpochMilliseconds(),
                        "status" to "safe"
                    )
                )
            } catch (e: Exception) {
                println("CalorieRepository: Failed to update signal timestamp: $e")
            }
        }
    }

    suspend fun incrementChecksToday() {
        val today = getCurrentDate()
        updateDailyStats(today) { current ->
            current.copy(checksToday = current.checksToday + 1)
        }
    }
    
    suspend fun updateLastCheckIn(timestamp: Long) {
        val today = getCurrentDate()
        updateDailyStats(today) { current ->
            current.copy(lastCheckIn = timestamp)
        }
    }
}
