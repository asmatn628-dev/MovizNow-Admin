package com.moviznow.admin.data.remote

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.ui.theme.MovizColors

/**
 * Unified runtime backend server selector for both debug and release builds.
 * Persists selection in LocalAdminCache so foreground requests and background
 * FCM / notification receivers use the active server immediately.
 */
object DomainOverrideSupport {
    val PRESET_SERVERS = listOf(
        "moviznow.com" to "https://moviznow.com",
        "test.moviznow.com" to "https://test.moviznow.com"
    )

    @Volatile
    private var memoryOverride: String? = null

    @Volatile
    private var pendingBaseUrl: String? = null

    fun normalizeServerUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.trimEnd('/').orEmpty()
        if (trimmed.isBlank()) return null
        val withScheme = if (
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val parsed = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase()
        val host = parsed.host?.trim().orEmpty()
        if ((scheme != "https" && scheme != "http") || host.isBlank() || !host.contains(".")) {
            return null
        }
        return withScheme.trimEnd('/')
    }

    fun resolveBaseUrl(defaultUrl: String = BuildConfig.API_BASE_URL): String {
        val fallback = defaultUrl.trim().trimEnd('/').ifBlank { "https://moviznow.com" }
        val cached = memoryOverride ?: LocalAdminCache.loadBackendServerUrl()
        if (!cached.isNullOrBlank()) {
            normalizeServerUrl(cached)?.let {
                memoryOverride = it
                return it
            }
        }
        return fallback
    }

    fun updateBaseUrl(url: String): Boolean {
        val normalized = normalizeServerUrl(url) ?: return false
        memoryOverride = normalized
        LocalAdminCache.saveBackendServerUrl(normalized)
        return true
    }

    fun resetToDefault(): String {
        memoryOverride = null
        LocalAdminCache.clearBackendServerUrl()
        return BuildConfig.API_BASE_URL.trim().trimEnd('/')
    }

    fun applyPendingBaseUrl() {
        val pending = pendingBaseUrl?.trim().orEmpty()
        if (pending.isNotBlank()) {
            updateBaseUrl(pending)
        }
    }

    @Composable
    fun BackendServerUrlField(
        defaultUrl: String,
        onServerChanged: ((String) -> Unit)? = null
    ) {
        val context = LocalContext.current
        val buildDefault = BuildConfig.API_BASE_URL.trim().trimEnd('/')
        var activeUrl by remember { mutableStateOf(resolveBaseUrl(defaultUrl)) }
        var draftUrl by remember { mutableStateOf(activeUrl) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        pendingBaseUrl = draftUrl

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Backend Server URL",
                            color = MovizColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            "Active: $activeUrl" + if (activeUrl.equals(buildDefault, ignoreCase = true)) " (default)" else " (custom)",
                            color = MovizColors.Emerald,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PRESET_SERVERS.forEach { (label, presetUrl) ->
                        FilterChip(
                            selected = draftUrl.trim().trimEnd('/').equals(presetUrl, ignoreCase = true),
                            onClick = {
                                draftUrl = presetUrl
                                pendingBaseUrl = presetUrl
                                errorMsg = null
                            },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = {
                        draftUrl = it
                        pendingBaseUrl = it
                        errorMsg = null
                    },
                    label = { Text("Server URL (e.g. https://moviznow.com)") },
                    singleLine = true,
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg, color = MovizColors.Red, fontSize = 11.sp) } },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val normalized = normalizeServerUrl(draftUrl)
                            if (normalized == null) {
                                errorMsg = "Enter a valid http:// or https:// server URL"
                                return@Button
                            }
                            updateBaseUrl(normalized)
                            activeUrl = normalized
                            draftUrl = normalized
                            pendingBaseUrl = normalized
                            errorMsg = null
                            onServerChanged?.invoke(normalized)
                            Toast.makeText(context, "Backend switched to $normalized", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MovizColors.Emerald,
                            contentColor = Color(0xFF022C22)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply Server", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val restored = resetToDefault()
                            activeUrl = restored
                            draftUrl = restored
                            pendingBaseUrl = restored
                            errorMsg = null
                            onServerChanged?.invoke(restored)
                            Toast.makeText(context, "Backend reset to $restored", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Reset", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
