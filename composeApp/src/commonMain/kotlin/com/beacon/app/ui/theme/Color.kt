package com.beacon.app.ui.theme

import androidx.compose.ui.graphics.Color

object BeaconColors {
    // Obsidian Deep (Eclipse Mode)
    val ObsidianDeep = Color(0xFF020617)
    val ObsidianCard = Color(0xFF0F172A).copy(alpha = 0.7f) // Semi-transparent for glass effect
    val ObsidianGlass = Color(0xFF1E293B).copy(alpha = 0.4f)
    val ObsidianBorder = Color(0xFFFFFFFF).copy(alpha = 0.1f)
    
    // Core Brand & Accents
    val SolarOrange = Color(0xFFFB923C) 
    val AuroraGold = Color(0xFFF59E0B)  
    val NeonIndigo = Color(0xFF6366F1)  
    val NeonCyan = Color(0xFF22D3EE)
    val NeonBlue = Color(0xFF3B82F6)
    
    // Status Colors
    val SuccessGreen = Color(0xFF4ADE80)
    val DangerRed = Color(0xFFF87171)
    
    val TextPrimaryDark = Color(0xFFF1F5F9)
    val TextSecondaryDark = Color(0xFF94A3B8)
    val TextSecondaryLight = Color(0xFFCBD5E1)
    
    // Compatibility for legacy themes
    val SolarLight = Color(0xFFFFF7ED)
    val SolarCard = Color(0xFFFFFFFF)
    val TextPrimaryLight = Color(0xFF1E293B)
}
