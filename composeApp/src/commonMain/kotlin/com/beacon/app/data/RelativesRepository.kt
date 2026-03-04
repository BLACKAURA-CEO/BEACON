package com.beacon.app.data

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.firestore.where
import dev.gitlive.firebase.functions.functions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable

@Serializable
data class RelativeUser(
    val uid: String,
    val email: String,
    val status: String = "accepted",
    val telegramUsername: String? = null,
    val telegramFirstName: String? = null,
    val telegramLinkedAt: Long? = null,
    val telegramLastActive: Long? = null,
    val appLastActive: Long? = null, // BEACON App activity
    val via: String? = null
)

@Serializable
data class Invitation(
    val id: String = "",
    val fromUid: String,
    val fromEmail: String,
    val toEmail: String,
    val status: String,
    val createdAt: Long
)

object RelativesRepository {
    private val db = Firebase.firestore
    private val auth = Firebase.auth

    suspend fun sendInvite(toEmail: String) {
        val user = auth.currentUser ?: throw Exception("Not logged in")
        val invite = mapOf(
            "fromUid" to user.uid,
            "fromEmail" to (user.email ?: "unknown"),
            "toEmail" to toEmail,
            "status" to "pending",
            "createdAt" to Clock.System.now().toEpochMilliseconds()
        )
        db.collection("invitations").add(invite)
    }

    suspend fun acceptInvite(inviteId: String, fromUid: String, fromEmail: String) {
        val user = auth.currentUser ?: throw Exception("Not logged in")
        
        // 1. Update Invitation Status
        db.collection("invitations").document(inviteId).update(mapOf("status" to "accepted"))

        // 2. Add to MY relatives (They are MY guardian)
        val myRelative = mapOf(
            "uid" to fromUid,
            "email" to fromEmail,
            "status" to "accepted"
        )
        db.collection("relatives").document(user.uid)
            .collection("trusted").document(fromUid).set(myRelative)

        // 3. Add ME to THEIR protected list (I am THEIR protected member)
        val meAsProtected = mapOf(
            "uid" to user.uid,
            "email" to (user.email ?: ""),
            "fullName" to (user.displayName ?: "Beacon User"),
            "addedAt" to Clock.System.now().toEpochMilliseconds()
        )
        db.collection("protected").document(fromUid)
            .collection("members").document(user.uid).set(meAsProtected)
    }

    fun getRelatives(): Flow<List<RelativeUser>> {
        val user = auth.currentUser ?: return emptyFlow()
        return db.collection("relatives").document(user.uid)
            .collection("trusted")
            .where("status", "==", "accepted")
            .snapshots
            .map { snap ->
                snap.documents.map { doc ->
                    try {
                        doc.data<RelativeUser>()
                    } catch (e: Exception) {
                        println("DEBUG: RelativeUser parse failed for ${doc.id}: ${e.message}")
                        RelativeUser(
                            uid = doc.id,
                            email = doc.get<String?>("email") ?: "",
                            status = doc.get<String?>("status") ?: "accepted",
                            telegramUsername = doc.get<String?>("telegramUsername"),
                            telegramFirstName = doc.get<String?>("telegramFirstName"),
                            telegramLinkedAt = (doc.get<Any?>("telegramLinkedAt") as? Number)?.toLong(),
                            telegramLastActive = (doc.get<Any?>("telegramLastActive") as? Number)?.toLong(),
                            via = doc.get<String?>("via")
                        )
                    }
                }
            }
            .catch { e ->
                println("Error fetching relatives: $e")
                emit(emptyList())
            }
    }

    fun getIncomingInvites(): Flow<List<Invitation>> {
        val user = auth.currentUser ?: return emptyFlow()
        val myEmail = user.email ?: return emptyFlow()
        
        return db.collection("invitations")
            .where("toEmail", "==", myEmail)
            // .where("status", "==", "pending") // Removed to avoid Composite Index requirement
            .snapshots
            .map { snap ->
                snap.documents
                    .map { doc ->
                        doc.data<Invitation>().copy(id = doc.id)
                    }
                    .filter { it.status == "pending" } // Filter in memory
            }
            .catch { e ->
                println("Error fetching invites: $e")
                emit(emptyList())
            }
    }
    @Serializable
    data class TelegramContact(
        val chatId: String,
        val username: String = "",
        val firstName: String = "",
        val lastName: String = "",
        val phoneNumber: String = "",
        val status: String = "active",
        val linkedAt: Long? = null,
        val lastActive: Long? = null,      // Telegram activity
        val appLastActive: Long? = null    // BEACON App activity
    )

