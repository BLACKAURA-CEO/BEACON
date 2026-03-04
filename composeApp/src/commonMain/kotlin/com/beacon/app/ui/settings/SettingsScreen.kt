package com.beacon.app.ui.settings

import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.collect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.data.UserRepository
import com.beacon.app.ui.theme.BeaconColors
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import beacon.composeapp.generated.resources.Res
import beacon.composeapp.generated.resources.brand_logo
import com.beacon.app.ui.lang.LanguageManager
import com.beacon.app.ui.lang.LocalAppStrings
import com.beacon.app.ui.lang.AppLanguage

@Composable
fun SettingsScreen(
    onBack: () -> Unit, 
    onLogout: () -> Unit,
    onNavigateToFeedback: () -> Unit,
    onNavigateToSubscription: () -> Unit,
    onNavigateToReferral: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val showEditProfileDialogState = remember { mutableStateOf(false) }
    val showLanguageDialogState = remember { mutableStateOf(false) }
    val scaffoldState = rememberScaffoldState()
    val strings = LocalAppStrings.current

    val user = Firebase.auth.currentUser
    val userEmail = user?.email ?: "user@example.com"
    val defaultUserName = user?.displayName ?: "User"

    val profileDataState = remember { mutableStateOf<Map<String, Any>>(emptyMap()) }
    
    // Derived state for the UI
    val nameState = remember { mutableStateOf<String>(defaultUserName) }
    val goalState = remember { mutableStateOf<String>("") }
    val ageState = remember { mutableStateOf<String>("") }
    val heightState = remember { mutableStateOf<String>("") }
    val weightState = remember { mutableStateOf<String>("") }

    // Sync state when profile changes
    LaunchedEffect(profileDataState.value) {
        if (profileDataState.value.isNotEmpty()) {
            nameState.value = (profileDataState.value["fullName"] as? String) ?: defaultUserName
            goalState.value = (profileDataState.value["goal"] as? String) ?: ""
            ageState.value = profileDataState.value["age"]?.toString() ?: ""
            heightState.value = profileDataState.value["height"]?.toString() ?: ""
            weightState.value = profileDataState.value["weight"]?.toString() ?: ""
        }
    }

    LaunchedEffect(Unit) {
        UserRepository.getUserProfile()
        // Collect flow manually for maximum KMP stability
        UserRepository.userProfileState.collect { profileDataState.value = it }
    }

    Scaffold(
        backgroundColor = BeaconColors.ObsidianDeep,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                TopAppBar(
                    title = { 
                        Text(
                            strings.settingsTitle.uppercase(), 
                            style = MaterialTheme.typography.button.copy(
                                letterSpacing = 3.sp,
                                fontWeight = FontWeight.Black
                            )
                        ) 
                    },
                    backgroundColor = Color.Transparent,
                    contentColor = Color.White,
                    elevation = 0.dp
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            com.beacon.app.ui.home.AmbientBackground()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // 1. Profile Perspective Section
                Surface(
                    color = BeaconColors.ObsidianGlass,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, BeaconColors.ObsidianBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(Modifier.size(86.dp).background(BeaconColors.SolarOrange.copy(0.1f), CircleShape))
                            Image(
                                painter = painterResource(Res.drawable.brand_logo),
                                contentDescription = null,
                                modifier = Modifier.size(60.dp).clip(CircleShape)
                            )
                        }
                        
                        Spacer(Modifier.height(16.dp))
                        Text(nameState.value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(userEmail, color = BeaconColors.TextSecondaryDark, fontSize = 14.sp)
                    }
                }

                // 2. Account Group
                SettingsGroupCard(strings.identityPreferences) {
                // Build complete health summary
                val healthSummary = buildString {
                    if (ageState.value.isNotBlank()) {
                        append("${ageState.value} ${strings.yearsOld}")
                    }
                    if (heightState.value.isNotBlank() && weightState.value.isNotBlank()) {
                        if (isNotEmpty()) append(" | ")
                        append("${heightState.value}cm, ${weightState.value}kg")
                    }
                    if (isEmpty()) append(strings.notSet)
                }
                
                SettingsListItem(
                    icon = Icons.Default.Person,
                    title = strings.healthCalibration,
                    subtitle = healthSummary,
                    onClick = { showEditProfileDialogState.value = true },
                    showArrow = true
                )
                    SettingsListItem(
                        icon = Icons.Default.Language,
                        title = strings.languageTitle,
                        subtitle = LanguageManager.currentLanguage.value.label,
                        onClick = { showLanguageDialogState.value = true },
                        showArrow = true
                    )
                }

                // 3. System Group
                SettingsGroupCard(strings.system) {
                    SettingsListItem(
                        icon = Icons.Default.Feedback,
                        title = strings.feedbackTitle,
                        onClick = onNavigateToFeedback,
                        showArrow = true
                    )
                    SettingsListItem(
                        icon = Icons.Default.Share,
                        title = strings.referralTitle,
                        onClick = onNavigateToReferral,
                        showArrow = true
                    )
                    SettingsListItem(
                        icon = Icons.Default.ExitToApp,
                        title = strings.terminateSession,
                        titleColor = Color.Red,
                        onClick = {
                            scope.launch {
                                UserRepository.signOut()
                                onLogout()
                            }
                        }
                    )
                }
                
                Spacer(Modifier.height(40.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(strings.beaconVersion, color = BeaconColors.TextSecondaryDark, fontWeight = FontWeight.Black, style = MaterialTheme.typography.caption, letterSpacing = 2.sp)
                    Text(strings.neuralPlanActive, color = Color.Gray, fontSize = 10.sp)
                }
            }
        }
    }

    if (showEditProfileDialogState.value) {
        EditProfileDialog(
            initialName = nameState.value,
            initialGoal = goalState.value,
            initialAge = ageState.value,
            initialHeight = heightState.value,
            initialWeight = weightState.value,
            onDismiss = { showEditProfileDialogState.value = false },
            onSave = { name, goal, age, height, weight ->
                showEditProfileDialogState.value = false 
                scope.launch {
                    try {
                        UserRepository.updateProfile(mapOf(
                            "fullName" to name,
                            "goal" to goal,
                            "age" to age,
                            "height" to height,
                            "weight" to weight
                        ))
                        nameState.value = name
                        goalState.value = goal
                        ageState.value = age.toString()
                        heightState.value = height.toString()
                        weightState.value = weight.toString()
                        
                        // Sync with HomeState for immediate reflect
                        com.beacon.app.data.HomeState.fullName = name
                        
                        scaffoldState.snackbarHostState.showSnackbar(strings.profileRecalibrated)
                    } catch (e: Exception) {
                        scaffoldState.snackbarHostState.showSnackbar(strings.updateError)
                    }
                }
            }
        )
    }
    if (showLanguageDialogState.value) {
        LanguageSelectorDialog(onDismiss = { showLanguageDialogState.value = false })
    }
}

