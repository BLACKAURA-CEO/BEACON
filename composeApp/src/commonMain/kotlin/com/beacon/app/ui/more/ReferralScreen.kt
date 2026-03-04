package com.beacon.app.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.ui.theme.BeaconColors
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun ReferralScreen(onBack: () -> Unit) {
    val uid = Firebase.auth.currentUser?.uid ?: "user123"
    // Mock Dynamic Link
    val referralLink = "https://beacon.app/ref/$uid"
    
    val strings = LocalAppStrings.current
    Scaffold(
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                TopAppBar(
                    title = { Text(strings.inviteFriends, style = MaterialTheme.typography.button.copy(letterSpacing = 2.sp)) },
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
            modifier = Modifier.padding(padding).padding(24.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Share, null, tint = BeaconColors.AuroraGold, modifier = Modifier.size(80.dp))
            Spacer(Modifier.height(24.dp))
            Text(strings.shareSafety, style = MaterialTheme.typography.h5, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(12.dp))
            Text(
                strings.referralDesc,
                textAlign = TextAlign.Center,
                color = BeaconColors.TextSecondaryLight
            )
            
            Spacer(Modifier.height(48.dp))
            
            Card(
                shape = RoundedCornerShape(12.dp),
                backgroundColor = BeaconColors.ObsidianCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        referralLink,
                        color = BeaconColors.TextSecondaryLight,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { /* Copy to clipboard logic */ }) {
                        Icon(Icons.Default.ContentCopy, null, tint = BeaconColors.TextSecondaryLight)
                    }
                }
            }
            
            Spacer(Modifier.height(24.dp))
            
            Button(
                onClick = { /* Share intent */ },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = BeaconColors.SolarOrange)
            ) {
                Text(strings.shareLink, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
