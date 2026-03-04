package com.beacon.app.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.data.ContentRepository
import com.beacon.app.ui.theme.BeaconColors
import kotlinx.coroutines.launch
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun FeedbackScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rating by remember { mutableStateOf(0) }
    var comment by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    val scaffoldState = rememberScaffoldState()

    val strings = LocalAppStrings.current
    Scaffold(
        scaffoldState = scaffoldState,
        topBar = {
            Box(Modifier.statusBarsPadding()) {
                TopAppBar(
                    title = { Text(strings.feedbackScreenTitle, style = MaterialTheme.typography.button.copy(letterSpacing = 2.sp)) },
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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(strings.howAreWeDoing, style = MaterialTheme.typography.h5, color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))
            
            // Star Rating
            Row(horizontalArrangement = Arrangement.Center) {
                for (i in 1..5) {
                    Icon(
                        imageVector = if (i <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = null,
                        tint = Color(0xFFFFD700),
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { rating = i }
                            .padding(4.dp)
                    )
                }
            }
            
            Spacer(Modifier.height(32.dp))
            
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text(strings.yourCommentsOptional, color = BeaconColors.TextSecondaryLight) },
                modifier = Modifier.fillMaxWidth().height(150.dp),
                enabled = !isSubmitting,
                colors = TextFieldDefaults.outlinedTextFieldColors(
                    textColor = Color.White,
                    backgroundColor = BeaconColors.ObsidianCard,
                    cursorColor = BeaconColors.SolarOrange,
                    focusedBorderColor = BeaconColors.SolarOrange,
                    unfocusedBorderColor = BeaconColors.TextSecondaryDark
                )
            )
            
            Spacer(Modifier.height(24.dp))
            
            Button(
                onClick = {
                    scope.launch {
                        isSubmitting = true
                        try {
                            ContentRepository.submitFeedback(rating, comment)
                            scaffoldState.snackbarHostState.showSnackbar(strings.thankYouFeedback)
                            onBack() 
                        } catch (e: Exception) {
                            scaffoldState.snackbarHostState.showSnackbar("Error: ${e.message}")
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                enabled = rating > 0 && !isSubmitting,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = BeaconColors.SolarOrange, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Text(strings.submitFeedback, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
