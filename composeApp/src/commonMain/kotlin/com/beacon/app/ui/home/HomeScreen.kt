package com.beacon.app.ui.home

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.beacon.app.data.HealthRepository
import com.beacon.app.data.NotificationRepository
import com.beacon.app.sensor.Pedometer
import com.beacon.app.ui.theme.BeaconColors
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.firestore.where
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.*
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import org.jetbrains.compose.resources.painterResource
import beacon.composeapp.generated.resources.Res
import beacon.composeapp.generated.resources.brand_logo
import com.beacon.app.data.HomeState
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun HomeScreen(
    onNavigateToRelatives: () -> Unit, 
    onNavigateToSettings: () -> Unit, 
    onNavigateToNews: () -> Unit,
    onNavigateToAI: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    val firestore = remember { Firebase.firestore }
    val pedometer = remember { Pedometer() }
    
    var steps by remember { mutableStateOf(0) }
    
    val calorieStats by com.beacon.app.data.CalorieRepository.observeDailyStats(com.beacon.app.data.CalorieRepository.getCurrentDate()).collectAsState(null)
    val calories = calorieStats?.caloriesIn ?: 0
    
    // WOW: Sync HomeState with persistent daily stats
    LaunchedEffect(calorieStats) {
        calorieStats?.let {
            HomeState.todayCheckInCount = it.checksToday
            // Sync lastCheckIn from persistent storage
            if (it.lastCheckIn > 0) {
                HomeState.lastCheckIn = it.lastCheckIn
            }
        }
    }
    
    val strings = LocalAppStrings.current
    val scaffoldState = rememberScaffoldState()
    
    // Signal deployed modal state
    var showSignalDeployedModal by remember { mutableStateOf(false) }
    var showIntervalModal by remember { mutableStateOf(false) }
    var showSavedNotification by remember { mutableStateOf(false) }
    
    // Use HomeState for persistent cross-screen data
    val fullName = HomeState.fullName
    val statusMessage = HomeState.statusMessage
    val statusColor = HomeState.statusColor
    val lastCheckIn = HomeState.lastCheckIn
    val todayCheckInCount = HomeState.todayCheckInCount
    
    val dateString = remember {
        val now = Clock.System.now()
        val localDateTime = now.toLocalDateTime(TimeZone.currentSystemDefault())
        val monthName = localDateTime.month.name.substring(0, 1) + localDateTime.month.name.substring(1).lowercase()
        "${localDateTime.dayOfMonth} $monthName, ${localDateTime.year}"
    }

    // Track if profile is loaded to prevent showing wrong interval
    var isProfileLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val user = auth.currentUser ?: return@LaunchedEffect
        val profile = com.beacon.app.data.UserRepository.getUserProfile()
        HomeState.fullName = profile?.get("fullName")?.toString() ?: strings.beaconUser
        HomeState.checkInIntervalMinutes = (profile?.get("checkInIntervalMinutes") as? Int) ?: 1440
        isProfileLoaded = true
        
        // Real-time status observer
        launch {
            firestore.collection("users").document(user.uid).snapshots
                .catch { e -> println("Status observer error: ${e.message}") }
                .collect { doc ->
                    if (doc.exists) {
                        try {
                            val status = doc.get<String?>("status") ?: "safe" 
                            val rawTs = doc.get<Any?>("lastSignalTimestamp")
                            val finalTs: Long = when(rawTs) {
                                is Number -> rawTs.toLong()
                                is String -> rawTs.toLongOrNull() ?: 0L
                                else -> 0L
                            }
                            HomeState.lastCheckIn = finalTs
                            HomeState.statusMessage = if (status == "safe") strings.activeAndProtected else strings.alertActive
                            HomeState.statusColor = if (status == "safe") BeaconColors.SuccessGreen else Color.Red
                            
                            val pName = doc.get<String?>("fullName")
                            if (pName != null) HomeState.fullName = pName
                        } catch (e: Exception) {
                            println("Doc parse error: ${e.message}")
                        }
                    }
                }
        }
        
        // Count today's signals - REMOVED: Now managed by CalorieRepository.incrementChecksToday()
        
        try { NotificationRepository.syncToken() } catch (e: Exception) {}
        pedometer.start { newSteps ->
            steps = newSteps
            scope.launch { HealthRepository.syncSteps(newSteps) }
        }
    }

    Scaffold(
        scaffoldState = scaffoldState,
        backgroundColor = BeaconColors.ObsidianDeep,
        // Bottom bar is now managed globally in App.kt
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            AmbientBackground()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TopHeaderSection(onNavigateToNews)
                Spacer(Modifier.height(24.dp))
                ProfileMirrorSection(fullName, statusMessage, statusColor)
                Spacer(Modifier.height(32.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    VitalsGlassCard(
                        modifier = Modifier.weight(1f),
                        title = strings.steps,
                        value = "$steps",
                        goal = strings.stepsGoal,
                        progress = (steps / 10000f).coerceIn(0.01f, 1f),
                        colors = listOf(BeaconColors.NeonBlue, BeaconColors.SolarOrange),
                        onClick = {} // Could navigate to detailed steps if needed
                    )
                    VitalsGlassCard(
                        modifier = Modifier.weight(1f),
                        title = strings.calories,
                        value = "$calories",
                        goal = strings.consumedToday,
                        progress = (calories / 2500f).coerceIn(0.01f, 1f),
                        isCalorie = true,
                        colors = listOf(BeaconColors.NeonCyan, BeaconColors.NeonIndigo),
                        onClick = onNavigateToAI
                    )
                }

                Spacer(Modifier.height(24.dp))

                // Only show IMO OK card after profile is loaded to prevent showing wrong interval
                if (isProfileLoaded) {
                    ImoOKActionCard(
                        lastTimestamp = lastCheckIn,
                        countToday = todayCheckInCount,
                        dateLabel = dateString,
                        checkInIntervalMinutes = HomeState.checkInIntervalMinutes,
                        onOpenSettings = { showIntervalModal = true },
                        onAction = {
                            scope.launch {
                                val user = auth.currentUser ?: return@launch
                                val currentTimestamp = Clock.System.now().toEpochMilliseconds()
                                
                                // Optimistic UI Update in HomeState
                                HomeState.todayCheckInCount++
                                HomeState.lastCheckIn = currentTimestamp
                                
                                val signalData = mapOf(
                                    "userId" to user.uid,
                                    "status" to "alive",
                                    "timestamp" to currentTimestamp,
                                    "source" to "glow_checkin"
                                )
                                try {
                                    launch { 
                                        com.beacon.app.data.CalorieRepository.incrementChecksToday()
                                        com.beacon.app.data.CalorieRepository.updateLastCheckIn(currentTimestamp)
                                    }
                                    firestore.collection("signals").add(signalData)
                                    
                                    // WOW: Update user profile for global sync
                                    firestore.collection("users").document(user.uid).update(
                                        "lastSignalTimestamp" to currentTimestamp,
                                        "status" to "safe"
                                    )
                                    
                                    showSignalDeployedModal = true
                                } catch (e: Exception) {
                                    scaffoldState.snackbarHostState.showSnackbar(strings.connectionError)
                                }
                            }
                        }
                    )
                } else {
                    // Placeholder while loading - matches card height to prevent layout shift
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = BeaconColors.NeonBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                
                
                Spacer(Modifier.height(32.dp))
            }
            
            // Signal Deployed Modal
            if (showSignalDeployedModal) {
                SignalDeployedModal(onDismiss = { showSignalDeployedModal = false })
            }

            if (showIntervalModal) {
                SignalIntervalModal(
                    currentInterval = HomeState.checkInIntervalMinutes,
                    onDismiss = { showIntervalModal = false },
                    onSelectInterval = { minutes ->
                        scope.launch {
                            try {
                                val now = System.currentTimeMillis()
                                com.beacon.app.data.UserRepository.updateProfile(
                                    mapOf(
                                        "checkInIntervalMinutes" to minutes,
                                        "lastCheckInTimestamp" to now
                                    )
                                )
                                HomeState.checkInIntervalMinutes = minutes
                                HomeState.lastCheckIn = now
                                showIntervalModal = false
                                showSavedNotification = true
                                // Auto-hide after 2 seconds
                                kotlinx.coroutines.delay(2000)
                                showSavedNotification = false
                            } catch (e: Exception) {
                                // Ignore
                            }
                        }
                    }
                )
            }

            // Modern Saved Notification
            if (showSavedNotification) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    SavedNotification()
                }
            }
        }
    }
}

