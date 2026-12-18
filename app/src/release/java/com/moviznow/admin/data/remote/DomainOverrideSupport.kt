package com.moviznow.admin.data.remote

import androidx.compose.runtime.Composable

object DomainOverrideSupport {
    fun resolveBaseUrl(defaultUrl: String): String = defaultUrl

    fun updateBaseUrl(url: String) = Unit

    fun applyPendingBaseUrl() = Unit

    @Composable
    fun BackendServerUrlField(defaultUrl: String) = Unit
}
