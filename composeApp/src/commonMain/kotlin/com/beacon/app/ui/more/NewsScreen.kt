package com.beacon.app.ui.more

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.data.ContentRepository
import com.beacon.app.data.NewsItem
import com.beacon.app.ui.theme.BeaconColors
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun NewsScreen(onBack: () -> Unit) {
    var newsList by remember { mutableStateOf<List<NewsItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        ContentRepository.getNews().collect { items ->
            newsList = items
            isLoading = false
        }
    }

    val strings = LocalAppStrings.current
    Box(Modifier.fillMaxSize().background(BeaconColors.ObsidianDeep)) {
        Box(Modifier.size(300.dp).align(Alignment.TopEnd).background(
            Brush.radialGradient(listOf(BeaconColors.NeonIndigo.copy(0.15f), Color.Transparent))
        ))

        Scaffold(
            backgroundColor = Color.Transparent,
            topBar = {
                Box(Modifier.statusBarsPadding()) {
                    TopAppBar(
                        title = { 
                            Column {
                                Text(strings.notifications, style = MaterialTheme.typography.button.copy(letterSpacing = 2.sp, color = Color.White))
                                Text(strings.systemSecurityAlerts, style = MaterialTheme.typography.caption.copy(color = BeaconColors.TextSecondaryLight))
                            }
                        },

                        actions = {
                            TextButton(onClick = {}) {
                                Text(strings.clearAll, color = BeaconColors.SolarOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        },
                        backgroundColor = Color.Transparent,
                        contentColor = Color.White,
                        elevation = 0.dp
                    )
                }
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BeaconColors.SolarOrange)
                    }
                } else if (newsList.isEmpty()) {
                    EmptyAlertsPlaceholder()
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(newsList) { item ->
                            GlassAlertCard(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassAlertCard(item: NewsItem) {
    val isSecurity = item.type == "alert"
    val accentColor = if (isSecurity) BeaconColors.SolarOrange else BeaconColors.NeonCyan
    
    Surface(
        color = BeaconColors.ObsidianGlass,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, BeaconColors.ObsidianBorder),
        elevation = 0.dp
    ) {
        Row(Modifier.padding(20.dp).fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSecurity) Icons.Default.Warning else Icons.Default.Notifications,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(Modifier.width(16.dp))
            
            Column(Modifier.weight(1f)) {
                val strings = LocalAppStrings.current
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (isSecurity) strings.securityEvent else strings.systemUpdate,
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                    Text(strings.justNow, color = BeaconColors.TextSecondaryDark, fontSize = 10.sp)
                }
                
                Spacer(Modifier.height(4.dp))
                
                Text(
                    text = item.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                
                Spacer(Modifier.height(4.dp))
                
                Text(
                    text = item.body,
                    color = BeaconColors.TextSecondaryLight,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                
                if (isSecurity) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = accentColor.copy(0.15f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.clickable { }
                    ) {
                        Text(
                            strings.takeAction,
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyAlertsPlaceholder() {
    val strings = LocalAppStrings.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(80.dp).background(Color.White.copy(0.03f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Check, null, tint = BeaconColors.SuccessGreen, modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(strings.allSecure, color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
            Text(strings.noNewAlerts, color = BeaconColors.TextSecondaryDark, fontSize = 14.sp)
        }
    }
}
