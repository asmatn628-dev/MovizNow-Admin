package com.moviznow.admin.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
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

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MovizColors.Emerald,
        unfocusedBorderColor = MovizColors.BorderMuted,
        focusedLabelColor = MovizColors.Emerald,
        unfocusedLabelColor = MovizColors.TextSecondary,
        focusedTextColor = MovizColors.TextPrimary,
        unfocusedTextColor = MovizColors.TextPrimary
    )

    fun launchGoogleSignIn() {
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MovizColors.BgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MovizColors.Border, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = MovizColors.BgSurface
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MovizColors.Emerald.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = MovizColors.Emerald,
                        modifier = Modifier
                            .padding(14.dp)
                            .size(34.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "MovizNow Admin",
                        color = MovizColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sign in with Google, WhatsApp, or Admin Email",
                        color = MovizColors.TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                if (!authError.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.Red.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = authError,
                            color = MovizColors.Red,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!authInfoMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MovizColors.Emerald.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = authInfoMessage,
                            color = MovizColors.Emerald,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Primary Google Sign-In Button
                OutlinedButton(
                    onClick = { launchGoogleSignIn() },
                    enabled = !isLoggingIn,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MovizColors.BorderMuted),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF18181B)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isLoggingIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF18181B),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Signing in...", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    } else {
                        Text(
                            text = "G",
                            color = Color(0xFF4285F4),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MovizColors.Border)
                    Text("OR", color = MovizColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MovizColors.Border)
                }

                // Method Toggle: WhatsApp vs Admin Email
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = authTab == 0,
                        onClick = { authTab = 0 },
                        leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("WhatsApp Login", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                            selectedLabelColor = MovizColors.Emerald,
                            selectedLeadingIconColor = MovizColors.Emerald,
                            containerColor = MovizColors.BgElevated,
                            labelColor = MovizColors.TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = authTab == 1,
                        onClick = { authTab = 1 },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Admin Email", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                            selectedLabelColor = MovizColors.Emerald,
                            selectedLeadingIconColor = MovizColors.Emerald,
                            containerColor = MovizColors.BgElevated,
                            labelColor = MovizColors.TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (authTab == 0) {
                    when (whatsappStep) {
                        WhatsAppAuthStep.PHONE_INPUT -> {
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("WhatsApp Number (03xx xxxxxxx)") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onLookupWhatsApp(phoneInput) },
                                enabled = !isLoggingIn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MovizColors.Emerald,
                                    contentColor = Color(0xFF022C22)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Continue with WhatsApp", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }

                        WhatsAppAuthStep.PASSWORD_LOGIN -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.Emerald.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = whatsappLookup?.displayName.orEmpty(),
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "${whatsappLookup?.standardizedPhone} • Verified Admin",
                                            color = MovizColors.Emerald,
                                            fontSize = 11.sp
                                        )
                                    }
                                    IconButton(onClick = onResetWhatsAppFlow) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Change number", tint = MovizColors.TextSecondary)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = waPassword,
                                onValueChange = { waPassword = it },
                                label = { Text("Account Password") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showWaPassword = !showWaPassword }) {
                                        Icon(if (showWaPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = null)
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showWaPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = { onSignInWhatsAppPassword(waPassword) },
                                enabled = !isLoggingIn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MovizColors.Emerald,
                                    contentColor = Color(0xFF022C22)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Sign In with Password", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (whatsappLookup?.isGoogleUser == true) {
                                    TextButton(onClick = onSendWhatsAppOtp) {
                                        Text("Login via Email OTP", color = MovizColors.Sky, fontSize = 12.sp)
                                    }
                                    TextButton(onClick = onSendPasswordReset) {
                                        Text("Reset Password", color = MovizColors.TextSecondary, fontSize = 12.sp)
                                    }
                                } else {
                                    TextButton(onClick = {
                                        val digits = supportNumber.filter { it.isDigit() }
                                        val clean = if (digits.startsWith("92")) digits else "92${digits.removePrefix("0")}"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$clean")))
                                    }) {
                                        Text("Forgot? Contact Owner on WhatsApp", color = MovizColors.Amber, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        WhatsAppAuthStep.SET_INITIAL_PASSWORD -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.Sky.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, MovizColors.Sky.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, tint = MovizColors.Sky, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("First-Time Password Setup", color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(
                                            text = "Create a password for ${whatsappLookup?.standardizedPhone}",
                                            color = MovizColors.TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    IconButton(onClick = onResetWhatsAppFlow) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MovizColors.TextSecondary)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = waDisplayName,
                                onValueChange = { waDisplayName = it },
                                label = { Text("Your Name") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (whatsappLookup?.isGoogleUser == false) {
                                OutlinedTextField(
                                    value = waOptionalEmail,
                                    onValueChange = { waOptionalEmail = it },
                                    label = { Text("Recovery Email (Optional)") },
                                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedTextField(
                                value = waPassword,
                                onValueChange = { waPassword = it },
                                label = { Text("New Password (min 6 chars)") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = waConfirmPassword,
                                onValueChange = { waConfirmPassword = it },
                                label = { Text("Confirm Password") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    if (waPassword != waConfirmPassword) {
                                        onReportAuthError("Passwords do not match.")
                                    } else {
                                        onSetWhatsAppInitialPassword(waPassword, waDisplayName, waOptionalEmail)
                                    }
                                },
                                enabled = !isLoggingIn,
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Save Password & Sign In", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }

                            if (whatsappLookup?.isGoogleUser == true) {
                                TextButton(onClick = onSendWhatsAppOtp) {
                                    Text("Or Verify via Email OTP", color = MovizColors.Sky, fontSize = 12.sp)
                                }
                            }
                        }

                        WhatsAppAuthStep.OTP_VERIFY_AND_SET -> {
                            OutlinedTextField(
                                value = waOtpCode,
                                onValueChange = { waOtpCode = it },
                                label = { Text("6-Digit Email OTP Code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = waPassword,
                                onValueChange = { waPassword = it },
                                label = { Text("New Password (min 6 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onVerifyOtpAndSetPassword(waOtpCode, waPassword) },
                                enabled = !isLoggingIn,
                                colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald, contentColor = Color(0xFF022C22)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Verify OTP & Sign In", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            TextButton(onClick = onResetWhatsAppFlow) {
                                Text("Back to WhatsApp Number", color = MovizColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Admin Email") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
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
                                    contentDescription = null
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onSignInEmail(email, password) },
                        enabled = !isLoggingIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MovizColors.Emerald,
                            contentColor = Color(0xFF022C22)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Sign In with Email", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
