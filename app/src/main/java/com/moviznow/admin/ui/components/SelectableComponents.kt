package com.moviznow.admin.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.ui.theme.MovizColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Dialog wrapper that enables text selection & copy for all nested Text composables.
 */
@Composable
fun SelectableDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    val safeProps = remember(properties) {
        DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = properties.usePlatformDefaultWidth,
            decorFitsSystemWindows = false
        )
    }
    Dialog(onDismissRequest = onDismissRequest, properties = safeProps) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            SelectionContainer {
                content()
            }
        }
    }
}

/**
 * AlertDialog wrapper that enables text selection & copy inside title and body text.
 */
@Composable
fun SelectableAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title?.let { t -> { SelectionContainer { t() } } },
        text = text?.let { body -> { SelectionContainer { body() } } },
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties
    )
}

private fun ymdToUtcMillis(ymd: String): Long? {
    val clean = ymd.trim().substringBefore("T")
    val parts = clean.split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(y, m - 1, d, 0, 0, 0)
    }.timeInMillis
}

private fun utcMillisToYmd(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(millis))
}

/**
 * Unified Expiry Date setting control matching Web UserManagement.tsx & OrdersManagement.tsx:
 * - Quick "Lifetime" & "Clear" pills (updating status identically to Web)
 * - Lifetime badge card with "Change to Date" toggle
 * - Calendar DatePickerDialog + YYYY-MM-DD field
 * - Quick-extend pills (+7d Trial, +1M, +3M, +6M, +1Y)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpiryDateSettingField(
    expiryInput: String,
    onExpiryChange: (String) -> Unit,
    status: String,
    onStatusChange: (String) -> Unit,
    role: String,
    enabled: Boolean = true,
    showQuickExtend: Boolean = true,
    label: String = "Expiry Date",
    modifier: Modifier = Modifier
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val isLifetime = expiryInput.trim().equals("Lifetime", ignoreCase = true)
    val isCleared = expiryInput.isBlank()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(Locale.US),
                color = MovizColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isLifetime) MovizColors.Emerald else MovizColors.BgElevated,
                    border = BorderStroke(1.dp, if (isLifetime) MovizColors.Emerald else MovizColors.Border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = enabled) {
                            onExpiryChange("Lifetime")
                            onStatusChange("active")
                        }
                ) {
                    Text(
                        text = "Lifetime",
                        color = if (isLifetime) Color(0xFF022C22) else MovizColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isCleared) MovizColors.BgElevated else MovizColors.BgPrimary,
                    border = BorderStroke(1.dp, if (isCleared) MovizColors.TextMuted else MovizColors.Border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = enabled) {
                            onExpiryChange("")
                        }
                ) {
                    Text(
                        text = "Clear",
                        color = if (isCleared) MovizColors.TextPrimary else MovizColors.Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (isLifetime) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MovizColors.Emerald.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "\uD83D\uDC51 Lifetime Access",
                        color = MovizColors.Emerald,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    if (enabled) {
                        Text(
                            text = "Change to Date",
                            color = MovizColors.TextSecondary,
                            fontSize = 11.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    onExpiryChange(ChunkCodec.getTodayYmdPkt())
                                    if (status != "suspended") onStatusChange("active")
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = expiryInput,
                    onValueChange = { next ->
                        onExpiryChange(next)
                        val trimmed = next.trim()
                        if (trimmed.equals("Lifetime", ignoreCase = true)) {
                            onStatusChange("active")
                        } else if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmed)) {
                            val exp = ChunkCodec.isUserExpired(trimmed) && role != "owner" && role != "admin"
                            onStatusChange(if (exp) "expired" else "active")
                        }
                    },
                    enabled = enabled,
                    label = { Text("Expiry Date (YYYY-MM-DD)") },
                    placeholder = { Text("YYYY-MM-DD") },
                    trailingIcon = {
                        IconButton(onClick = { if (enabled) showDatePicker = true }, enabled = enabled) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = "Pick Date", tint = MovizColors.Emerald)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { if (enabled) showDatePicker = true },
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = MovizColors.Emerald)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pick", fontSize = 11.sp, color = MovizColors.Emerald)
                }
            }

            if (expiryInput.isNotBlank()) {
                val normPreview = ChunkCodec.normalizeExpiryForSave(expiryInput)
                val isExp = ChunkCodec.isUserExpired(normPreview)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = normPreview?.take(10) ?: expiryInput,
                        color = MovizColors.TextMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = if (isExp) "EXPIRED" else "ACTIVE UNTIL 23:59 PKT",
                        color = if (isExp) MovizColors.Red else MovizColors.Emerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (showQuickExtend && enabled) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                OutlinedButton(
                    onClick = {
                        val base = ChunkCodec.normalizeExpiryForSave(expiryInput)
                        val nextIso = ChunkCodec.addDaysToExpiryIso(base, 7)
                        onExpiryChange(ChunkCodec.getExpiryDateInputValue(nextIso))
                        onStatusChange("active")
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) { Text("+7d Trial", fontSize = 11.sp, color = MovizColors.Sky) }

                listOf(1 to "+1M", 3 to "+3M", 6 to "+6M", 12 to "+1Y").forEach { (m, btnLabel) ->
                    OutlinedButton(
                        onClick = {
                            val base = ChunkCodec.normalizeExpiryForSave(expiryInput)
                            val nextIso = ChunkCodec.extendExpiryIso(base, m)
                            onExpiryChange(ChunkCodec.getExpiryDateInputValue(nextIso))
                            onStatusChange("active")
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text(btnLabel, fontSize = 11.sp, color = MovizColors.Emerald) }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(expiryInput) {
            ymdToUtcMillis(ChunkCodec.getExpiryDateInputValue(expiryInput).ifBlank { ChunkCodec.getTodayYmdPkt() })
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            val picked = utcMillisToYmd(ms)
                            onExpiryChange(picked)
                            val exp = ChunkCodec.isUserExpired(picked) && role != "owner" && role != "admin"
                            onStatusChange(if (exp) "expired" else "active")
                        }
                        showDatePicker = false
                    }
                ) { Text("Set Date", color = MovizColors.Emerald, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = MovizColors.TextSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
