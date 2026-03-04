package com.beacon.app.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.ui.theme.BeaconColors
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.launch
import com.beacon.app.data.UserRepository
import org.jetbrains.compose.resources.painterResource
import beacon.composeapp.generated.resources.Res
import beacon.composeapp.generated.resources.brand_logo
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun OnboardingScreen(
    scope: kotlinx.coroutines.CoroutineScope,
    onFinished: () -> Unit
) {
    val strings = LocalAppStrings.current
    var step by remember { mutableStateOf(UserRepository.getOnboardingStepLocally()) }
    val totalSteps = 4
    
    // User Profile Data
    var fullName by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") } // in cm
    var weight by remember { mutableStateOf("") } // in kg
    var selectedGoal by remember { mutableStateOf("") }

    val auth = remember { Firebase.auth }
    val firestore = remember { Firebase.firestore }

    // Initial Load
    LaunchedEffect(Unit) {
        UserRepository.getUserProfile()?.let { profile ->
            fullName = profile["fullName"]?.toString() ?: ""
            age = profile["age"]?.toString() ?: ""
            height = profile["height"]?.toString() ?: ""
            weight = profile["weight"]?.toString() ?: ""
            selectedGoal = profile["goal"]?.toString() ?: ""
            
            val savedStep = (profile["onboardingStep"] as? Number)?.toInt() ?: 1
            if (savedStep in 1..totalSteps) {
                step = savedStep
            }
        }
    }

    Scaffold(
        backgroundColor = BeaconColors.ObsidianDeep
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 40.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(Res.drawable.brand_logo),
                    contentDescription = null,
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    strings.setupYourSignal,
                    style = MaterialTheme.typography.caption.copy(
                        color = BeaconColors.SolarOrange,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                )
            }
            
            Spacer(modifier = Modifier.height(32.dp))

            // Progress Bar
            LinearProgressIndicator(
                progress = step / totalSteps.toFloat(),
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = BeaconColors.SolarOrange,
                backgroundColor = Color.White.copy(0.1f)
            )
            
            Spacer(modifier = Modifier.height(48.dp))

            // Step Content
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it } + fadeOut())
                }
            ) { targetStep ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (targetStep) {
                        1 -> ProfileStep(fullName) { fullName = it }
                        2 -> HealthStatsStep(age, height, weight, onAgeChange = { age = it }, onHeightChange = { height = it }, onWeightChange = { weight = it })
                        3 -> GoalSelectionStep(selectedGoal) { selectedGoal = it }
                        4 -> CompletionStep()
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Navigation Buttons
            Button(
                onClick = {
                    val nextStep = step + 1
                    
                    // 1. Prepare data to save
                    val data = mutableMapOf<String, Any>(
                        "onboardingStep" to if (step < totalSteps) nextStep else step
                    )
                    
                    when (step) {
                        1 -> data["fullName"] = fullName
                        2 -> {
                            data["age"] = age.toIntOrNull() ?: 0
                            data["height"] = height.toIntOrNull() ?: 0
                            data["weight"] = weight.toIntOrNull() ?: 0
                        }
                        3 -> data["goal"] = selectedGoal
                        4 -> data["onboardingCompleted"] = true
                    }

                    // 2. Save progress locally and to cloud
                    UserRepository.setOnboardingStepLocally(if (step < totalSteps) nextStep else step)
                    scope.launch {
                        try {
                            UserRepository.updateProfile(data)
                        } catch (e: Exception) {
                            println("Step save failed: ${e.message}")
                        }
                    }

                    // 3. Navigate
                    if (step < totalSteps) {
                        step = nextStep
                    } else {
                        onFinished()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = BeaconColors.SolarOrange, contentColor = Color.White)
            ) {
                Text(if (step == totalSteps) strings.startJourney else strings.continue_, fontWeight = FontWeight.Bold)
                if (step < totalSteps) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.ArrowForward, null)
                }
            }
        }
    }
}

@Composable
fun ProfileStep(name: String, onNameChange: (String) -> Unit) {
    val strings = LocalAppStrings.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(strings.whoAreYou, style = MaterialTheme.typography.h4, color = Color.White, fontWeight = FontWeight.Bold)
        Text(strings.namePersonalizeDashboard, color = BeaconColors.TextSecondaryDark, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        OnboardingTextField(name, onNameChange, strings.fullName, KeyboardType.Text)
    }
}

@Composable
fun HealthStatsStep(age: String, height: String, weight: String, onAgeChange: (String) -> Unit, onHeightChange: (String) -> Unit, onWeightChange: (String) -> Unit) {
    val strings = LocalAppStrings.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(strings.healthVitals, style = MaterialTheme.typography.h4, color = Color.White, fontWeight = FontWeight.Bold)
        Text(strings.healthVitalsDescription, color = BeaconColors.TextSecondaryDark, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        OnboardingTextField(age, onAgeChange, strings.age, KeyboardType.Number)
        Spacer(Modifier.height(16.dp))
        OnboardingTextField(height, onHeightChange, strings.heightCm, KeyboardType.Number)
        Spacer(Modifier.height(16.dp))
        OnboardingTextField(weight, onWeightChange, strings.weightKg, KeyboardType.Number)
    }
}

@Composable
fun GoalSelectionStep(selectedGoal: String, onGoalSelected: (String) -> Unit) {
    val strings = LocalAppStrings.current
    val goals = listOf(strings.goalStayActive, strings.goalLoseWeight, strings.goalMonitorHealth, strings.goalFamilySafety)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(strings.chooseYourGoal, style = MaterialTheme.typography.h4, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(32.dp))
        goals.forEach { goal ->
            GoalCard(goal, selectedGoal == goal) { onGoalSelected(goal) }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun CompletionStep() {
    val strings = LocalAppStrings.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.CheckCircle, null, tint = BeaconColors.SolarOrange, modifier = Modifier.size(100.dp))
        Spacer(Modifier.height(24.dp))
        Text(strings.youreAllSet, style = MaterialTheme.typography.h4, color = Color.White, fontWeight = FontWeight.Bold)
        Text(strings.beaconCalibrated, color = BeaconColors.TextSecondaryDark, textAlign = TextAlign.Center)
    }
}

@Composable
fun OnboardingTextField(value: String, onValueChange: (String) -> Unit, label: String, type: KeyboardType) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = BeaconColors.TextSecondaryDark) },
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
        colors = TextFieldDefaults.textFieldColors(
            backgroundColor = Color.White.copy(0.05f),
            textColor = Color.White,
            focusedIndicatorColor = BeaconColors.SolarOrange,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@Composable
fun GoalCard(goal: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) BeaconColors.SolarOrange.copy(0.15f) else Color.White.copy(0.05f),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, BeaconColors.SolarOrange) else null
    ) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = isSelected, onClick = onClick, colors = RadioButtonDefaults.colors(selectedColor = BeaconColors.SolarOrange))
            Spacer(Modifier.width(16.dp))
            Text(goal, color = Color.White, fontWeight = FontWeight.Medium)
        }
    }
}
