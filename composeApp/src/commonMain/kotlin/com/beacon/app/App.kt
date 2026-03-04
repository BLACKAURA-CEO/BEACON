package com.beacon.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.beacon.app.auth.AuthScreen
import com.beacon.app.ui.home.HomeScreen
import com.beacon.app.ui.onboarding.OnboardingScreen
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.launch
import com.beacon.app.data.UserRepository
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import beacon.composeapp.generated.resources.Res
import beacon.composeapp.generated.resources.brand_logo

import com.beacon.app.ui.theme.BeaconTheme
import com.beacon.app.ui.theme.BeaconColors
import com.beacon.app.ui.lang.LanguageManager
import com.beacon.app.ui.lang.LocalAppStrings
import com.beacon.app.ui.lang.AppLanguage
import com.beacon.app.ui.lang.enStrings
import com.beacon.app.ui.lang.uzStrings
import com.beacon.app.ui.lang.ruStrings
import com.beacon.app.ui.lang.zhStrings
import com.beacon.app.ui.lang.arStrings
import com.beacon.app.ui.lang.esStrings
import com.beacon.app.ui.lang.trStrings

import com.beacon.app.ui.settings.SettingsScreen

enum class AppScreen { Loading, Auth, Onboarding, Home, Relatives, Settings, News, Feedback, Subscription, Referral, CalorieScan }

