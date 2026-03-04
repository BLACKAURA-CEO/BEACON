package com.beacon.app.data

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable

@Serializable
data class NewsItem(
    val id: String = "",
    val title: String,
    val body: String,
    val date: Long,
    val type: String = "info" // info, warning, alert
)

object ContentRepository {
    private val db = Firebase.firestore
    private val auth = Firebase.auth

    fun getNews(): Flow<List<NewsItem>> = flow {
        try {
            println("News DEBUG: Fetching news collection...")
            val snapshot = db.collection("news").get()
            println("News DEBUG: Fetched ${snapshot.documents.size} documents")
            
            val news = snapshot.documents.map { doc ->
                // Use explicit field access instead of generic Map<String, Any> to avoid SerializationException
                val title = try { doc.get<String>("title") } catch(e: Exception) { "No Title" }
                val body = try { doc.get<String>("body") } catch(e: Exception) { "" }
                val type = try { doc.get<String>("type") } catch(e: Exception) { "info" }
                val dateVal = try { doc.get<Any>("date") } catch(e: Exception) { 0L }
                
                val dateLong = when (dateVal) {
                    is Number -> dateVal.toLong()
                    is String -> dateVal.toLongOrNull() ?: 0L
                    else -> 0L
                }
                
                NewsItem(
                    id = doc.id,
                    title = title ?: "No Title",
                    body = body ?: "",
                    date = dateLong,
                    type = type ?: "info"
                )
            }.sortedByDescending { it.date }
            
            println("News DEBUG: Successfully mapped ${news.size} news items")
            emit(news)
        } catch (e: Exception) {
            println("Error fetching news: $e")
            emit(emptyList())
        }
    }

    suspend fun submitFeedback(rating: Int, comment: String) {
        val user = auth.currentUser ?: throw Exception("Not logged in")
        val feedback = mapOf(
            "userId" to user.uid,
            "email" to (user.email ?: "anonymous"),
            "rating" to rating,
            "comment" to comment,
            "timestamp" to kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        )
        db.collection("feedback").add(feedback)
    }
}
