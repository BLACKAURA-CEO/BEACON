package com.beacon.app.ui.relatives

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import com.beacon.app.data.Invitation
import com.beacon.app.data.RelativeUser
import com.beacon.app.data.RelativesRepository
import com.beacon.app.data.UserProfile
import com.beacon.app.ui.theme.BeaconColors
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import com.beacon.app.data.UserRepository
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.beacon.app.ui.lang.LocalAppStrings

// Helper for relative time formatting
fun formatTimestamp(timestamp: Long): String {
    if (timestamp == 0L) return "Never"
    val now = Clock.System.now().toEpochMilliseconds()
    val diff = now - timestamp
    
    return when {
        diff < 60000L -> "Online Now"
        diff < 3600000L -> "${diff / 60000L}m ago"
        diff < 86400000L -> "${diff / 3600000L}h ago"
        else -> {
            val instant = Instant.fromEpochMilliseconds(timestamp)
            val dateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
            "${dateTime.dayOfMonth}/${dateTime.monthNumber}/${dateTime.year}"
        }
    }
}

fun formatSimpleDate(timestamp: Long?): String {
    if (timestamp == null || timestamp == 0L) return "Noma'lum"
    return try {
        val instant = Instant.fromEpochMilliseconds(timestamp)
        val dateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        "${dateTime.dayOfMonth.toString().padStart(2, '0')}/${dateTime.monthNumber.toString().padStart(2, '0')}/${dateTime.year}"
    } catch (e: Exception) {
        "..."
    }
}