@Composable
fun AmbientBackground() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(color = BeaconColors.ObsidianDeep)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(BeaconColors.NeonCyan.copy(0.08f), Color.Transparent),
                center = Offset(0f, 0f),
                radius = 800f
            ),
            radius = 800f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(BeaconColors.SolarOrange.copy(0.05f), Color.Transparent),
                center = Offset(size.width, size.height * 0.7f),
                radius = 1000f
            ),
            radius = 1000f
        )
    }
}

@Composable
fun TopHeaderSection(onAlerts: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(Res.drawable.brand_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape) // Remove black corners
                    .border(1.dp, Color.White.copy(0.1f), CircleShape)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "BEACON",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
        }
        
        Box(
            modifier = Modifier.size(48.dp).background(Color.White.copy(0.05f), CircleShape).clickable { onAlerts() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Notifications, null, tint = BeaconColors.SolarOrange, modifier = Modifier.size(24.dp))
            Box(Modifier.size(8.dp).align(Alignment.TopEnd).offset((-4).dp, 4.dp).background(Color.Red, CircleShape))
        }
    }
}

@Composable
fun ProfileMirrorSection(name: String, status: String, statusColor: Color = BeaconColors.SuccessGreen) {
    val initials = name.split(" ")
        .mapNotNull { it.firstOrNull()?.toString() }
        .take(2)
        .joinToString("")
        .ifEmpty { "U" }
        .uppercase()

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val strings = LocalAppStrings.current
        Text(strings.protectedPerson, color = BeaconColors.TextSecondaryDark, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
        
        Box(contentAlignment = Alignment.Center) {
            // "Wow" Glow Effect
            Canvas(Modifier.size(130.dp)) {
                // Outer sweep gradient ring
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            BeaconColors.NeonCyan, 
                            BeaconColors.SolarOrange, 
                            BeaconColors.NeonIndigo,
                            BeaconColors.NeonCyan
                        )
                    ),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                // Inner radial glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BeaconColors.SolarOrange.copy(0.15f), Color.Transparent),
                        center = center,
                        radius = 60.dp.toPx()
                    )
                )
            }
            
            // Avatar Container
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF1a1a1a), Color.Black)
                        )
                    )
                    .border(2.dp, Color.White.copy(0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                 Text(
                    text = initials,
                    style = MaterialTheme.typography.h3,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp
                 )
            }
        }
        
        Spacer(Modifier.height(16.dp))
        Text(name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(statusColor, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(status, color = statusColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun VitalsGlassCard(
    modifier: Modifier = Modifier, 
    title: String, 
    value: String, 
    goal: String, 
    progress: Float, 
    isCalorie: Boolean = false, 
    colors: List<Color>,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(200.dp)
            .clickable { onClick() },
        color = BeaconColors.ObsidianGlass,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, BeaconColors.ObsidianBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Default.KeyboardArrowRight, null, tint = Color.White.copy(0.3f), modifier = Modifier.size(16.dp))
            }
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = 1f, color = Color.White.copy(0.05f), strokeWidth = 6.dp, modifier = Modifier.size(80.dp))
                Canvas(Modifier.size(80.dp)) {
                    drawArc(brush = Brush.linearGradient(colors), startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (isCalorie) Icons.Default.CameraAlt else Icons.Rounded.DirectionsWalk, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(16.dp))
                    Text(value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    Text(title.uppercase(), color = Color.White.copy(0.4f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(goal, color = BeaconColors.TextSecondaryDark, fontSize = 10.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun ImoOKActionCard(
    lastTimestamp: Long, 
    countToday: Int, 
    dateLabel: String, 
    checkInIntervalMinutes: Int, 
    onOpenSettings: () -> Unit,
    onAction: () -> Unit
) {
    val strings = LocalAppStrings.current
    // Real-time countdown state
    var currentTime by remember { mutableStateOf(Clock.System.now().toEpochMilliseconds()) }
    
    // Update every second for real-time countdown
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Clock.System.now().toEpochMilliseconds()
            kotlinx.coroutines.delay(1000)
        }
    }
    
    val diffMs = if (lastTimestamp == 0L) Long.MAX_VALUE else currentTime - lastTimestamp
    val diffHours = diffMs / (1000 * 60 * 60)
    
    // Calculate remaining time until dynamic deadline
    val intervalMs = checkInIntervalMinutes * 60 * 1000L
    val remainingMs = if (lastTimestamp == 0L) 0L else (intervalMs - diffMs).coerceAtLeast(0L)
    val remainingHours = (remainingMs / (1000 * 60 * 60)).toInt()
    val remainingMinutes = ((remainingMs % (1000 * 60 * 60)) / (1000 * 60)).toInt()
    val remainingSeconds = ((remainingMs % (1000 * 60)) / 1000).toInt()
    
    // Progress for circular indicator
    val timerProgress = if (lastTimestamp == 0L) 0f else (remainingMs.toFloat() / intervalMs).coerceIn(0f, 1f)
    
    // Determine state based on dynamic interval
    // Safety buffer: Warning starts at 75% of interval elapsed
    val elapsedRatio = if (intervalMs > 0) diffMs.toDouble() / intervalMs else 1.0
    val state = when {
        countToday > 0 && elapsedRatio < 1.0 -> "SAFE"
        elapsedRatio < 1.0 -> "SAFE"
        elapsedRatio < 1.5 -> "WARNING" // 50% grace period
        else -> "CRITICAL"
    }

    val (cardColor, accentColor, icon) = when(state) {
        "SAFE" -> Triple(BeaconColors.ObsidianGlass, BeaconColors.SuccessGreen, Icons.Default.CheckCircle)
        "WARNING" -> Triple(BeaconColors.SolarOrange.copy(0.1f), BeaconColors.SolarOrange, Icons.Default.Warning)
        else -> Triple(Color.Red.copy(0.15f), Color.Red, Icons.Default.NewReleases)
    }
    
    // Timer color based on remaining time
    val timerColor = when {
        remainingHours >= 12 -> BeaconColors.SuccessGreen
        remainingHours >= 6 -> BeaconColors.NeonCyan
        remainingHours >= 1 -> BeaconColors.SolarOrange
        else -> Color.Red
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        color = cardColor,
        shape = RoundedCornerShape(32.dp),
        border = BorderStroke(1.dp, accentColor.copy(0.3f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { onAction() }
                .padding(20.dp)
        ) {
            // Background Decorative Elements
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(timerColor.copy(0.08f), Color.Transparent)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = 200f
                )
            }

            // Main Layout
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left side - Info Column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top - Date and Title
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                dateLabel, 
                                color = Color.White.copy(0.5f), 
                                fontSize = 11.sp, 
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.width(8.dp))
                            // Settings Icon
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(Color.White.copy(0.1f), CircleShape)
                                    .clickable { onOpenSettings() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Settings, null, tint = Color.White.copy(0.7f), modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            strings.imOk, 
                            color = Color.White, 
                            fontWeight = FontWeight.Black, 
                            fontSize = 28.sp, 
                            letterSpacing = (-1).sp
                        )
                    }
                    
                    // Bottom - Status and Checks
                    Column {
                        // Status Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(accentColor, CircleShape)
                            )
                            Text(
                                when(state) {
                                    "SAFE" -> strings.secure
                                    "WARNING" -> strings.statusWarning
                                    else -> strings.statusCritical
                                }, 
                                color = accentColor, 
                                fontSize = 14.sp, 
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        Spacer(Modifier.height(8.dp))
                        
                        // Checks Today Badge
                        Surface(
                            color = Color.White.copy(0.08f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = BeaconColors.SuccessGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "${strings.today}: ",
                                    color = Color.White.copy(0.5f),
                                    fontSize = 12.sp
                                )
                                Text(
                                    "$countToday",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
                
                // Right side - Timer and Brand
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top - Brand Logo with Name
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "BEACON",
                            color = Color.White.copy(0.4f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Image(
                            painter = painterResource(Res.drawable.brand_logo),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp).clip(CircleShape)
                        )
                    }
                    
                    // Center-Bottom - Circular Timer
                    Box(
                        modifier = Modifier.size(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Outer glow
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(timerColor.copy(0.15f), Color.Transparent)
                                    ),
                                    shape = CircleShape
                                )
                        )
                        
                        // Background circle
                        CircularProgressIndicator(
                            progress = 1f,
                            color = Color.White.copy(0.1f),
                            strokeWidth = 6.dp,
                            modifier = Modifier.size(90.dp)
                        )
                        
                        // Progress arc
                        Canvas(Modifier.size(90.dp)) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(timerColor, timerColor.copy(0.6f), timerColor)
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * timerProgress,
                                useCenter = false,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        
                        // Timer content inside circle
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (lastTimestamp == 0L || remainingMs == 0L) {
                                Icon(
                                    Icons.Default.TouchApp,
                                    contentDescription = null,
                                    tint = timerColor,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    strings.tap,
                                    color = timerColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black
                                )
                            } else {
                                // Hours:Minutes large
                                Text(
                                    "${remainingHours.toString().padStart(2, '0')}:${remainingMinutes.toString().padStart(2, '0')}",
                                    color = timerColor,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black
                                )
                                // Seconds smaller
                                Text(
                                    ":${remainingSeconds.toString().padStart(2, '0')}",
                                    color = timerColor.copy(0.7f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Bottom bar and NavItem were moved to com.beacon.app.ui.components.BottomNavBar.kt

@Composable
fun SignalDeployedModal(onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    // Auto-dismiss after 3 seconds
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(3000)
        onDismiss()
    }
    
    // Animations
    val infiniteTransition = rememberInfiniteTransition()
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )
    
    // Entry animation
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.5f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f)
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(300)
    )
    
    // Full screen overlay
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(0.85f))
            .clickable { onDismiss() }
            .graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center
    ) {
        // Gradient background glow
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BeaconColors.SuccessGreen.copy(glowAlpha * 0.3f), Color.Transparent),
                    center = center,
                    radius = 400f
                ),
                radius = 500f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BeaconColors.NeonCyan.copy(glowAlpha * 0.2f), Color.Transparent),
                    center = center,
                    radius = 600f
                ),
                radius = 700f
            )
        }
        
        // Modal Card
        Surface(
            modifier = Modifier
                .padding(32.dp)
                .graphicsLayer { 
                    scaleX = scale
                    scaleY = scale
                },
            color = BeaconColors.ObsidianGlass,
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.5.dp, Brush.linearGradient(
                colors = listOf(BeaconColors.SuccessGreen.copy(0.5f), BeaconColors.NeonCyan.copy(0.3f), BeaconColors.SuccessGreen.copy(0.5f))
            ))
        ) {
            Column(
                modifier = Modifier
                    .padding(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Animated Shield with rotating gradient border
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Rotating gradient ring
                    Canvas(Modifier.size(120.dp).graphicsLayer { rotationZ = rotationAngle }) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    BeaconColors.SuccessGreen,
                                    BeaconColors.NeonCyan,
                                    BeaconColors.SuccessGreen.copy(0.3f),
                                    BeaconColors.NeonCyan,
                                    BeaconColors.SuccessGreen
                                )
                            ),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    
                    // Inner glow circle
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .graphicsLayer { 
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(BeaconColors.SuccessGreen.copy(0.3f), Color.Transparent)
                                ),
                                shape = CircleShape
                            )
                    )
                    
                    // Shield icon
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(BeaconColors.SuccessGreen.copy(0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = BeaconColors.SuccessGreen,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
                
                Spacer(Modifier.height(28.dp))
                
                // Title
                Text(
                    strings.signalDeployed,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
                
                Spacer(Modifier.height(8.dp))
                
                // Subtitle
                Text(
                    strings.signalSent,
                    color = BeaconColors.TextSecondaryDark,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                
                Spacer(Modifier.height(24.dp))
                
                // Status badge
                Surface(
                    color = BeaconColors.SuccessGreen.copy(0.15f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BeaconColors.SuccessGreen.copy(0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .graphicsLayer { scaleX = pulseScale; scaleY = pulseScale }
                                .background(BeaconColors.SuccessGreen, CircleShape)
                        )
                        Text(
                            strings.protectedSecure,
                            color = BeaconColors.SuccessGreen,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                
                Spacer(Modifier.height(32.dp))
                
                // Dismiss hint
                Text(
                    strings.tapToDismiss,
                    color = Color.White.copy(0.3f),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun SignalIntervalModal(
    currentInterval: Int,
    onDismiss: () -> Unit,
    onSelectInterval: (Int) -> Unit
) {
    val options = listOf(
        1 to "1 Minute",
        5 to "5 Minutes",
        15 to "15 Minutes",
        30 to "30 Minutes",
        60 to "1 Hour",
        360 to "6 Hours",
        720 to "12 Hours",
        1440 to "24 Hours"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = BeaconColors.ObsidianDeep,
            border = BorderStroke(1.dp, BeaconColors.ObsidianBorder),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Check-in Interval",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "How often should we check if you're OK?",
                    color = Color.White.copy(0.6f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (minutes, label) ->
                        val isSelected = currentInterval == minutes
                        val bgColor = if (isSelected) BeaconColors.NeonBlue.copy(0.2f) else Color.White.copy(0.05f)
                        val borderColor = if (isSelected) BeaconColors.NeonBlue else Color.Transparent
                        
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bgColor,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectInterval(minutes) }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    label,
                                    color = if (isSelected) BeaconColors.NeonBlue else Color.White,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                if (isSelected) {
                                    Icon(Icons.Default.Check, null, tint = BeaconColors.NeonBlue)
                                }
                            }
                        }
                    }
                }
                
                Spacer(Modifier.height(24.dp))
                
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color.White.copy(0.1f)),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    elevation = null
                ) {
                    Text("Cancel", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun SavedNotification() {
    val infiniteTransition = rememberInfiniteTransition()
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        )
    )

    Box(
        modifier = Modifier
            .padding(24.dp)
            .scale(scale)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        BeaconColors.NeonBlue.copy(alpha = 0.2f),
                        BeaconColors.NeonCyan.copy(alpha = 0.15f)
                    )
                ),
                RoundedCornerShape(24.dp)
            )
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        BeaconColors.NeonBlue.copy(alpha = 0.6f),
                        BeaconColors.NeonCyan.copy(alpha = 0.4f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 48.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = BeaconColors.SuccessGreen,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Saved",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 0.5.sp
            )
        }
    }
}