@Composable
fun SettingsGroupCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title.uppercase(),
            color = BeaconColors.SolarOrange,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            modifier = Modifier.padding(start = 8.dp)
        )
        Surface(
            color = BeaconColors.ObsidianGlass,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, BeaconColors.ObsidianBorder)
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                content()
            }
        }
    }
}

@Composable
fun SettingsListItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    titleColor: Color = Color.White,
    showArrow: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(Color.White.copy(0.05f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = BeaconColors.SolarOrange, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, color = titleColor, fontSize = 16.sp)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = BeaconColors.TextSecondaryDark)
            }
        }
        if (showArrow) {
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color.Gray)
        }
    }
}

@Composable
fun EditProfileDialog(
    initialName: String,
    initialGoal: String,
    initialAge: String,
    initialHeight: String,
    initialWeight: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, Int) -> Unit
) {
    val nameState = remember(initialName) { mutableStateOf(initialName) }
    val goalState = remember(initialGoal) { mutableStateOf(initialGoal) }
    val ageState = remember(initialAge) { mutableStateOf(initialAge) }
    val heightState = remember(initialHeight) { mutableStateOf(initialHeight) }
    val weightState = remember(initialWeight) { mutableStateOf(initialWeight) }

    val strings = LocalAppStrings.current
    val goals = listOf(strings.goalStayActive, strings.goalLoseWeight, strings.goalMonitorHealth, strings.goalFamilySafety)

    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = BeaconColors.ObsidianCard,
        shape = RoundedCornerShape(28.dp),
        title = {
            val strings = LocalAppStrings.current
            Column {
                Text(strings.profileVitals, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(strings.precisionCalibration, color = BeaconColors.SolarOrange, fontSize = 12.sp, style = MaterialTheme.typography.caption)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val strings = LocalAppStrings.current
                SettingsTextField(nameState.value, { nameState.value = it }, strings.fullName, KeyboardType.Text)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.yourActiveGoal, color = Color.White.copy(0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val firstHalf = goals.take(2)
                        val secondHalf = goals.drop(2)
                        
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            firstHalf.forEach { g ->
                                GoalChip(g, goalState.value == g) { goalState.value = g }
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            secondHalf.forEach { g ->
                                GoalChip(g, goalState.value == g) { goalState.value = g }
                            }
                        }
                    }
                }

                Divider(color = Color.White.copy(0.05f))
                
                Text(strings.healthMetrics, color = Color.White.copy(0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { SettingsTextField(ageState.value, { ageState.value = it }, strings.age, KeyboardType.Number) }
                    Box(Modifier.weight(1f)) { SettingsTextField(heightState.value, { heightState.value = it }, strings.heightCm, KeyboardType.Number) }
                    Box(Modifier.weight(1f)) { SettingsTextField(weightState.value, { weightState.value = it }, strings.weightKg, KeyboardType.Number) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val a = ageState.value.toIntOrNull()
                    val h = heightState.value.toIntOrNull()
                    val w = weightState.value.toIntOrNull()
                    if (a != null && h != null && w != null) {
                        onSave(nameState.value, goalState.value, a, h, w)
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(48.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = BeaconColors.SolarOrange, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = ButtonDefaults.elevation(0.dp)
            ) {
                val strings = LocalAppStrings.current
                Text(strings.saveCalibration, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) { 
                val strings = LocalAppStrings.current
                Text(strings.cancel.uppercase(), color = Color.White.copy(0.4f), fontSize = 12.sp) 
            }
        }
    )
}

@Composable
fun GoalChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = if (isSelected) BeaconColors.SolarOrange.copy(0.15f) else Color.White.copy(0.03f),
        shape = RoundedCornerShape(12.dp),
        border = if (isSelected) BorderStroke(1.dp, BeaconColors.SolarOrange) else null
    ) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            Text(
                label, 
                color = if (isSelected) BeaconColors.SolarOrange else Color.White.copy(0.7f), 
                fontSize = 12.sp, 
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SettingsTextField(value: String, onValueChange: (String) -> Unit, label: String, type: KeyboardType) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = BeaconColors.TextSecondaryDark) },
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth(),
        colors = TextFieldDefaults.outlinedTextFieldColors(
            textColor = Color.White,
            focusedBorderColor = BeaconColors.SolarOrange,
            unfocusedBorderColor = Color.White.copy(0.1f),
            cursorColor = BeaconColors.SolarOrange
        )
    )
}

@Composable
fun LanguageSelectorDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = BeaconColors.ObsidianCard,
        shape = RoundedCornerShape(28.dp),
        title = { 
            val strings = LocalAppStrings.current
            Text(strings.selectLanguage, color = Color.White, fontWeight = FontWeight.Bold) 
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.values().forEach { lang ->
                     Surface(
                         color = Color.White.copy(0.05f),
                         shape = RoundedCornerShape(12.dp),
                         modifier = Modifier.fillMaxWidth().clickable {
                             LanguageManager.setLanguage(lang)
                             onDismiss()
                         }
                     ) {
                         Row(
                             modifier = Modifier.padding(16.dp),
                             verticalAlignment = Alignment.CenterVertically
                         ) {
                             Text(lang.flag, fontSize = 24.sp)
                             Spacer(Modifier.width(16.dp))
                             Text(lang.label, color = Color.White, fontWeight = FontWeight.Bold)
                         }
                     }
                }
            }
        },
        buttons = {}
    )
}
