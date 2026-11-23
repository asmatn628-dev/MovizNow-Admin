package com.moviznow.admin.data.security

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

data class DeviceBiometricCapability(
    val canAuthenticate: Boolean,
    val hasBiometrics: Boolean,
    val hasDeviceCredential: Boolean,
    val statusLabel: String
)

object BiometricLockManager {

    private const val API30_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private const val BIOMETRIC_ONLY_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun checkCapability(context: Context): DeviceBiometricCapability {
        val biometricManager = BiometricManager.from(context)
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val hasDeviceCredential = runCatching { keyguardManager?.isDeviceSecure == true }.getOrDefault(false)

        val hasBiometrics = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            biometricManager.canAuthenticate(BIOMETRIC_ONLY_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        }

        val canAuth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            biometricManager.canAuthenticate(API30_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS ||
                hasBiometrics ||
                hasDeviceCredential
        } else {
            hasBiometrics || hasDeviceCredential
        }

        val statusLabel = when {
            hasBiometrics && hasDeviceCredential -> "Fingerprint / Face & Device PIN ready"
            hasBiometrics -> "Biometrics ready"
            hasDeviceCredential -> "Device PIN / Pattern / Password ready"
            else -> "No biometrics or screen lock enrolled in Android Settings"
        }

        return DeviceBiometricCapability(
            canAuthenticate = canAuth,
            hasBiometrics = hasBiometrics,
            hasDeviceCredential = hasDeviceCredential,
            statusLabel = statusLabel
        )
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock MovizNow Admin",
        subtitle: String = "Verify with fingerprint, face, or device PIN",
        description: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED -> onCancelled()
                    else -> onError(errString.toString().ifBlank { "Authentication failed (code $errorCode)" })
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // System prompt handles retry feedback inline.
            }
        }

        runCatching {
            val prompt = BiometricPrompt(activity, executor, callback)
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setConfirmationRequired(false)

            if (!description.isNullOrBlank()) {
                builder.setDescription(description)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(API30_AUTHENTICATORS)
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }

            prompt.authenticate(builder.build())
        }.onFailure { err ->
            onError(err.message ?: "Unable to launch biometric verification")
        }
    }

    fun timeoutLabel(seconds: Int): String = when (seconds) {
        0 -> "Immediately"
        30 -> "30 sec"
        60 -> "1 min"
        300 -> "5 min"
        else -> "${seconds}s"
    }
}