@Composable
@Preview
fun App() {
    val languageFlowState = LanguageManager.currentLanguage.collectAsState(AppLanguage.English)
    val strings = when(languageFlowState.value) {
        AppLanguage.English -> enStrings
        AppLanguage.Uzbek -> uzStrings
        AppLanguage.Russian -> ruStrings
        AppLanguage.Chinese -> zhStrings
        AppLanguage.Arabic -> arStrings
        AppLanguage.Spanish -> esStrings
        AppLanguage.Turkish -> trStrings
    }
    
    val layoutDirection = if (languageFlowState.value.isRtl) {
        androidx.compose.ui.unit.LayoutDirection.Rtl
    } else {
        androidx.compose.ui.unit.LayoutDirection.Ltr
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        androidx.compose.ui.platform.LocalLayoutDirection provides layoutDirection
    ) {
        BeaconTheme {
        val profileDataState = remember { mutableStateOf<Map<String, Any>>(emptyMap()) }
        val navState = remember { mutableStateOf<AppScreen>(AppScreen.Loading) }
        val scope = rememberCoroutineScope()

        // Initial Auth Check & Global Sync
        LaunchedEffect(Unit) {
            val user = Firebase.auth.currentUser
            println("App DEBUG: Initial auth check. User: ${user?.uid}")
            if (user == null) {
                navState.value = AppScreen.Auth
            } else {
                // WOW: Multi-layered check for maximum reliability
                val locallyCompleted = UserRepository.isOnboardingCompletedLocally()
                if (locallyCompleted) {
                    println("App DEBUG: Onboarding completed locally. Routing to Home.")
                    navState.value = AppScreen.Home
                    // Background refresh to stay in sync
                    launch {
                        UserRepository.getUserProfile()
                    }
                } else {
                    println("App DEBUG: Local check failed. Fetching profile...")
                    // Set timeout to prevent infinite loading
                    launch {
                        kotlinx.coroutines.delay(3000) // 3 second timeout
                        if (navState.value == AppScreen.Loading) {
                            println("App DEBUG: Timeout reached. Navigating to Onboarding.")
                            navState.value = AppScreen.Onboarding
                        }
                    }
                    UserRepository.getUserProfile()
                }
            }
            
            // Collect the flow manually for maximum KMP stability
            UserRepository.userProfileState.collect { 
                profileDataState.value = it 
            }
        }

        // Reactive Navigation based on Profile State
        LaunchedEffect(profileDataState.value) {
            val user = Firebase.auth.currentUser
            if (user != null && profileDataState.value.isNotEmpty()) {
                val isCompleted = profileDataState.value["onboardingCompleted"] == true
                println("App DEBUG: Profile update detected. IsCompleted: $isCompleted")
                if (isCompleted) {
                    navState.value = AppScreen.Home
                } else {
                    navState.value = AppScreen.Onboarding
                }
            }
        }

        val showBottomBar = navState.value !in listOf(AppScreen.Loading, AppScreen.Auth, AppScreen.Onboarding)

        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    com.beacon.app.ui.components.GlassBottomBar(
                        currentScreen = navState.value,
                        onNavigate = { screen -> navState.value = screen }
                    )
                }
            },
            backgroundColor = BeaconColors.ObsidianDeep
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (navState.value) {
                    AppScreen.Loading -> {
                        Box(Modifier.fillMaxSize().background(BeaconColors.ObsidianDeep), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    painter = painterResource(Res.drawable.brand_logo),
                                    contentDescription = "Beacon Logo",
                                    modifier = Modifier.size(120.dp)
                                )
                                Spacer(Modifier.height(32.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(32.dp),
                                    color = BeaconColors.SolarOrange,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    }
                    AppScreen.Auth -> {
                        AuthScreen(onLoginSuccess = {
                             scope.launch {
                                 val user = Firebase.auth.currentUser
                                 if (user != null) {
                                     println("App DEBUG: Login success. Fetching profile for ${user.uid}")
                                     val profile = UserRepository.getUserProfile()
                                     val isCompleted = profile?.get("onboardingCompleted") == true
                                     if (isCompleted) {
                                         println("App DEBUG: Profile complete. Saving local status.")
                                         UserRepository.setOnboardingCompletedLocally(true)
                                         navState.value = AppScreen.Home
                                     } else {
                                         navState.value = AppScreen.Onboarding
                                     }
                                 }
                             }
                        })
                    }
                    AppScreen.Onboarding -> OnboardingScreen(scope = scope, onFinished = { navState.value = AppScreen.Home })
                    AppScreen.Home -> HomeScreen(
                        onNavigateToRelatives = { navState.value = AppScreen.Relatives },
                        onNavigateToSettings = { navState.value = AppScreen.Settings },
                        onNavigateToNews = { navState.value = AppScreen.News },
                        onNavigateToAI = { navState.value = AppScreen.CalorieScan }
                    )
                    AppScreen.Relatives -> {
                        com.beacon.app.ui.relatives.RelativesScreen(onBack = { navState.value = AppScreen.Home })
                    }
                    AppScreen.Settings -> {
                        SettingsScreen(
                            onBack = { navState.value = AppScreen.Home },
                            onLogout = {
                                scope.launch {
                                    UserRepository.signOut()
                                    navState.value = AppScreen.Auth
                                }
                            },
                            onNavigateToFeedback = { navState.value = AppScreen.Feedback },
                            onNavigateToSubscription = { navState.value = AppScreen.Subscription },
                            onNavigateToReferral = { navState.value = AppScreen.Referral }
                        )
                    }
                    AppScreen.News -> {
                        com.beacon.app.ui.more.NewsScreen(onBack = { navState.value = AppScreen.Home })
                    }
                    AppScreen.Feedback -> {
                        com.beacon.app.ui.more.FeedbackScreen(onBack = { navState.value = AppScreen.Settings })
                    }
                    AppScreen.Subscription -> {
                        com.beacon.app.ui.more.SubscriptionScreen(onBack = { navState.value = AppScreen.Settings })
                    }
                    AppScreen.Referral -> {
                        com.beacon.app.ui.more.ReferralScreen(onBack = { navState.value = AppScreen.Settings })
                    }
                    AppScreen.CalorieScan -> {
                        com.beacon.app.ui.calorie.CalorieScanScreen(onBack = { navState.value = AppScreen.Home })
                    }
                }
            }
        }
    }
    }
}
