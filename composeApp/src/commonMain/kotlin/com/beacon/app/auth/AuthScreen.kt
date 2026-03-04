package com.beacon.app.auth

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beacon.app.ui.theme.BeaconColors
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import beacon.composeapp.generated.resources.Res
import beacon.composeapp.generated.resources.brand_logo
import com.beacon.app.ui.lang.LocalAppStrings

@Composable
fun AuthScreen(onLoginSuccess: () -> Unit) {
    val strings = LocalAppStrings.current
    var isLoginMode by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }

    // Animations
    val infiniteTransition = rememberInfiniteTransition()
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BeaconColors.ObsidianDeep)
            .statusBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        // Decorative Orbs
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BeaconColors.SolarOrange.copy(0.1f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(w * 0.9f, h * 0.1f),
                    radius = 400f
                ),
                radius = 400f * pulseScale,
                center = androidx.compose.ui.geometry.Offset(w * 0.9f, h * 0.1f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BeaconColors.NeonIndigo.copy(0.08f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.9f),
                    radius = 500f
                ),
                radius = 500f,
                center = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.9f)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(0.85f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(60.dp))
            // Header Section
            Image(
                painter = painterResource(Res.drawable.brand_logo),
                contentDescription = null,
                modifier = Modifier.size(120.dp).scale(pulseScale).clip(CircleShape)
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = strings.appName,
                style = MaterialTheme.typography.h3.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    shadow = Shadow(
                        color = BeaconColors.SolarOrange.copy(0.5f),
                        offset = Offset(0f, 4f),
                        blurRadius = 12f
                    )
                )
            )
            
            Text(
                text = strings.yourSafetySignal,
                style = MaterialTheme.typography.caption.copy(
                    color = BeaconColors.SolarOrange.copy(0.7f),
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
                )
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Auth Card
            Surface(
                color = BeaconColors.ObsidianGlass,
                shape = RoundedCornerShape(28.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BeaconColors.ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = if (isLoginMode) strings.login else strings.register,
                        style = MaterialTheme.typography.h5,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    GlassTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = strings.emailAddress,
                        icon = Icons.Filled.Email
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    GlassTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = strings.password,
                        icon = Icons.Filled.Lock,
                        isPassword = true,
                        passwordVisible = passwordVisible,
                        onPasswordVisibilityToggle = { passwordVisible = !passwordVisible }
                    )

                    AnimatedVisibility(visible = !isLoginMode) {
                        Column {
                            Spacer(modifier = Modifier.height(16.dp))
                            GlassTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = strings.confirmPassword,
                                icon = Icons.Filled.Lock,
                                isPassword = true
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = errorMessage!!,
                            color = Color(0xFFFF5252),
                            style = MaterialTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    // Main Action Button
                    Button(
                        onClick = {
                             scope.launch {
                                 isLoading = true
                                 errorMessage = null
                                 try {
                                     if (!isLoginMode && password != confirmPassword) {
                                          errorMessage = strings.passwordsDoNotMatch
                                          return@launch
                                     }
                                     if (isLoginMode) auth.signInWithEmailAndPassword(email, password)
                                     else auth.createUserWithEmailAndPassword(email, password)
                                     onLoginSuccess()
                                 } catch (e: Exception) {
                                     errorMessage = e.message ?: strings.authenticationFailed
                                 } finally {
                                     isLoading = false
                                 }
                             }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = BeaconColors.SolarOrange,
                            contentColor = Color.White
                        ),
                        enabled = !isLoading
                    ) {
                        if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        else Text(if (isLoginMode) strings.signIn else strings.signUp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Footer Switch
            Text(
                text = if (isLoginMode) strings.noAccountJoinNow else strings.alreadyMemberSignIn,
                color = Color.White.copy(0.6f),
                style = MaterialTheme.typography.body2,
                modifier = Modifier.clickable { 
                    isLoginMode = !isLoginMode
                    errorMessage = null 
                }
            )
        }
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordVisibilityToggle: (() -> Unit)? = null
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = BeaconColors.TextSecondaryDark) },
        leadingIcon = { Icon(icon, null, tint = BeaconColors.SolarOrange) },
        trailingIcon = if (isPassword && onPasswordVisibilityToggle != null) {
            {
                IconButton(onClick = onPasswordVisibilityToggle) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = BeaconColors.TextSecondaryDark
                    )
                }
            }
        } else null,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        singleLine = true,
        colors = TextFieldDefaults.textFieldColors(
            backgroundColor = Color.White.copy(0.05f),
            cursorColor = BeaconColors.SolarOrange,
            textColor = Color.White,
            focusedIndicatorColor = BeaconColors.SolarOrange,
            unfocusedIndicatorColor = Color.Transparent,
            focusedLabelColor = BeaconColors.SolarOrange,
            unfocusedLabelColor = BeaconColors.TextSecondaryLight
        ),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
    )
}