@Composable
fun RelativesScreen(onBack: () -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showTelegramDialog by remember { mutableStateOf(false) }
    var telegramLinkType by remember { mutableStateOf("SELF") } // "SELF" or "GUARD"
    val scope = rememberCoroutineScope()
    
    val relatives by RelativesRepository.getRelatives().collectAsState(emptyList())
    val telegramContacts by RelativesRepository.getTelegramContacts().collectAsState(emptyList())
    val invites by RelativesRepository.getIncomingInvites().collectAsState(emptyList())
    val userId = Firebase.auth.currentUser?.uid ?: ""
    val scaffoldState = rememberScaffoldState()
    val uriHandler = LocalUriHandler.current
    var isGeneratingSelf by remember { mutableStateOf(false) }
    var isGeneratingGuard by remember { mutableStateOf(false) }
    var generatedLink by remember { mutableStateOf("") }

    // Emergency manual link generation logic
    fun openManualLink(type: String) {
        val user = Firebase.auth.currentUser
        val uid = user?.uid ?: ""
        // Use the DIRECT format (SELF_uid or GUARD_uid) which doesn't expire in the bot logic
        val link = "https://t.me/beacon_app_bot?start=${type}_$uid"
        
        try {
            uriHandler.openUri(link)
        } catch (e: Exception) {
            generatedLink = link
            telegramLinkType = type
            showTelegramDialog = true
        }
        
        isGeneratingSelf = false // Force stop loading
        isGeneratingGuard = false
    }

    // Real-time user profile for Telegram status
    val userProfile by UserRepository.getUserProfileFlow().collectAsState(initial = null)
    
    val linkedTgName = userProfile?.telegramFirstName ?: userProfile?.telegramUsername ?: ""
    val linkedTgUser = userProfile?.telegramUsername ?: ""
    val isTelegramLinked = (userProfile?.telegramChatId ?: 0L) != 0L
    val linkedDate = userProfile?.telegramLinkedAt ?: 0L

    LaunchedEffect(userProfile) {
        println("DEBUG_RELATIVES: UserProfile update: $userProfile")
        println("DEBUG_RELATIVES: isTelegramLinked=$isTelegramLinked, chatId=${userProfile?.telegramChatId}")
    }

    val strings = LocalAppStrings.current
    Scaffold(
        backgroundColor = BeaconColors.ObsidianDeep,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                TopAppBar(
                    title = { 
                        Column {
                            Text(strings.trustedNetwork, style = MaterialTheme.typography.button.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Black))
                            val uid = Firebase.auth.currentUser?.uid
                            Text("PULSE-ID: ${uid?.take(8)}...", fontSize = 10.sp, color = BeaconColors.SolarOrange)
                        }
                    },
                    backgroundColor = Color.Transparent,
                    contentColor = Color.White,
                    elevation = 0.dp
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                backgroundColor = BeaconColors.SolarOrange,
                content = { Icon(Icons.Default.Add, null, tint = Color.White) },
                shape = RoundedCornerShape(16.dp)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            com.beacon.app.ui.home.AmbientBackground()

            Column(Modifier.fillMaxSize()) {
                // Custom Tab Switcher
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TabPill(strings.guardians, selectedTab == 0) { selectedTab = 0 }
                    TabPill(strings.protected, selectedTab == 1) { selectedTab = 1 }
                    TabPill("${strings.requests} (${invites.size})", selectedTab == 2) { selectedTab = 2 }
                }

                Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    when (selectedTab) {
                        0 -> TrustedList(
                            list = relatives, 
                            isGeneratingSelf = isGeneratingSelf,
                            isGeneratingGuard = isGeneratingGuard,
                            telegramContacts = telegramContacts, 
                            onAddTelegram = { 
                                scope.launch {
                                    isGeneratingSelf = true
                                    try {
                                        // UI Level Timeout (8s) - UX First
                                        val code = kotlinx.coroutines.withTimeoutOrNull(8000) {
                                            RelativesRepository.generateMagicLinkCode("SELF")
                                        }
                                        
                                        if (code != null && code.isNotEmpty()) {
                                            val link = "https://t.me/beacon_app_bot?start=L_$code"
                                            try {
                                                uriHandler.openUri(link)
                                            } catch (e: Exception) {
                                                generatedLink = link
                                                telegramLinkType = "SELF"
                                                showTelegramDialog = true
                                            }
                                        } else {
                                            // Sluggish or failed - show manual dialog
                                            openManualLink("SELF")
                                            scaffoldState.snackbarHostState.showSnackbar("Network is slow. Using backup link.")
                                        }
                                    } finally {
                                        isGeneratingSelf = false
                                    }
                                }
                            },
                            onInviteGuardian = {
                                scope.launch {
                                    isGeneratingGuard = true
                                    try {
                                        val code = kotlinx.coroutines.withTimeoutOrNull(8000) {
                                            RelativesRepository.generateMagicLinkCode("GUARD")
                                        }
                                        
                                        if (code != null && code.isNotEmpty()) {
                                            val botLink = "https://t.me/beacon_app_bot?start=L_$code"
                                            val shareText = "🛡️ BEACON: Men sizni o'zimga Guardian (Himoyachi) sifatida taklif qilyapman. Iltimos, ushbu bot orqali tasdiqlang: $botLink"
                                            val telegramUrl = "https://t.me/share/url?url=${botLink}&text=${shareText}"
                                            try {
                                                uriHandler.openUri(telegramUrl)
                                            } catch (e: Exception) {
                                                generatedLink = botLink
                                                telegramLinkType = "GUARD"
                                                showTelegramDialog = true
                                            }
                                        } else {
                                            openManualLink("GUARD")
                                            scaffoldState.snackbarHostState.showSnackbar("Manual link generated.")
                                        }
                                    } finally {
                                        isGeneratingGuard = false
                                    }
                                }
                            },
                            linkedTgName = if (linkedTgName.isNotEmpty()) "$linkedTgName (@$linkedTgUser)" else if (isTelegramLinked) "Telegram User" else "",
                            linkedTgDate = linkedDate,
                            userProfile = userProfile,
                            isTelegramLinked = isTelegramLinked
                        )
                        1 -> ProtectedList()
                        2 -> RequestsList(invites)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddRelativeDialog(
            onDismiss = { showAddDialog = false },
            onSend = { email ->
                scope.launch {
                    try {
                        RelativesRepository.sendInvite(email)
                        showAddDialog = false
                        scaffoldState.snackbarHostState.showSnackbar("Signal sent to $email")
                    } catch (e: Exception) {
                        scaffoldState.snackbarHostState.showSnackbar("Error: ${e.message}")
                    }
                }
            }
        )
    }

    if (showTelegramDialog) {
        val botLink = generatedLink.ifEmpty { "https://t.me/beacon_app_bot?start=L_ERROR" }
        val title = if (telegramLinkType == "SELF") "Link Your Telegram" else "Invite Guardian"
        val description = if (telegramLinkType == "SELF") 
            "Tap the link below to connect your Telegram account. This allows you to receive guardian requests."
        else
            "Share this link with someone you trust. They will receive a request to become your Guardian."

        TelegramGuardianDialog(
            title = title,
            description = description,
            botLink = botLink,
            onDismiss = { showTelegramDialog = false }
        )
    }
}

@Composable
fun TabPill(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        color = if (isSelected) BeaconColors.SolarOrange.copy(0.15f) else BeaconColors.ObsidianGlass,
        shape = RoundedCornerShape(12.dp),
        border = if (isSelected) BorderStroke(1.dp, BeaconColors.SolarOrange) else BorderStroke(1.dp, BeaconColors.ObsidianBorder)
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) BeaconColors.SolarOrange else Color.White.copy(0.6f)
        )
    }
}

