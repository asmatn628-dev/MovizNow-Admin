package com.moviznow.admin.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.viewmodel.WhatsAppAuthStep
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    isLoggingIn: Boolean,
    authError: String?,
    authInfoMessage: String?,
    whatsappStep: WhatsAppAuthStep,
    whatsappLookup: WhatsAppLookupResult?,
    supportNumber: String,
    onSignInEmail: (String, String) -> Unit,
    onSignInGoogleIdToken: (String) -> Unit,
    onSignInGoogleOAuth: (Activity) -> Unit,
    onReportAuthError: (String) -> Unit,
    onLookupWhatsApp: (String) -> Unit,
    onSignInWhatsAppPassword: (String) -> Unit,
    onSetWhatsAppInitialPassword: (String, String, String?) -> Unit,
    onSendWhatsAppOtp: () -> Unit,
    onVerifyOtpAndSetPassword: (String, String) -> Unit,
    onSendPasswordReset: () -> Unit,
    onResetWhatsAppFlow: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var authTab by remember { mutableIntStateOf(0) } // 0 = WhatsApp, 1 = Email

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var phoneInput by remember { mutableStateOf("") }
    var waPassword by remember { mutableStateOf("") }
    var waConfirmPassword by remember { mutableStateOf("") }
    var waDisplayName by remember(whatsappLookup) { mutableStateOf(whatsappLookup?.displayName.orEmpty()) }
    var waOptionalEmail by remember { mutableStateOf("") }
    var waOtpCode by remember { mutableStateOf("") }
    var showWaPassword by remember { mutableStateOf(false) }
    var showWaConfirmPassword by remember { mutableStateOf(false) }

    BackHandler(enabled = authTab == 0 && whatsappStep != WhatsAppAuthStep.PHONE_INPUT) {
        waPassword = ""
        waConfirmPassword = ""
        waOtpCode = ""
        onResetWhatsAppFlow()
    }

    val fieldShape = RoundedCornerShape(14.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MovizColors.Emerald,
        unfocusedBorderColor = MovizColors.BorderMuted,
        focusedContainerColor = MovizColors.BgPrimary.copy(alpha = 0.55f),
        unfocusedContainerColor = MovizColors.BgPrimary.copy(alpha = 0.35f),
        focusedLabelColor = MovizColors.Emerald,
        unfocusedLabelColor = MovizColors.TextSecondary,
        focusedLeadingIconColor = MovizColors.Emerald,
        unfocusedLeadingIconColor = MovizColors.TextMuted,
        focusedTextColor = MovizColors.TextPrimary,
        unfocusedTextColor = MovizColors.TextPrimary,
        cursorColor = MovizColors.Emerald
    )

    fun launchGoogleSignIn() {
        focusManager.clearFocus()
        val activity = context as? Activity
        if (activity == null) {
            onReportAuthError("Activity unavailable for Google Sign-In.")
            return
        }
        scope.launch {
            try {
                val credentialManager = CredentialManager.create(activity)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(BuildConfig.GOOGLE_OAUTH_CLIENT_ID)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val result = credentialManager.getCredential(activity, request)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    onSignInGoogleIdToken(googleCred.idToken)
                } else {
                    onSignInGoogleOAuth(activity)
                }
            } catch (_: GetCredentialCancellationException) {
                // User dismissed account picker
            } catch (_: Exception) {
                // Fallback seamlessly to Firebase Google OAuth provider flow
                onSignInGoogleOAuth(activity)
            }
        }
    }

    fun openWhatsAppSupport() {
        val digits = supportNumber.filter { it.isDigit() }
        if (digits.isBlank()) return
        val clean = if (digits.startsWith("92")) digits else "92${digits.removePrefix("0")}"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$clean")))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MovizColors.BgPrimary)
            .drawBehind {
                // Atmospheric emerald top glow & subtle sky bottom-right aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MovizColors.Emerald.copy(alpha = 0.22f),
                            MovizColors.Emerald.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.14f),
                        radius = size.maxDimension * 0.55f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.maxDimension * 0.55f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MovizColors.Sky.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.88f),
                        radius = size.maxDimension * 0.45f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.88f),
                    radius = size.maxDimension * 0.45f
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Brand Hero Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MovizColors.Emerald.copy(alpha = 0.26f),
                                        MovizColors.Sky.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        MovizColors.Emerald.copy(alpha = 0.55f),
                                        MovizColors.Sky.copy(alpha = 0.25f)
                                    )
                                ),
                                shape = RoundedCornerShape(22.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = "MovizNow Admin Emblem",
                            tint = MovizColors.Emerald,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MovizColors.Emerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MovizColors.Emerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "ADMIN CONSOLE",
                            color = MovizColors.Emerald,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MovizColors.TextPrimary)) {
                                append("MovizNow ")
                            }
                            withStyle(SpanStyle(color = MovizColors.Emerald)) {
                                append("Admin")
                            }
                        },
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "Sign in to manage catalog, orders & users",
                        color = MovizColors.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Main Auth Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MovizColors.BgSurface.copy(alpha = 0.94f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            MovizColors.BorderMuted.copy(alpha = 0.7f),
                            MovizColors.Border
                        )
                    )
                ),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Alert Banners (Animated)
                    AnimatedVisibility(
                        visible = !authError.isNullOrBlank(),
                        enter = fadeIn(tween(200)) + expandVertically(),
                        exit = fadeOut(tween(150)) + shrinkVertically()
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.Red.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = MovizColors.Red,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = authError.orEmpty(),
                                    color = MovizColors.Red,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !authInfoMessage.isNullOrBlank(),
                        enter = fadeIn(tween(200)) + expandVertically(),
                        exit = fadeOut(tween(150)) + shrinkVertically()
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.Emerald.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Info",
                                    tint = MovizColors.Emerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = authInfoMessage.orEmpty(),
                                    color = MovizColors.Emerald,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Primary Google Sign-In Button
                    OutlinedButton(
                        onClick = { launchGoogleSignIn() },
                        enabled = !isLoggingIn,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFE4E4E7)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFFAFAFA),
                            contentColor = Color(0xFF18181B),
                            disabledContainerColor = Color(0xFFE4E4E7),
                            disabledContentColor = Color(0xFF52525B)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoggingIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color(0xFF18181B),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Authenticating...",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        } else {
                            GoogleLogoBadge(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // Divider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = MovizColors.Border)
                        Text(
                            text = "OR SIGN IN WITH",
                            color = MovizColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = MovizColors.Border)
                    }

                    // Segmented Pill Method Switcher
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MovizColors.BgPrimary,
                        border = BorderStroke(1.dp, MovizColors.Border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AuthMethodSegment(
                                label = "WhatsApp",
                                icon = Icons.Default.Chat,
                                selected = authTab == 0,
                                onClick = { authTab = 0 },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_whatsapp")
                            )
                            AuthMethodSegment(
                                label = "Admin Email",
                                icon = Icons.Default.Email,
                                selected = authTab == 1,
                                onClick = { authTab = 1 },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_email")
                            )
                        }
                    }

                    // Animated Method Content
                    AnimatedContent(
                        targetState = authTab,
                        transitionSpec = {
                            fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                        },
                        label = "authTabTransition"
                    ) { currentTab ->
                        if (currentTab == 0) {
                            AnimatedContent(
                                targetState = whatsappStep,
                                transitionSpec = {
                                    fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                                },
                                label = "whatsappStepTransition"
                            ) { step ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    when (step) {
                                        WhatsAppAuthStep.PHONE_INPUT -> {
                                            OutlinedTextField(
                                                value = phoneInput,
                                                onValueChange = { phoneInput = it },
                                                label = { Text("WhatsApp Number") },
                                                placeholder = { Text("03xx xxxxxxx or +92...", color = MovizColors.TextMuted) },
                                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                                singleLine = true,
                                                shape = fieldShape,
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Phone,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        focusManager.clearFocus()
                                                        if (!isLoggingIn && phoneInput.isNotBlank()) {
                                                            onLookupWhatsApp(phoneInput)
                                                        }
                                                    }
                                                ),
                                                colors = fieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("phone_input")
                                            )

                                            PrimaryEmeraldButton(
                                                text = "Continue with WhatsApp",
                                                isLoading = isLoggingIn,
                                                enabled = !isLoggingIn && phoneInput.isNotBlank(),
                                                trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    onLookupWhatsApp(phoneInput)
                                                },
                                                modifier = Modifier.testTag("wa_continue_button")
                                            )
                                        }

                                        WhatsAppAuthStep.PASSWORD_LOGIN -> {
                                            VerifiedPhoneBanner(
                                                title = whatsappLookup?.displayName?.ifBlank { "Verified Admin" } ?: "Verified Admin",
                                                subtitle = "${whatsappLookup?.standardizedPhone.orEmpty()} • Admin Access",
                                                accentColor = MovizColors.Emerald,
                                                icon = Icons.Default.CheckCircle,
                                                onBack = {
                                                    waPassword = ""
                                                    onResetWhatsAppFlow()
                                                }
                                            )

                                            OutlinedTextField(
                                                value = waPassword,
                                                onValueChange = { waPassword = it },
                                                label = { Text("Account Password") },
                                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                                trailingIcon = {
                                                    IconButton(onClick = { showWaPassword = !showWaPassword }) {
                                                        Icon(
                                                            imageVector = if (showWaPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = if (showWaPassword) "Hide password" else "Show password",
                                                            tint = MovizColors.TextSecondary
                                                        )
                                                    }
                                                },
                                                singleLine = true,
                                                shape = fieldShape,
                                                visualTransformation = if (showWaPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Password,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        focusManager.clearFocus()
                                                        if (!isLoggingIn && waPassword.isNotBlank()) {
                                                            onSignInWhatsAppPassword(waPassword)
                                                        }
                                                    }
                                                ),
                                                colors = fieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wa_password_input")
                                            )

                                            PrimaryEmeraldButton(
                                                text = "Sign In",
                                                isLoading = isLoggingIn,
                                                enabled = !isLoggingIn && waPassword.isNotBlank(),
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    onSignInWhatsAppPassword(waPassword)
                                                },
                                                modifier = Modifier.testTag("wa_sign_in_button")
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (whatsappLookup?.isGoogleUser == true) {
                                                    TextButton(
                                                        onClick = {
                                                            focusManager.clearFocus()
                                                            onSendWhatsAppOtp()
                                                        },
                                                        enabled = !isLoggingIn
                                                    ) {
                                                        Text("Login via Email OTP", color = MovizColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            focusManager.clearFocus()
                                                            onSendPasswordReset()
                                                        },
                                                        enabled = !isLoggingIn
                                                    ) {
                                                        Text("Reset Password", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                                    }
                                                } else if (supportNumber.isNotBlank()) {
                                                    TextButton(onClick = { openWhatsAppSupport() }) {
                                                        Icon(
                                                            imageVector = Icons.Default.SupportAgent,
                                                            contentDescription = null,
                                                            tint = MovizColors.Amber,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Forgot? Contact Owner on WhatsApp", color = MovizColors.Amber, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }

                                        WhatsAppAuthStep.SET_INITIAL_PASSWORD -> {
                                            VerifiedPhoneBanner(
                                                title = "First-Time Password Setup",
                                                subtitle = "Create a password for ${whatsappLookup?.standardizedPhone.orEmpty()}",
                                                accentColor = MovizColors.Sky,
                                                icon = Icons.Default.Key,
                                                onBack = {
                                                    waPassword = ""
                                                    waConfirmPassword = ""
                                                    onResetWhatsAppFlow()
                                                }
                                            )

                                            OutlinedTextField(
                                                value = waDisplayName,
                                                onValueChange = { waDisplayName = it },
                                                label = { Text("Your Name") },
                                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                                singleLine = true,
                                                shape = fieldShape,
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                                colors = fieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wa_name_input")
                                            )

                                            if (whatsappLookup?.isGoogleUser == false) {
                                                OutlinedTextField(
                                                    value = waOptionalEmail,
                                                    onValueChange = { waOptionalEmail = it },
                                                    label = { Text("Recovery Email (Optional)") },
                                                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                                    singleLine = true,
                                                    shape = fieldShape,
                                                    keyboardOptions = KeyboardOptions(
                                                        keyboardType = KeyboardType.Email,
                                                        imeAction = ImeAction.Next
                                                    ),
                                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                                    colors = fieldColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("wa_optional_email_input")
                                                )
                                            }

                                            OutlinedTextField(
                                                value = waPassword,
                                                onValueChange = { waPassword = it },
                                                label = { Text("New Password (min 6 chars)") },
                                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                                trailingIcon = {
                                                    IconButton(onClick = { showWaPassword = !showWaPassword }) {
                                                        Icon(
                                                            imageVector = if (showWaPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = if (showWaPassword) "Hide password" else "Show password",
                                                            tint = MovizColors.TextSecondary
                                                        )
                                                    }
                                                },
                                                singleLine = true,
                                                shape = fieldShape,
                                                visualTransformation = if (showWaPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Password,
                                                    imeAction = ImeAction.Next
                                                ),
                                                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                                colors = fieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wa_new_password_input")
                                            )

                                            val passwordMismatch = waConfirmPassword.isNotEmpty() && waPassword != waConfirmPassword
                                            OutlinedTextField(
                                                value = waConfirmPassword,
                                                onValueChange = { waConfirmPassword = it },
                                                label = { Text("Confirm Password") },
                                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                                trailingIcon = {
                                                    IconButton(onClick = { showWaConfirmPassword = !showWaConfirmPassword }) {
                                                        Icon(
                                                            imageVector = if (showWaConfirmPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = if (showWaConfirmPassword) "Hide confirm password" else "Show confirm password",
                                                            tint = MovizColors.TextSecondary
                                                        )
                                                    }
                                                },
                                                isError = passwordMismatch,
                                                supportingText = if (passwordMismatch) {
                                                    { Text("Passwords do not match", color = MovizColors.Red, fontSize = 11.sp) }
                                                } else null,
                                                singleLine = true,
                                                shape = fieldShape,
                                                visualTransformation = if (showWaConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Password,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        focusManager.clearFocus()
                                                        if (!isLoggingIn) {
                                                            if (waPassword != waConfirmPassword) {
                                                                onReportAuthError("Passwords do not match.")
                                                            } else {
                                                                onSetWhatsAppInitialPassword(waPassword, waDisplayName, waOptionalEmail)
                                                            }
                                                        }
                                                    }
                                                ),
                                                colors = fieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wa_confirm_password_input")
                                            )

                                            PrimaryEmeraldButton(
                                                text = "Save Password & Sign In",
                                                isLoading = isLoggingIn,
                                                enabled = !isLoggingIn && waPassword.length >= 6 && waPassword == waConfirmPassword,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    if (waPassword != waConfirmPassword) {
                                                        onReportAuthError("Passwords do not match.")
                                                    } else {
                                                        onSetWhatsAppInitialPassword(waPassword, waDisplayName, waOptionalEmail)
                                                    }
                                                },
                                                modifier = Modifier.testTag("wa_save_password_button")
                                            )

                                            if (whatsappLookup?.isGoogleUser == true) {
                                                TextButton(
                                                    onClick = {
                                                        focusManager.clearFocus()
                                                        onSendWhatsAppOtp()
                                                    },
                                                    enabled = !isLoggingIn,
                                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                                ) {
                                                    Text("Or Verify via Email OTP", color = MovizColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }

                                        WhatsAppAuthStep.OTP_VERIFY_AND_SET -> {
                                            VerifiedPhoneBanner(
                                                title = "Email OTP Verification",
                                                subtitle = "Enter the code sent to ${whatsappLookup?.email?.takeIf { it.isNotBlank() } ?: "your email"}",
                                                accentColor = MovizColors.Sky,
                                                icon = Icons.Default.MarkEmailRead,
                                                onBack = {
                                                    waOtpCode = ""
                                                    waPassword = ""
                                                    onResetWhatsAppFlow()
                                                }
                                            )

                                            OutlinedTextField(
                                                value = waOtpCode,
                                                onValueChange = { input ->
                                                    if (input.length <= 8 && input.all { it.isDigit() }) {
                                                        waOtpCode = input
                                                    }
                                                },
                                                label = { Text("6-Digit Email OTP Code") },
                                                leadingIcon = { Icon(Icons.Default.Pin, contentDescription = null) },
                                                singleLine = true,
                                                shape = fieldShape,
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Number,
                                                    imeAction = ImeAction.Next
                                                ),
                                                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                                colors = fieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wa_otp_input")
                                            )

                                            OutlinedTextField(
                                                value = waPassword,
                                                onValueChange = { waPassword = it },
                                                label = { Text("New Password (min 6 chars)") },
                                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                                trailingIcon = {
                                                    IconButton(onClick = { showWaPassword = !showWaPassword }) {
                                                        Icon(
                                                            imageVector = if (showWaPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = if (showWaPassword) "Hide password" else "Show password",
                                                            tint = MovizColors.TextSecondary
                                                        )
                                                    }
                                                },
                                                singleLine = true,
                                                shape = fieldShape,
                                                visualTransformation = if (showWaPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Password,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = {
                                                        focusManager.clearFocus()
                                                        if (!isLoggingIn) {
                                                            onVerifyOtpAndSetPassword(waOtpCode, waPassword)
                                                        }
                                                    }
                                                ),
                                                colors = fieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wa_otp_password_input")
                                            )

                                            PrimaryEmeraldButton(
                                                text = "Verify OTP & Sign In",
                                                isLoading = isLoggingIn,
                                                enabled = !isLoggingIn && waOtpCode.length >= 4 && waPassword.length >= 6,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    onVerifyOtpAndSetPassword(waOtpCode, waPassword)
                                                },
                                                modifier = Modifier.testTag("wa_verify_otp_button")
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        focusManager.clearFocus()
                                                        onSendWhatsAppOtp()
                                                    },
                                                    enabled = !isLoggingIn
                                                ) {
                                                    Text("Resend OTP", color = MovizColors.Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                TextButton(
                                                    onClick = {
                                                        waOtpCode = ""
                                                        waPassword = ""
                                                        onResetWhatsAppFlow()
                                                    },
                                                    enabled = !isLoggingIn
                                                ) {
                                                    Text("Change Number", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    label = { Text("Admin Email") },
                                    placeholder = { Text("admin@moviznow.com", color = MovizColors.TextMuted) },
                                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                    singleLine = true,
                                    shape = fieldShape,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                    ),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("email_input")
                                )

                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text("Password") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                                tint = MovizColors.TextSecondary
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    shape = fieldShape,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            focusManager.clearFocus()
                                            if (!isLoggingIn && email.isNotBlank() && password.isNotBlank()) {
                                                onSignInEmail(email.trim(), password)
                                            }
                                        }
                                    ),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("password_input")
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                PrimaryEmeraldButton(
                                    text = "Sign In with Email",
                                    isLoading = isLoggingIn,
                                    enabled = !isLoggingIn && email.isNotBlank() && password.isNotBlank(),
                                    onClick = {
                                        focusManager.clearFocus()
                                        onSignInEmail(email.trim(), password)
                                    },
                                    modifier = Modifier.testTag("email_sign_in_button")
                                )
                            }
                        }
                    }
                }
            }

            // Footer Security Note & Support Link
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Restricted Access • Authorized MovizNow Personnel Only",
                    color = MovizColors.TextMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
                if (supportNumber.isNotBlank()) {
                    TextButton(
                        onClick = { openWhatsAppSupport() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SupportAgent,
                            contentDescription = null,
                            tint = MovizColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Need access? Contact Owner on WhatsApp",
                            color = MovizColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthMethodSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) MovizColors.BgElevated else Color.Transparent,
        animationSpec = tween(180),
        label = "segmentContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MovizColors.Emerald else MovizColors.TextSecondary,
        animationSpec = tween(180),
        label = "segmentContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MovizColors.Emerald.copy(alpha = 0.45f) else Color.Transparent,
        animationSpec = tween(180),
        label = "segmentBorder"
    )

    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                color = if (selected) MovizColors.TextPrimary else contentColor,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerifiedPhoneBanner(
    title: String,
    subtitle: String,
    accentColor: Color,
    icon: ImageVector,
    onBack: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.16f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MovizColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = accentColor,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onBack,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Go back",
                    tint = MovizColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun PrimaryEmeraldButton(
    text: String,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MovizColors.Emerald,
            contentColor = Color(0xFF022C22),
            disabledContainerColor = MovizColors.Emerald.copy(alpha = 0.32f),
            disabledContentColor = Color(0xFF022C22).copy(alpha = 0.65f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = Color(0xFF022C22),
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Please wait...",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        } else {
            Text(
                text = text,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GoogleLogoBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        // Red (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 150f,
            sweepAngle = 65f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 35f,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Blue (bottom-right curve)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 45f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Blue horizontal bar
        val centerY = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.5f, centerY),
            end = Offset(size.width - inset, centerY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
