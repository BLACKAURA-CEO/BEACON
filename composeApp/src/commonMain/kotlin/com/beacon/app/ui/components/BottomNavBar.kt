package com.beacon.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import com.beacon.app.ui.theme.BeaconColors
import com.beacon.app.AppScreen
import androidx.compose.foundation.BorderStroke

@Composable
fun GlassBottomBar(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit
) {
    Surface(
        modifier = Modifier.height(72.dp).fillMaxWidth(),
        color = BeaconColors.ObsidianDeep.copy(0.95f),
        border = BorderStroke(1.dp, Color.White.copy(0.05f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left side - 2 icons
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    NavItem(
                        androidx.compose.material.icons.Icons.Default.Home, 
                        currentScreen == AppScreen.Home || currentScreen == AppScreen.CalorieScan
                    ) { onNavigate(AppScreen.Home) }
                    
                    NavItem(
                        androidx.compose.material.icons.Icons.Default.Notifications, 
                        currentScreen == AppScreen.News
                    ) { onNavigate(AppScreen.News) }
                }
                
                // Center spacer for elevated icon
                Spacer(Modifier.width(80.dp))
                
                // Right side - 2 icons
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    NavItem(
                        androidx.compose.material.icons.Icons.Default.CheckCircle, 
                        currentScreen == AppScreen.Relatives
                    ) { onNavigate(AppScreen.Relatives) }
                    
                    NavItem(
                        androidx.compose.material.icons.Icons.Default.Settings, 
                        currentScreen == AppScreen.Settings || currentScreen == AppScreen.Feedback || currentScreen == AppScreen.Referral
                    ) { onNavigate(AppScreen.Settings) }
                }
            }
            
            // Center Premium Icon - Elevated
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                PremiumCenterIcon(
                    isActive = currentScreen == AppScreen.Subscription,
                    onClick = { onNavigate(AppScreen.Subscription) }
                )
            }
        }
    }
}

@Composable
fun NavItem(icon: ImageVector, isActive: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon, 
                null, 
                tint = if (isActive) BeaconColors.SolarOrange else Color.White.copy(0.4f), 
                modifier = Modifier.size(28.dp)
            )
            if (isActive) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.size(4.dp).background(BeaconColors.SolarOrange, CircleShape))
            }
        }
    }
}

@Composable
fun PremiumCenterIcon(isActive: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .offset(y = (-16).dp) // Elevated above bar
            .size(68.dp)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // Outer glow
        Box(
            modifier = Modifier
                .size(68.dp)
                .background(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            if (isActive) BeaconColors.NeonCyan.copy(0.3f) else BeaconColors.SolarOrange.copy(0.2f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )
        
        // Main circle with gradient
        Surface(
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = BeaconColors.ObsidianDeep,
            border = BorderStroke(
                2.dp,
                brush = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = if (isActive) {
                        listOf(BeaconColors.NeonCyan, BeaconColors.NeonBlue)
                    } else {
                        listOf(BeaconColors.SolarOrange, Color(0xFFFFD700))
                    }
                )
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.Diamond,
                    contentDescription = "Premium",
                    tint = if (isActive) BeaconColors.NeonCyan else Color(0xFFFFD700),
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
