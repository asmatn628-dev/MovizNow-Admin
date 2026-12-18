package com.moviznow.admin.data.remote

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

object DomainOverrideSupport {
    @Volatile
    private var customBaseUrl: String? = null

    @Volatile
    private var pendingBaseUrl: String? = null

    fun resolveBaseUrl(defaultUrl: String): String = customBaseUrl ?: defaultUrl

    fun updateBaseUrl(url: String) {
        val trimmed = url.trim().trimEnd('/')
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            customBaseUrl = trimmed
        }
    }

    fun applyPendingBaseUrl() {
        pendingBaseUrl?.let { updateBaseUrl(it) }
    }

    @Composable
    fun BackendServerUrlField(defaultUrl: String) {
        var apiBaseUrl by remember { mutableStateOf(resolveBaseUrl(defaultUrl)) }
        pendingBaseUrl = apiBaseUrl
        OutlinedTextField(
            value = apiBaseUrl,
            onValueChange = {
                apiBaseUrl = it
                pendingBaseUrl = it
            },
            label = { Text("Backend Server URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
