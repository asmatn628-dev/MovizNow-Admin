package com.moviznow.admin.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DragIndicator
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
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
    selectable: Boolean = false,
    content: @Composable () -> Unit
) {
    val safeProps = remember(properties) {
        DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = properties.usePlatformDefaultWidth,
            decorFitsSystemWindows = true
        )
    }
    Dialog(onDismissRequest = onDismissRequest, properties = safeProps) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (selectable) {
                SelectionContainer {
                    content()
                }
            } else {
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

private val EXPIRY_YMD_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

private val utcYmdSdfThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
}

private fun utcMillisToYmd(millis: Long): String {
    val sdf = utcYmdSdfThreadLocal.get() ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}

/**
 * Unified Expiry Date setting control matching Web UserManagement.tsx & OrdersManagement.tsx:
 * - Quick "Lifetime" & "Clear" pills (updating status identically to Web)
 * - Lifetime badge card with "Change to Date" toggle
 * - Calendar DatePickerDialog + YYYY-MM-DD field
 * - Quick-extend pills (+3d Trial, +7d Trial, +1M, +3M, +6M, +1Y)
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
                        } else if (EXPIRY_YMD_REGEX.matches(trimmed)) {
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
                        text = ChunkCodec.formatExpiryDisplay(normPreview, expiryInput),
                        color = MovizColors.TextMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = if (isExp) "EXPIRED" else "ACTIVE",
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
                listOf(3 to "+3d Trial", 7 to "+7d Trial").forEach { (days, btnLabel) ->
                    OutlinedButton(
                        onClick = {
                            val base = ChunkCodec.normalizeExpiryForSave(expiryInput)
                            val nextIso = ChunkCodec.addDaysToExpiryIso(base, days)
                            onExpiryChange(ChunkCodec.getExpiryDateInputValue(nextIso))
                            onStatusChange("active")
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text(btnLabel, fontSize = 11.sp, color = MovizColors.Sky) }
                }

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

/**
 * Applies smooth visual lift & vertical translation when an item is being drag-reordered.
 */
fun Modifier.draggableReorderItem(
    isDragging: Boolean,
    dragOffsetY: Float
): Modifier = this
    .zIndex(if (isDragging) 12f else 0f)
    .graphicsLayer {
        translationY = if (isDragging) dragOffsetY else 0f
        scaleX = if (isDragging) 1.018f else 1f
        scaleY = if (isDragging) 1.018f else 1f
        shadowElevation = if (isDragging) 16f else 0f
    }

/**
 * Reusable touch-drag handle button for all order-adjusting lists (LazyColumn & Column).
 * Supports continuous vertical dragging with step-by-step live reordering & haptic feedback.
 */
@Composable
fun DragHandleButton(
    enabled: Boolean = true,
    canMoveUp: Boolean = true,
    canMoveDown: Boolean = true,
    stepDp: Dp = 54.dp,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStateChange: (isDragging: Boolean, offsetY: Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val stepPx = with(LocalDensity.current) { stepDp.toPx().coerceAtLeast(36f) }
    val latestEnabled by rememberUpdatedState(enabled)
    val latestCanUp by rememberUpdatedState(canMoveUp)
    val latestCanDown by rememberUpdatedState(canMoveDown)
    val latestMoveUp by rememberUpdatedState(onMoveUp)
    val latestMoveDown by rememberUpdatedState(onMoveDown)
    val latestDragCallback by rememberUpdatedState(onDragStateChange)

    var isDragging by remember { mutableStateOf(false) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isDragging -> MovizColors.Emerald.copy(alpha = 0.24f)
                    enabled -> MovizColors.BgSurface.copy(alpha = 0.7f)
                    else -> Color.Transparent
                }
            )
            .pointerInput(stepPx) {
                detectDragGestures(
                    onDragStart = {
                        if (!latestEnabled) return@detectDragGestures
                        isDragging = true
                        dragAccumY = 0f
                        latestDragCallback(true, 0f)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragEnd = {
                        isDragging = false
                        dragAccumY = 0f
                        latestDragCallback(false, 0f)
                    },
                    onDragCancel = {
                        isDragging = false
                        dragAccumY = 0f
                        latestDragCallback(false, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        if (!latestEnabled || !isDragging) return@detectDragGestures
                        change.consume()
                        dragAccumY += dragAmount.y
                        while (dragAccumY <= -stepPx && latestCanUp) {
                            latestMoveUp()
                            dragAccumY += stepPx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        while (dragAccumY >= stepPx && latestCanDown) {
                            latestMoveDown()
                            dragAccumY -= stepPx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        // Clamp visual drift at list boundaries
                        val clamped = when {
                            !latestCanUp && dragAccumY < 0f -> dragAccumY.coerceAtLeast(-stepPx * 0.25f)
                            !latestCanDown && dragAccumY > 0f -> dragAccumY.coerceAtMost(stepPx * 0.25f)
                            else -> dragAccumY.coerceIn(-stepPx, stepPx)
                        }
                        latestDragCallback(true, clamped)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.DragIndicator,
            contentDescription = "Drag to Reorder",
            tint = when {
                isDragging -> MovizColors.Emerald
                enabled -> MovizColors.TextSecondary
                else -> MovizColors.TextMuted.copy(alpha = 0.45f)
            },
            modifier = Modifier.size(18.dp)
        )
    }
}

