package com.beacon.app.data

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import com.russhwolf.settings.get
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow

@Serializable
data class UserProfile(
    val fullName: String? = null,
    val goal: String? = null,
    val age: Int? = null,
    val height: Int? = null,
    val weight: Int? = null,
    val onboardingCompleted: Boolean? = null,
    val onboardingStep: Int? = null,
    val telegramUsername: String? = null,
    val telegramFirstName: String? = null,
    val telegramChatId: Long? = null,
    val telegramLinkedAt: Long? = null,
    val telegramLastActive: Long? = null,
    val appLastActive: Long? = null,
    val checkInIntervalMinutes: Int? = null
)

object UserRepository {
    private val auth = Firebase.auth
    private val db = Firebase.firestore
    private val settings = Settings()

    private val _userProfileState = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Any>>(emptyMap())
    val userProfileState = _userProfileState.asStateFlow()

    private const val PREF_ONBOARDING_COMPLETED = "onboarding_completed"
    private const val PREF_ONBOARDING_STEP = "onboarding_step"

    suspend fun updateProfile(data: Map<String, Any>) {
        val user = auth.currentUser ?: throw Exception("Not login")
        db.collection("users").document(user.uid).set(data, merge = true)
        
        // Sync local cache
        if (data["onboardingCompleted"] == true) {
            setOnboardingCompletedLocally(true)
        }
        
        // Refresh global state immediately
        getUserProfile() 
    }

    suspend fun signOut() {
        auth.currentUser?.uid?.let { uid ->
            settings.remove("${uid}_onboarding_completed")
            settings.remove("${uid}_onboarding_step")
        }
        _userProfileState.value = emptyMap()
        auth.signOut()
    }
    
    fun isOnboardingCompletedLocally(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        val status = settings.get<Boolean>("${uid}_onboarding_completed") ?: false
        println("UserRepository DEBUG: Local Onboarding Check for $uid: $status")
        return status
    }

    fun setOnboardingCompletedLocally(completed: Boolean) {
        auth.currentUser?.uid?.let { uid ->
            println("UserRepository DEBUG: Saving Local Onboarding for $uid: $completed")
            settings["${uid}_onboarding_completed"] = completed
        }
    }

    fun getOnboardingStepLocally(): Int {
        val uid = auth.currentUser?.uid ?: return 1
        return settings.get<Int>("${uid}_onboarding_step") ?: 1
    }

    fun setOnboardingStepLocally(step: Int) {
        auth.currentUser?.uid?.let { uid ->
            settings["${uid}_onboarding_step"] = step
        }
    }

    suspend fun getUserProfile(): Map<String, Any>? {
        val user = auth.currentUser ?: return null
        println("UserRepository DEBUG: Fetching for ${user.uid}")
        return try {
            val doc = db.collection("users").document(user.uid).get()
            if (!doc.exists) {
                println("UserRepository DEBUG: No doc for ${user.uid}")
                return null
            }
            
            val raw = doc.data<RawUserProfile>()
            
            // Map RawUserProfile to our flat Map structure (keeping backward compatibility with UI usage)
            val fullName = raw.fullName ?: ""
            val goal = raw.goal ?: ""
            val age = raw.age ?: 0
            val height = raw.height ?: 0
            val weight = raw.weight ?: 0
            val onboardingCompleted = raw.onboardingCompleted ?: false
            val onboardingStep = raw.onboardingStep ?: 1
            
            val telegramUsername = (raw.telegramUsername ?: raw.telegram_username)?.takeIf { it.isNotEmpty() }
            val telegramFirstName = (raw.telegramFirstName ?: raw.first_name)?.takeIf { it.isNotEmpty() }
            // Check multiple possible keys for chat ID
            val telegramChatId = raw.telegramChatId ?: raw.telegram_chat_id ?: raw.chat_id ?: raw.telegramId ?: 0L
            val telegramLinkedAt = raw.telegramLinkedAt ?: raw.telegram_linked_at ?: raw.linked_at ?: 0L

            println("UserRepository DEBUG: Parsed Profile for ${user.uid}: $fullName, TG: $telegramUsername ($telegramChatId)")

            val resultMap = mapOf(
                "fullName" to fullName,
                "goal" to goal,
                "age" to age.toString(),
                "height" to height.toString(),
                "weight" to weight.toString(),
                "onboardingCompleted" to onboardingCompleted,
                "onboardingStep" to onboardingStep,
                "telegramUsername" to (telegramUsername ?: ""),
                "telegramFirstName" to (telegramFirstName ?: ""),
                "telegramChatId" to telegramChatId,
                "telegramLinkedAt" to telegramLinkedAt,
                "checkInIntervalMinutes" to (raw.checkInIntervalMinutes ?: 1440)
            )
            
            // Update global state and local cache
            _userProfileState.value = resultMap
            if (onboardingCompleted) setOnboardingCompletedLocally(true)
            setOnboardingStepLocally(onboardingStep)
            
            resultMap
        } catch (e: Exception) {
            println("UserRepository ERROR: ${e.message}")
            null
        }
    }

    fun getUserProfileFlow(): kotlinx.coroutines.flow.Flow<UserProfile?> {
        val user = auth.currentUser
        if (user == null) {
            return kotlinx.coroutines.flow.flowOf(null)
        }
        
        return db.collection("users").document(user.uid).snapshots.map { doc ->
            try {
                if (doc.exists) {
                    val raw = doc.data<RawUserProfile>()
                    UserProfile(
                        fullName = raw.fullName,
                        goal = raw.goal,
                        age = raw.age,
                        height = raw.height,
                        weight = raw.weight,
                        onboardingCompleted = raw.onboardingCompleted,
                        onboardingStep = raw.onboardingStep,
                        telegramUsername = raw.telegramUsername ?: raw.telegram_username,
                        telegramFirstName = raw.telegramFirstName ?: raw.first_name,
                        telegramChatId = raw.telegramChatId ?: raw.telegram_chat_id ?: raw.chat_id ?: raw.telegramId,
                        telegramLinkedAt = raw.telegramLinkedAt ?: raw.telegram_linked_at ?: raw.linked_at,
                        telegramLastActive = raw.telegramLastActive,
                        appLastActive = raw.appLastActive,
                        checkInIntervalMinutes = raw.checkInIntervalMinutes ?: 1440
                    )
                } else {
                    null
                }
            } catch (e: Exception) {
                println("UserRepository ERROR flow: ${e.message}")
                null
            }
        }
    }

    // Helper to get current user ID quickly
    fun getCurrentUserId(): String? = auth.currentUser?.uid
}

@Serializable
private data class RawUserProfile(
    val fullName: String? = null,
    val goal: String? = null,
    val age: Int? = null,
    val height: Int? = null,
    val weight: Int? = null,
    val onboardingCompleted: Boolean? = null,
    val onboardingStep: Int? = null,
    val checkInIntervalMinutes: Int? = null,
    
    // Telegram Fields (Standard)
    val telegramUsername: String? = null,
    val telegramFirstName: String? = null,
    val telegramChatId: Long? = null,
    val telegramLinkedAt: Long? = null,
    val telegramLastActive: Long? = null,
    val appLastActive: Long? = null,
    val telegramId: Long? = null,

    // Telegram Fields (Snake Case Fallbacks)
    val telegram_username: String? = null,
    val first_name: String? = null,
    val telegram_chat_id: Long? = null,
    val chat_id: Long? = null,
    val telegram_linked_at: Long? = null,
    val linked_at: Long? = null
)
