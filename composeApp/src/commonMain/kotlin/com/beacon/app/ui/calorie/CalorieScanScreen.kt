package com.beacon.app.ui.calorie

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.data.CalorieApiService
import com.beacon.app.data.CalorieEntry
import com.beacon.app.data.CalorieRepository
import com.beacon.app.data.FoodAnalysis
import com.beacon.app.ui.theme.BeaconColors
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun CalorieScanScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val scaffoldState = rememberScaffoldState()
    
    var showCamera by remember { mutableStateOf(false) }
    var capturedImageBase64 by remember { mutableStateOf<String?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var analysisResult by remember { mutableStateOf<FoodAnalysis?>(null) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var hasCameraPermission by remember { mutableStateOf(false) }
    
    var showHistory by remember { mutableStateOf(false) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    
    val apiService = remember { CalorieApiService() }
    val repository = com.beacon.app.data.CalorieRepository
    
    val requestCameraPermission = rememberCameraPermissionLauncher { granted ->
        hasCameraPermission = granted
        if (granted) {
            showCamera = true
        } else {
            scope.launch {
                scaffoldState.snackbarHostState.showSnackbar("Camera permission required")
            }
        }
    }
    
    // Request permission on start
    LaunchedEffect(Unit) {
        requestCameraPermission()
    }
    
    val pickFromGallery = rememberGalleryLauncher { base64 ->
        capturedImageBase64 = base64
        showCamera = false // Hide camera preview to show the image
        analysisResult = null
    }
    
    // Scanning animation
    val infiniteTransition = rememberInfiniteTransition()
    val scanY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    
    // Dialog
    if (showHistory) {
        CalorieHistoryDialog(
            repository = repository,
            onDismiss = { showHistory = false }
        )
    }

    val strings = LocalAppStrings.current

    Scaffold(
        scaffoldState = scaffoldState,
        backgroundColor = BeaconColors.ObsidianDeep,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                TopAppBar(
                    title = { Text(strings.aiCalorieScan, style = MaterialTheme.typography.button.copy(letterSpacing = 2.sp)) },
                    navigationIcon = null,
                    actions = {
                         IconButton(onClick = { showHistory = true }) {
                             Icon(Icons.Default.DateRange, strings.appName, tint = BeaconColors.SolarOrange)
                         }
                    },
                    backgroundColor = Color.Transparent,
                    contentColor = Color.White,
                    elevation = 0.dp
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            // Status HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "AI: ${if (isAnalyzing) strings.aiAnalyzing else strings.aiReady}",
                    color = if (isAnalyzing) BeaconColors.SolarOrange else Color(0xFF4ADE80),
                    style = MaterialTheme.typography.caption,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    strings.groqVision,
                    color = Color.White.copy(0.4f),
                    style = MaterialTheme.typography.caption
                )
            }

            Spacer(Modifier.height(32.dp))

            // Camera Preview / Image Display
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(0.3f))
                    .border(1.dp, Color.White.copy(0.1f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    showCamera -> {
                        CameraPreview(
                            onImageCaptured = { base64 ->
                                capturedImageBase64 = base64
                                showCamera = false
                                analysisResult = null
                            },
                            onError = { error ->
                                scope.launch {
                                    scaffoldState.snackbarHostState.showSnackbar(
                                        "Camera error: ${error.message}"
                                    )
                                }
                                showCamera = false
                            }
                        )
                    }
                    capturedImageBase64 != null -> {
                        // Display captured image
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            DisplayBase64Image(
                                base64String = capturedImageBase64!!,
                                modifier = Modifier.fillMaxSize()
                            )
                            
                            // Overlay text
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp)
                                    .background(
                                        Color.Black.copy(0.7f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    strings.imageReady,
                                    color = BeaconColors.AuroraGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    else -> {
                        Icon(
                            Icons.Default.CameraAlt,
                            null,
                            tint = Color.White.copy(0.1f),
                            modifier = Modifier.size(100.dp)
                        )
                    }
                }

                // Scanning line animation
                if (isAnalyzing) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.TopCenter)
                            .offset(y = 350.dp * scanY)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        BeaconColors.SolarOrange,
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                // HUD Corners
                HUDCorners()
            }

            Spacer(Modifier.height(32.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { requestCameraPermission() },
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = BeaconColors.ObsidianCard
                    ),
                    enabled = !isAnalyzing
                ) {
                    Icon(Icons.Default.CameraAlt, null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.camera, color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { pickFromGallery() },
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = BeaconColors.ObsidianCard
                    ),
                    enabled = !isAnalyzing
                ) {
                    Icon(Icons.Default.PhotoLibrary, null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.gallery, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(16.dp))

            // Analyze Button
            Button(
                onClick = {
                    capturedImageBase64?.let { base64 ->
                        scope.launch {
                            isAnalyzing = true
                            val result = apiService.analyzeFood(base64)
                            result.onSuccess { analysis ->
                                analysisResult = analysis
                                showConfirmDialog = true
                            }.onFailure { error ->
                                scaffoldState.snackbarHostState.showSnackbar(
                                    "${strings.analysisFailed}: ${error.message}"
                                )
                            }
                            isAnalyzing = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                enabled = capturedImageBase64 != null && !isAnalyzing,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = BeaconColors.SolarOrange,
                    disabledBackgroundColor = BeaconColors.SolarOrange.copy(0.3f)
                )
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Text(
                        strings.analyzeFood,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Results Display
            AnimatedVisibility(
                visible = analysisResult != null && !showConfirmDialog,
                enter = slideInVertically { it } + fadeIn()
            ) {
                analysisResult?.let { result ->
                    ResultCard(result)
                }
            }
            
            Spacer(Modifier.height(32.dp))
            
            // Daily Summary Card
            val dailyState = repository.observeDailyStats(repository.getCurrentDate()).collectAsState(null)
            val dailyStats = dailyState.value
            
            dailyStats?.let { stats ->
                val progress = (stats.caloriesIn.toFloat() / 2500f).coerceIn(0.01f, 1f) 
                
                Surface(
                    color = BeaconColors.ObsidianCard,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().animateContentSize()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            strings.dailySummary,
                            style = MaterialTheme.typography.overline,
                            color = BeaconColors.TextSecondaryLight,
                            letterSpacing = 2.sp
                        )
                        
                        Spacer(Modifier.height(16.dp))
                        
                        // Progress
                         Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = 1f,
                                strokeWidth = 8.dp,
                                color = Color.White.copy(0.1f),
                                modifier = Modifier.size(120.dp)
                            )
                            CircularProgressIndicator(
                                progress = progress,
                                strokeWidth = 8.dp,
                                color = BeaconColors.SolarOrange,
                                modifier = Modifier.size(120.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${stats.caloriesIn}",
                                    style = MaterialTheme.typography.h4,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "/ 2500",
                                    style = MaterialTheme.typography.caption,
                                    color = BeaconColors.TextSecondaryLight
                                )
                            }
                        }
                        
                        Spacer(Modifier.height(24.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            SummaryItem(strings.eaten, "${stats.caloriesIn}", Color(0xFF4ADE80))
                            SummaryItem(strings.burned, "${stats.caloriesOut}", Color(0xFFF472B6))
                            SummaryItem(strings.net, "${stats.netCalories}", BeaconColors.AuroraGold)
                        }
                    }
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = successMessage != null,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
             SuccessToast(message = successMessage ?: "")
        }
    }
}

    // Confirmation Dialog
    if (showConfirmDialog && analysisResult != null) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = {
                Text(
                    strings.consumedQuestion,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text("${analysisResult!!.foodName}")
                    Text("${analysisResult!!.calories} calories")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        // 1. Close UI Immediately for responsiveness
                        showConfirmDialog = false
                        val currentImage = capturedImageBase64
                        val result = analysisResult
                        
                        // Clear state
                        capturedImageBase64 = null
                        analysisResult = null

                            // 2. Perform Save Background
                        if (result != null) {
                            scope.launch {
                                try {
                                    val entry = CalorieEntry(
                                        foodName = result.foodName,
                                        calories = result.calories,
                                        consumed = true,
                                        timestamp = Clock.System.now().toEpochMilliseconds(),
                                        confidence = result.confidence
                                    )
                                    repository.addCalorieEntry(entry)
                                    
                                    // Custom Success Toast
                                    successMessage = "${strings.success}: ${result.calories} ${strings.calories.lowercase()}"
                                    kotlinx.coroutines.delay(2000)
                                    successMessage = null
                                    
                                } catch (e: Exception) {
                                    val msg = e.message ?: ""
                                    // Use contains check for permission since we know it might fail
                                    if (msg.contains("PERMISSION_DENIED") || msg.contains("Missing or insufficient permissions")) {
                                        successMessage = strings.addedOffline
                                        kotlinx.coroutines.delay(2000)
                                        successMessage = null
                                    } else {
                                        scaffoldState.snackbarHostState.showSnackbar(
                                            "❌ Error: $msg"
                                        )
                                    }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = BeaconColors.SolarOrange
                    )
                ) {
                    Text(strings.yes, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    // Just close, do NOT save
                    showConfirmDialog = false
                    capturedImageBase64 = null
                    analysisResult = null
                }) {
                    Text(strings.no, color = BeaconColors.TextSecondaryLight)
                }
            },
            backgroundColor = BeaconColors.ObsidianCard,
            contentColor = Color.White
        )
    }
}

@Composable
fun SuccessToast(message: String) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(0.6f))
            .clickable(enabled = false) {}, // Block touches
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = BeaconColors.ObsidianCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(0.5f)),
            elevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(Color(0xFF4ADE80).copy(0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(40.dp)
                    )
                }
                
                Spacer(Modifier.height(16.dp))
                
                Text(
                    strings.success,
                    color = Color(0xFF4ADE80),
                    style = MaterialTheme.typography.caption,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                
                Spacer(Modifier.height(8.dp))
                
                Text(
                    message,
                    color = Color.White,
                    style = MaterialTheme.typography.h6,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ResultCard(result: FoodAnalysis) {
    val strings = LocalAppStrings.current
    Surface(
        color = BeaconColors.ObsidianCard,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.CheckCircle,
                    null,
                    tint = Color(0xFF4ADE80),
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        result.foodName,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    )
                    Text(
                        "${strings.confidence}: ${(result.confidence * 100).toInt()}%",
                        color = BeaconColors.TextSecondaryLight,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                NutrientBadge(
                    strings.calories,
                    "${result.calories}",
                    BeaconColors.SolarOrange
                )
            }

            if (result.description.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    result.description,
                    color = BeaconColors.TextSecondaryLight,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun HUDCorners() {
    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        val cornerSize = 24.dp
        val strokeWidth = 3.dp
        
        // Top Left
        Box(
            modifier = Modifier
                .size(cornerSize)
                .align(Alignment.TopStart)
                .border(
                    strokeWidth,
                    BeaconColors.SolarOrange,
                    RoundedCornerShape(topStart = 4.dp)
                )
        )
        // Top Right
        Box(
            modifier = Modifier
                .size(cornerSize)
                .align(Alignment.TopEnd)
                .border(
                    strokeWidth,
                    BeaconColors.SolarOrange,
                    RoundedCornerShape(topEnd = 4.dp)
                )
        )
        // Bottom Left
        Box(
            modifier = Modifier
                .size(cornerSize)
                .align(Alignment.BottomStart)
                .border(
                    strokeWidth,
                    BeaconColors.SolarOrange,
                    RoundedCornerShape(bottomStart = 4.dp)
                )
        )
        // Bottom Right
        Box(
            modifier = Modifier
                .size(cornerSize)
                .align(Alignment.BottomEnd)
                .border(
                    strokeWidth,
                    BeaconColors.SolarOrange,
                    RoundedCornerShape(bottomEnd = 4.dp)
                )
        )
    }
}

@Composable
fun NutrientBadge(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 32.sp
        )
        Text(
            label,
            color = accent,
            style = MaterialTheme.typography.caption,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}
