package com.moviznow.admin.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.BuildConfig
import com.moviznow.admin.data.model.AdminUpdateInfo
import com.moviznow.admin.data.updater.AdminUpdateManager
import com.moviznow.admin.ui.theme.MovizColors
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun AppUpdateDialog(
    updateInfo: AdminUpdateInfo,
    onDownloadClick: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember(context) { AdminUpdateManager(context) }

    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    val displayVersionName = remember(updateInfo.latestVersionName, updateInfo.latestVersionCode) {
        updateInfo.latestVersionName
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .ifBlank { "${updateInfo.latestVersionCode}" }
    }

    fun formatMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun startInAppDownload() {
        if (isDownloading) return
        downloadError = null
        isDownloading = true
        downloadProgress = 0f
        downloadedBytes = 0L
        totalBytes = 0L
        scope.launch {
            val result = updateManager.downloadApk(
                apkUrl = updateInfo.apkUrl,
                versionName = displayVersionName,
                onProgress = { fraction, dlBytes, totBytes ->
                    downloadProgress = fraction
                    downloadedBytes = dlBytes
                    totalBytes = totBytes
                }
            )
            isDownloading = false
            result.onSuccess { file ->
                downloadedFile = file
                val installRes = updateManager.installApk(file)
                installRes.onFailure { err ->
                    downloadError = AdminUpdateManager.sanitizeErrorMessage(
                        err,
                        "Unable to install update. Please try again."
                    )
                }
            }.onFailure { err ->
                downloadError = AdminUpdateManager.sanitizeErrorMessage(
                    err,
                    "Download from cloud server failed. Please try again."
                )
            }
        }
    }

    val isDismissible = !updateInfo.mandatory && !isDownloading

    SelectableDialog(
        onDismissRequest = { if (isDismissible) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = isDismissible,
            dismissOnClickOutside = isDismissible
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MovizColors.BgSurface),
                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.5f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MovizColors.Emerald.copy(alpha = 0.15f),
                        border = BorderStroke(1.5.dp, MovizColors.Emerald),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = MovizColors.Emerald,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "New Admin Update Available!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = MovizColors.TextPrimary
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MovizColors.BgElevated,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Current: v${BuildConfig.VERSION_NAME}",
                                    fontSize = 11.sp,
                                    color = MovizColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }

                            Text(
                                text = "➔",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MovizColors.Emerald
                            )

                            Surface(
                                color = MovizColors.Emerald,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Latest: v$displayVersionName",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF022C22),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (updateInfo.productionBuildDateTime.isNotBlank() || updateInfo.size.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (updateInfo.productionBuildDateTime.isNotBlank()) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = MovizColors.Emerald,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = updateInfo.productionBuildDateTime,
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MovizColors.TextSecondary
                                    )
                                }
                                if (updateInfo.size.isNotBlank()) {
                                    Surface(
                                        color = MovizColors.BgElevated,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = updateInfo.size,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MovizColors.Sky,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (updateInfo.releaseNotes.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MovizColors.BgElevated.copy(alpha = 0.7f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NewReleases,
                                    contentDescription = null,
                                    tint = MovizColors.Emerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "What's New in v$displayVersionName:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MovizColors.TextPrimary
                                )
                            }

                            Text(
                                text = updateInfo.releaseNotes,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = MovizColors.TextSecondary,
                                modifier = Modifier
                                    .heightIn(max = 140.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                    }

                    if (updateInfo.mandatory) {
                        Text(
                            text = "This is a required admin update to keep panel operations synchronized.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MovizColors.Red
                        )
                    }

                    if (isDownloading) {
                        val percentInt = if (downloadProgress >= 0f) (downloadProgress * 100).toInt().coerceIn(0, 100) else 0
                        val sizeStatusText = if (totalBytes > 0L) {
                            "${formatMb(downloadedBytes)} / ${formatMb(totalBytes)}"
                        } else if (downloadedBytes > 0L) {
                            formatMb(downloadedBytes)
                        } else {
                            "Connecting…"
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MovizColors.BgElevated.copy(alpha = 0.55f),
                                    RoundedCornerShape(12.dp)
                                )
                                .border(
                                    1.dp,
                                    MovizColors.Emerald.copy(alpha = 0.3f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Downloading Admin Update…",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MovizColors.TextPrimary
                                )
                                Surface(
                                    color = MovizColors.Emerald.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (downloadProgress >= 0f) "$percentInt%" else "…",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MovizColors.Emerald,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            if (downloadProgress >= 0f) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress.coerceIn(0f, 1f) },
                                    color = MovizColors.Emerald,
                                    trackColor = MovizColors.BgElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = MovizColors.Emerald,
                                    trackColor = MovizColors.BgElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sizeStatusText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MovizColors.TextSecondary
                                )
                                Text(
                                    text = "Please wait",
                                    fontSize = 11.sp,
                                    color = MovizColors.TextMuted
                                )
                            }
                        }
                    }

                    if (downloadError != null) {
                        Text(
                            text = downloadError!!,
                            fontSize = 11.5.sp,
                            color = MovizColors.Red,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isDownloading) {
                            val readyFile = downloadedFile
                            if (readyFile != null && readyFile.exists()) {
                                Button(
                                    onClick = {
                                        downloadError = null
                                        val res = updateManager.installApk(readyFile)
                                        res.onFailure { err ->
                                            downloadError = AdminUpdateManager.sanitizeErrorMessage(
                                                err,
                                                "Unable to install update. Please try again."
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MovizColors.Emerald,
                                        contentColor = Color(0xFF022C22)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Install Update Now (${formatMb(readyFile.length())})",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { startInAppDownload() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MovizColors.Emerald,
                                        contentColor = Color(0xFF022C22)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (downloadError != null) "Retry In-App Download" else "Download & Install Update",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            if (downloadError != null && updateInfo.apkUrl.isNotBlank()) {
                                TextButton(
                                    onClick = { onDownloadClick(updateInfo.apkUrl) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Open Download in Browser",
                                        color = MovizColors.Sky,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (!updateInfo.mandatory) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Remind Me Later",
                                        color = MovizColors.TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
