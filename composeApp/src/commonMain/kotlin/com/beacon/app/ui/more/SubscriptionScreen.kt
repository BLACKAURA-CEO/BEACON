package com.beacon.app.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.ui.theme.BeaconColors
import kotlinx.coroutines.launch
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun SubscriptionScreen(onBack: () -> Unit) {
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()

    val strings = LocalAppStrings.current
    Scaffold(
        scaffoldState = scaffoldState,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                TopAppBar(
                    title = { Text(strings.goPremium, style = MaterialTheme.typography.button.copy(letterSpacing = 2.sp)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, strings.back, tint = Color.White)
                        }
                    },
                    backgroundColor = Color.Transparent,
                    contentColor = Color.White,
                    elevation = 0.dp
                )
            }
        },
        backgroundColor = BeaconColors.ObsidianDeep
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                strings.upgradeSafety,
                style = MaterialTheme.typography.h4,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                strings.subscriptionDescription,
                color = BeaconColors.TextSecondaryLight,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
            )

            // Pricing Cards
            PricingCard(
                title = strings.monthly,
                price = "$1",
                period = strings.perMonth,
                billingPeriod = "30 ${strings.days}",
                savings = null,
                features = listOf(strings.unlimitedRelatives, strings.priorityAlerts),
                isPopular = false,
                onSubscribe = { showMockSuccess(scope, scaffoldState) }
            )
            
            Spacer(Modifier.height(16.dp))
            
            PricingCard(
                title = "3 ${strings.months}",
                price = "$2.7",
                period = "",
                billingPeriod = "90 ${strings.days}",
                savings = "10%",
                features = listOf(strings.allMonthlyFeatures, "${strings.save} 10%"),
                isPopular = false,
                onSubscribe = { showMockSuccess(scope, scaffoldState) }
            )
            
            Spacer(Modifier.height(16.dp))
            
            PricingCard(
                title = "6 ${strings.months}",
                price = "$5",
                period = "",
                billingPeriod = "180 ${strings.days}",
                savings = "17%",
                features = listOf(strings.allMonthlyFeatures, "${strings.save} 17%"),
                isPopular = false,
                onSubscribe = { showMockSuccess(scope, scaffoldState) }
            )
            
            Spacer(Modifier.height(16.dp))
            
            PricingCard(
                title = strings.yearly,
                price = "$9",
                period = "",
                billingPeriod = "365 ${strings.days}",
                savings = "25%",
                features = listOf(strings.allMonthlyFeatures, "${strings.save} 25%", strings.prioritySupport),
                isPopular = true,
                onSubscribe = { showMockSuccess(scope, scaffoldState) }
            )
        }
    }
}

private fun showMockSuccess(scope: kotlinx.coroutines.CoroutineScope, scaffoldState: ScaffoldState) {
    scope.launch {
        scaffoldState.snackbarHostState.showSnackbar("Payment simulated successfully! (Mock)")
    }
}

@Composable
fun PricingCard(
    title: String,
    price: String,
    period: String,
    billingPeriod: String,
    savings: String?,
    features: List<String>,
    isPopular: Boolean,
    onSubscribe: () -> Unit
) {
    val borderColor = if (isPopular) BeaconColors.AuroraGold else BeaconColors.TextSecondaryDark.copy(0.3f)
    val borderWidth = if (isPopular) 2.dp else 1.dp
    
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(borderWidth, borderColor),
        backgroundColor = BeaconColors.ObsidianCard,
        modifier = Modifier.fillMaxWidth()
    ) {
        val strings = LocalAppStrings.current
        Column(Modifier.padding(24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPopular) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BeaconColors.AuroraGold.copy(0.15f),
                        border = BorderStroke(1.dp, BeaconColors.AuroraGold.copy(0.3f))
                    ) {
                        Text(
                            strings.mostPopular,
                            color = BeaconColors.AuroraGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                
                if (savings != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BeaconColors.SuccessGreen.copy(0.15f),
                        border = BorderStroke(1.dp, BeaconColors.SuccessGreen.copy(0.3f))
                    ) {
                        Text(
                            "${strings.save} $savings",
                            color = BeaconColors.SuccessGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            
            Spacer(Modifier.height(12.dp))
            
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(price, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                if (period.isNotEmpty()) {
                    Text(period, color = BeaconColors.TextSecondaryLight, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
            
            Text(
                billingPeriod,
                color = BeaconColors.TextSecondaryLight,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            
            Spacer(Modifier.height(20.dp))
            
            features.forEach { feature ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    Icon(Icons.Default.Check, null, tint = BeaconColors.SolarOrange, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(feature, color = BeaconColors.TextSecondaryLight, fontSize = 14.sp)
                }
            }
            
            Spacer(Modifier.height(24.dp))
            
            Button(
                onClick = onSubscribe,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = if (isPopular) BeaconColors.AuroraGold else BeaconColors.SolarOrange.copy(0.8f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(strings.choosePlan, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