@Composable
fun TrustedList(
    list: List<RelativeUser>, 
    isGeneratingSelf: Boolean = false,
    isGeneratingGuard: Boolean = false,
    telegramContacts: List<RelativesRepository.TelegramContact>,
    onAddTelegram: () -> Unit,
    onInviteGuardian: () -> Unit,
    linkedTgName: String = "",
    linkedTgDate: Long = 0L,
    userProfile: UserProfile? = null,
    isTelegramLinked: Boolean = false
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
        // Link My Telegram - For user to connect their own Telegram
        item {
            val isGenerating = isGeneratingSelf
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !isGenerating) { onAddTelegram() },
                    color = Color(0xFF229ED9).copy(if (isGenerating) 0.05f else 0.1f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0xFF229ED9).copy(0.3f))
                ) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(if (isGenerating) Color.Gray else Color(0xFF229ED9), CircleShape), contentAlignment = Alignment.Center) {
                            if (isGenerating) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                val icon = if (isTelegramLinked) Icons.Default.Check else Icons.Default.Person
                                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        val strings = LocalAppStrings.current
                        Column {
                            val status = if (isTelegramLinked) strings.telegramConnected else strings.linkMyTelegram
                            Text(status, color = if (isGenerating) Color.Gray else Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            
                            if (isTelegramLinked) {
                                Text("Linked: ${formatSimpleDate(linkedTgDate)}", color = Color(0xFF229ED9), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            
                            val subtitle = if (isGenerating) "Generating Magic Link..." else {
                                if (isTelegramLinked) {
                                    if (linkedTgName.isNotEmpty()) "Account: $linkedTgName" else "Account: Connected"
                                } else {
                                    strings.linkTelegramDescription
                                }
                            }
                            Text(subtitle, color = Color(0xFF229ED9).copy(0.7f), fontSize = 11.sp)
                        }
                    }
                }
                
                if (isTelegramLinked) {
                    val appActivity = if (userProfile?.appLastActive != null) " • App: ${formatTimestamp(userProfile?.appLastActive!!)}" else ""
                    val tgActivity = if (userProfile?.telegramLastActive != null) " • TG: ${formatTimestamp(userProfile?.telegramLastActive!!)}" else ""
                    
                    Text(
                        "✅ Activity:$appActivity$tgActivity",
                        color = BeaconColors.SuccessGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }

        // Invite Guardian - For sending guardian requests to others
        item {
            val isGenerating = isGeneratingGuard
            Surface(
                modifier = Modifier.fillMaxWidth().clickable(enabled = !isGenerating) { onInviteGuardian() },
                color = BeaconColors.SolarOrange.copy(if (isGenerating) 0.05f else 0.1f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BeaconColors.SolarOrange.copy(0.3f))
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(if (isGenerating) Color.Gray else BeaconColors.SolarOrange, CircleShape), contentAlignment = Alignment.Center) {
                        if (isGenerating) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    val strings = LocalAppStrings.current
                    Column {
                        Text(strings.inviteGuardian, color = if (isGenerating) Color.Gray else Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        Text(if (isGenerating) "Please wait..." else strings.inviteGuardianDescription, color = BeaconColors.SolarOrange, fontSize = 11.sp)
                    }
                }
            }
        }

        if (list.isNotEmpty()) {
             item { Text("BEACON USERS", color = BeaconColors.SolarOrange, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp) }
        }
        items(list) { user ->
            val subtitle = buildString {
                if (user.telegramUsername != null && user.telegramUsername.isNotEmpty()) {
                    append("@${user.telegramUsername}")
                    if (user.telegramLinkedAt != null) {
                        append(" • Linked: ${formatTimestamp(user.telegramLinkedAt)}")
                    }
                } else {
                    append("Native Guardian")
                }
            }
            val activity = if (user.telegramLastActive != null) formatTimestamp(user.telegramLastActive) else "Syncing Active"
            
            GlassRelativeCard(
                title = user.telegramFirstName ?: user.email, 
                subtitle = subtitle, 
                icon = Icons.Default.Person, 
                iconColor = BeaconColors.AuroraGold,
                activityStatus = activity
            )
        }

        if (telegramContacts.isNotEmpty()) {
             item { Text("TELEGRAM CONTACTS", color = Color(0xFF229ED9), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp) }
        }
        items(telegramContacts) { contact ->
            val displayName = if (contact.firstName.isNotEmpty() || contact.lastName.isNotEmpty()) "${contact.firstName} ${contact.lastName}".trim() else "Guardian"
            val subtitle = buildString {
                if (contact.username.isNotEmpty()) append("@${contact.username}") else append("Telegram Contact")
                if (contact.linkedAt != null) append(" • Linked: ${formatSimpleDate(contact.linkedAt)}")
            }
            
            val tgActivity = if (contact.lastActive != null) "TG: ${formatTimestamp(contact.lastActive!!)}" else "TG: Offline"
            val appActivity = if (contact.appLastActive != null) "App: ${formatTimestamp(contact.appLastActive!!)}" else "App: Syncing..."
            
            GlassRelativeCard(
                title = displayName, 
                subtitle = subtitle, 
                icon = Icons.Default.Share, 
                iconColor = Color(0xFF229ED9),
                activityStatus = "$tgActivity • $appActivity"
            )
        }

        if (list.isEmpty() && telegramContacts.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val strings = LocalAppStrings.current
                    Icon(Icons.Default.Warning, null, tint = Color.White.copy(0.1f), modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(strings.noTrustedSignals, color = Color.Gray, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun GlassRelativeCard(title: String, subtitle: String, icon: ImageVector, iconColor: Color, activityStatus: String = "Syncing Active") {
    Surface(
        color = BeaconColors.ObsidianGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, BeaconColors.ObsidianBorder)
    ) {
        Row(
            modifier = Modifier.padding(20.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(48.dp).background(iconColor.copy(0.1f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconColor)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                Text(subtitle, color = BeaconColors.TextSecondaryDark, fontSize = 12.sp)
                Text(activityStatus, color = if (activityStatus.contains("Now")) BeaconColors.SuccessGreen else BeaconColors.SolarOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ProtectedList() {
    val protectedPeople by RelativesRepository.getProtectedPeople().collectAsState(emptyList())

    Column(Modifier.fillMaxSize()) {
        // WOW: Live Monitoring Hub Header
        Surface(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            color = BeaconColors.ObsidianGlass,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, BeaconColors.NeonCyan.copy(0.2f))
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(BeaconColors.SuccessGreen, CircleShape))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("LIVE MONITORING HUB", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.sp)
                    Text("Auto-synced with Telegram Bot", color = BeaconColors.TextSecondaryDark, fontSize = 10.sp)
                }
            }
        }

        if (protectedPeople.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("You are not monitoring anyone yet.", color = Color.Gray)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(protectedPeople) { person ->
                    ProtectedUserGlassCard(person)
                }
            }
        }
    }
}

@Composable
fun ProtectedUserGlassCard(person: RelativesRepository.ProtectedPerson) {
    var healthStats by remember { mutableStateOf(person.steps to person.calories) }
    LaunchedEffect(person.uid) { healthStats = RelativesRepository.getHealthStatsForUser(person.uid) }

    Surface(
        color = BeaconColors.ObsidianGlass,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, BeaconColors.ObsidianBorder)
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(Color.White.copy(0.05f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, null, tint = BeaconColors.AuroraGold, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val displayName = person.telegramFirstName?.takeIf { it.isNotEmpty() } ?: person.fullName.takeIf { it.isNotEmpty() } ?: person.email
                    Text(displayName, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                    if (!person.telegramUsername.isNullOrEmpty()) {
                        Text("@${person.telegramUsername}", color = Color(0xFF229ED9), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Text(person.email, color = Color.Gray, fontSize = 12.sp)
                    }
                }
                
                // WOW: Live Pulsing Status Badge
                val infiniteTransition = rememberInfiniteTransition()
                val pulseScale by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.2f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1200, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    )
                )

                Surface(
                    color = BeaconColors.SuccessGreen.copy(0.1f * pulseScale),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, BeaconColors.SuccessGreen.copy(0.3f))
                ) {
                    Text(
                        "LIVE", 
                        Modifier.padding(horizontal = 8.dp, vertical = 4.dp), 
                        color = BeaconColors.SuccessGreen, 
                        fontSize = 10.sp, 
                        fontWeight = FontWeight.Black
                    )
                }
            }
            
            Spacer(Modifier.height(16.dp))

            // Activity Row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("TELEGRAM ACTIVE", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    val tgActive = if (person.telegramLastActive != null) formatTimestamp(person.telegramLastActive) else "Waiting..."
                    Text(tgActive, color = if (tgActive.contains("Now")) BeaconColors.SuccessGreen else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Column(Modifier.weight(1f)) {
                    Text("BEACON ACTIVE", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    val beaconTime = if (person.lastSignalTimestamp > 0) formatTimestamp(person.lastSignalTimestamp) else "Never"
                    Text(beaconTime, color = if (beaconTime.contains("Now")) BeaconColors.SuccessGreen else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(Modifier.height(20.dp))
            
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricWidget("STEPS", "${healthStats.first}", healthStats.first / 10000f, BeaconColors.SolarOrange)
                MetricWidget("CALORIES", "${healthStats.second}", healthStats.second / 2500f, BeaconColors.SuccessGreen)
            }
        }
    }
}

@Composable
fun RowScope.MetricWidget(label: String, value: String, progress: Float, color: Color) {
    Surface(modifier = Modifier.weight(1f), color = Color.White.copy(0.03f), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(label, color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = progress.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = color,
                backgroundColor = Color.White.copy(0.1f)
            )
        }
    }
}

@Composable
fun RequestsList(list: List<Invitation>) {
    val scope = rememberCoroutineScope()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items(list) { invite ->
            Surface(color = BeaconColors.ObsidianGlass, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, BeaconColors.ObsidianBorder)) {
                Row(modifier = Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(invite.fromEmail, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Wants to sync signals", color = BeaconColors.TextSecondaryDark, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { scope.launch { RelativesRepository.acceptInvite(invite.id, invite.fromUid, invite.fromEmail) } },
                        colors = ButtonDefaults.buttonColors(backgroundColor = BeaconColors.SuccessGreen, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("ACCEPT", fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectTelegramDialog(onDismiss: () -> Unit) {
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val userId = Firebase.auth.currentUser?.uid ?: "error"
    val botLink = "https://t.me/beacon_app_bot?start=$userId" 

    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = BeaconColors.ObsidianCard,
        shape = RoundedCornerShape(28.dp),
        title = {
             Column {
                 Text(strings.telegramGuardian, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                 Spacer(Modifier.height(8.dp))
                 Text(strings.inviteBotDescription, color = BeaconColors.TextSecondaryDark, fontSize = 14.sp)
             }
        },
        text = {
            Surface(color = Color.White.copy(0.05f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                 Text(botLink, color = BeaconColors.SolarOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(16.dp))
            }
        },
        buttons = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { clipboardManager.setText(AnnotatedString(botLink)) },
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF229ED9), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(16.dp)
                ) { Text(strings.copyBotLink, fontWeight = FontWeight.Black) }
                
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(strings.close, color = Color.Gray) }
            }
        }
    )
}

@Composable
fun TelegramGuardianDialog(
    title: String,
    description: String,
    botLink: String,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val clipboardManager = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = BeaconColors.ObsidianCard,
        shape = RoundedCornerShape(28.dp),
        title = {
             Column {
                 Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                 Spacer(Modifier.height(8.dp))
                 Text(description, color = BeaconColors.TextSecondaryDark, fontSize = 14.sp)
             }
        },
        text = {
            Surface(color = Color.White.copy(0.05f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                 Text(botLink, color = BeaconColors.SolarOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(16.dp))
            }
        },
        buttons = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { clipboardManager.setText(AnnotatedString(botLink)) },
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF229ED9), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(16.dp)
                ) { Text(strings.copyBotLink, fontWeight = FontWeight.Black) }
                
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(strings.close, color = Color.Gray) }
            }
        }
    )
}


@Composable
fun AddRelativeDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    val strings = LocalAppStrings.current
    var email by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        backgroundColor = BeaconColors.ObsidianCard,
        shape = RoundedCornerShape(28.dp),
        title = { Text(strings.linkNativeSignal, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(strings.guardianEmail, color = BeaconColors.TextSecondaryLight) },
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.outlinedTextFieldColors(
                    textColor = Color.White, focusedBorderColor = BeaconColors.SolarOrange, unfocusedBorderColor = Color.White.copy(0.1f)
                )
            )
        },
        confirmButton = {
            Button(
                onClick = { if (email.isNotBlank()) onSend(email) },
                colors = ButtonDefaults.buttonColors(backgroundColor = BeaconColors.SolarOrange, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp)
            ) { Text(strings.sendSignal, fontWeight = FontWeight.Black) }
        }
    )
}