    fun getTelegramContacts(): Flow<List<TelegramContact>> {
        val user = auth.currentUser
        if (user == null) {
            println("DEBUG: Auth user is null, returning empty flow")
            return emptyFlow()
        }

        val path = "users/${user.uid}/telegramContacts"
        println("DEBUG: Watching Firestore path: $path")
        return db.collection(path)
            .snapshots
            .map { snap ->
                println("DEBUG: SNAP_RECEIVED | Path: $path | Count: ${snap.documents.size}")
                snap.documents.map { doc ->
                    println("DEBUG: DOC_FOUND | ID: ${doc.id}")
                    try {
                        doc.data<TelegramContact>()
                    } catch (e: Exception) {
                        println("DEBUG: Failed to parse individual contact ${doc.id}: ${e.message}")
                        // Fallback manual parse if one doc is messy
                        val chatIdVal = doc.get<Any?>("chatId")
                        TelegramContact(
                            chatId = chatIdVal?.toString() ?: doc.id,
                            username = doc.get<String?>("username") ?: "",
                            firstName = doc.get<String?>("firstName") ?: "",
                            lastName = doc.get<String?>("lastName") ?: "",
                            phoneNumber = doc.get<String?>("phoneNumber") ?: "",
                            status = doc.get<String?>("status") ?: "active",
                            linkedAt = (doc.get<Any?>("linkedAt") as? Number)?.toLong(),
                            lastActive = (doc.get<Any?>("lastActive") as? Number)?.toLong(),
                            appLastActive = (doc.get<Any?>("appLastActive") as? Number)?.toLong()
                        )
                    }
                }
            }
            .catch { e ->
                println("DEBUG: Error fetching TG contacts: ${e.message}")
                emit(emptyList()) 
            }
    }

    @Serializable
    data class ProtectedPerson(
        val uid: String,
        val email: String,
        val fullName: String = "",
        val telegramUsername: String? = null,
        val telegramFirstName: String? = null,
        val telegramLastActive: Long? = null,
        val lastSignalTimestamp: Long = 0,
        val steps: Int = 0,
        val calories: Int = 0,
        val lastUpdated: Long = 0
    )

    fun getProtectedPeople(): Flow<List<ProtectedPerson>> {
        val user = auth.currentUser ?: return emptyFlow()
        println("DEBUG: getProtectedPeople for UID: ${user.uid}")
        
        return db.collection("protected").document(user.uid)
            .collection("members")
            .snapshots
            .map { snap ->
                println("DEBUG: getProtectedPeople snap size: ${snap.documents.size}")
                snap.documents.map { doc ->
                    try {
                        doc.data<ProtectedPerson>()
                    } catch (e: Exception) {
                        println("DEBUG: ProtectedPerson parse failed for ${doc.id}: ${e.message}")
                        
                        // Manual fallback to avoid serialization crash on Timestamps
                        ProtectedPerson(
                            uid = doc.id,
                            email = doc.get<String?>("email") ?: "",
                            fullName = doc.get<String?>("fullName") ?: "Beacon User",
                            telegramUsername = doc.get<String?>("telegramUsername"),
                            telegramFirstName = doc.get<String?>("telegramFirstName"),
                            telegramLastActive = (doc.get<Any?>("telegramLastActive") as? Number)?.toLong(),
                            lastSignalTimestamp = (doc.get<Any?>("lastSignalTimestamp") as? Number)?.toLong() ?: 0L,
                            lastUpdated = (doc.get<Any?>("lastUpdated") as? Number)?.toLong() ?: 0L
                        )
                    }
                }
            }
            .catch { e ->
                println("Error fetching protected people: $e")
                emit(emptyList())
            }
    }

    suspend fun getHealthStatsForUser(targetUid: String): Pair<Int, Int> {
        return try {
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
            
            val stepsDoc = db.collection("steps").document(targetUid)
                .collection("daily").document(today).get()
            val steps = if (stepsDoc.exists) stepsDoc.get<Int>("steps") ?: 0 else 0
            
            val calorieDoc = db.collection("dailyStats").document(targetUid)
                .collection("dates").document(today).get()
            val calories = if (calorieDoc.exists) calorieDoc.get<Int>("caloriesIn") ?: 0 else 0
            
            steps to calories
        } catch (e: Exception) {
            0 to 0
        }
    }
    suspend fun syncProtectedByTelegram(): String {
        return try {
            val functions = dev.gitlive.firebase.Firebase.functions
            val result = functions.httpsCallable("syncProtectedByTelegram").invoke()
            val data = result.data<Map<String, Any>>()
            val message = data["message"] as? String ?: "Sync completed"
            message
        } catch (e: Exception) {
            println("Sync Error: ${e.message}")
            throw e
        }
    }

    suspend fun generateMagicLinkCode(type: String = "SELF"): String {
        val user = auth.currentUser ?: return ""
        val code = (1..6).map { (('A'..'Z') + ('0'..'9')).random() }.joinToString("")
        
        return try {
            kotlinx.coroutines.withTimeout(10000) {
                db.collection("linkCodes").document(code).set(
                    mapOf(
                        "userId" to user.uid,
                        "type" to type,
                        "createdAt" to kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
                    )
                )
                code
            }
        } catch (e: Exception) {
            println("Code generation error or timeout: ${e.message}")
            ""
        }
    }
}

