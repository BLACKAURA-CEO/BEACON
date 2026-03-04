package com.beacon.app.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val GROQ_API_KEY = "gsk_..._YOUR_API_KEY_HERE"
private const val GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions"

class CalorieApiService {
    
    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { 
                ignoreUnknownKeys = true 
                isLenient = true
            })
        }
    }

    private var activeModelId: String? = null

    private suspend fun getVisionModel(): String {
        activeModelId?.let { return it }

        return try {
            val response = client.get("https://api.groq.com/openai/v1/models") {
                header("Authorization", "Bearer $GROQ_API_KEY")
            }
            val bodyString = response.body<String>()
            val json = Json { ignoreUnknownKeys = true }.parseToJsonElement(bodyString)
            val data = json.jsonObject["data"]?.jsonArray
            
            // Find first model with 'vision' in name, prefer 90b if available, then 11b, then any
            val models = data?.map { it.jsonObject["id"]?.jsonPrimitive?.content ?: "" } ?: emptyList()
            
            // Log available models for debugging (in real app, use Logcat)
            // println("Available models: $models")

            // Groq changed naming convention. "vision" is gone.
            // New multimodal models (Feb 2025): llama-4-scout, llama-4-maverick
            val visionModel = models.firstOrNull { it.contains("vision", ignoreCase = true) && !it.contains("preview", ignoreCase = true) }
                ?: models.firstOrNull { it.contains("llama-4-scout", ignoreCase = true) }
                ?: models.firstOrNull { it.contains("llama-4-maverick", ignoreCase = true) }
                ?: models.firstOrNull { it.contains("vision", ignoreCase = true) }
                ?: "llama-4-scout-17b-16e-instruct" // Hardcoded fallback based on availability log
            
            // activeModelId = visionModel // Don't cache if we want to be dynamic? Actually caching is fine.
            activeModelId = visionModel
            visionModel
        } catch (e: Exception) {
            "llama-4-scout-17b-16e-instruct" // Fallback
        }
    }

    suspend fun analyzeFood(imageBase64: String): Result<FoodAnalysis> {
        return try {
            if (GROQ_API_KEY.startsWith("gsk_...")) {
                 return Result.success(FoodAnalysis("API Key Missing", 0, 0f, "Please set GROQ_API_KEY in CalorieApiService.kt"))
            }

            if (imageBase64.isBlank()) {
                return Result.failure(Exception("No image selected. Please select an image first."))
            }
            
            val modelId = getVisionModel()

            val requestBody = GroqRequest(
                model = modelId,
                messages = listOf(
                    GroqMessage(
                        role = "user",
                        content = listOf(
                            GroqContent(type = "text", text = "Analyze this food image. Return ONLY a JSON object with: foodName (string), calories (int), description (short string). Do not use markdown blocks."),
                            GroqContent(type = "image_url", image_url = GroqImageUrl(url = "data:image/jpeg;base64,$imageBase64"))
                        )
                    )
                )
            )

            val response = client.post(GROQ_API_URL) {
                header("Authorization", "Bearer $GROQ_API_KEY")
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
            
            // ... rest of the code ...
            
            val responseBody = response.body<String>()
            
            if (response.status.value != 200) {
                 // Try to parse error message from JSON
                 // Format: {"error":{"message":"..."}}
                 return try {
                     val errorJson = Json { ignoreUnknownKeys = true }.parseToJsonElement(responseBody)
                     val msg = errorJson.toString() // Simplified
                     // If model decommissioned, clear cache and retry? 
                     // For now just fail, but clarify.
                     Result.failure(Exception("API Error (${response.status.value}) Model $modelId: $msg"))
                 } catch (e: Exception) {
                     Result.failure(Exception("API Error (${response.status.value}): $responseBody"))
                 }
            }

            val parsedResponse = Json { ignoreUnknownKeys = true }.decodeFromString<GroqResponse>(responseBody)
            val content = parsedResponse.choices.firstOrNull()?.message?.content ?: throw Exception("Empty response choice")
            
            // Clean up markdown code blocks if present
            val jsonContent = content.trim().replace("```json", "").replace("```", "").trim()
            
            val parsedFoodData = try {
                 Json { ignoreUnknownKeys = true }.decodeFromString<RequestFoodData>(jsonContent)
            } catch (e: Exception) {
                // If LLM returned bad JSON, try to salvage or fail
                throw Exception("Failed to parse AI response: $jsonContent")
            }

            val analysis = FoodAnalysis(
                foodName = parsedFoodData.foodName,
                calories = parsedFoodData.calories,
                confidence = 0.9f,
                description = parsedFoodData.description
            )
            
            Result.success(analysis)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Serializable
private data class RequestFoodData(
    val foodName: String,
    val calories: Int,
    val description: String
)

@Serializable
private data class GroqRequest(
    val model: String,
    val messages: List<GroqMessage>,
    val temperature: Double = 0.7,
    val max_tokens: Int = 1000
)

@Serializable
private data class GroqMessage(
    val role: String,
    val content: List<GroqContent>
)

@Serializable
private data class GroqContent(
    val type: String,
    val text: String? = null,
    val image_url: GroqImageUrl? = null
)

@Serializable
private data class GroqImageUrl(
    val url: String
)

@Serializable
private data class GroqResponse(
    val choices: List<GroqChoice>
)

@Serializable
private data class GroqChoice(
    val message: GroqMessageContent
)

@Serializable
private data class GroqMessageContent(
    val content: String
)
