package com.beacon.app.data

import kotlinx.serialization.Serializable

@Serializable
data class CalorieEntry(
    val foodName: String,
    val calories: Int,
    val consumed: Boolean,
    val timestamp: Long,
    val confidence: Float = 0.0f
)

@Serializable
data class DailyStats(
    val date: String,
    val caloriesIn: Int = 0,
    val caloriesOut: Int = 0,
    val netCalories: Int = 0,
    val entries: List<CalorieEntry> = emptyList(),
    val checksToday: Int = 0,
    val lastCheckIn: Long = 0L
)

@Serializable
data class FoodAnalysis(
    val foodName: String,
    val calories: Int,
    val confidence: Float,
    val description: String = ""
)
