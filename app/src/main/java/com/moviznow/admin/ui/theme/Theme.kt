package com.moviznow.admin.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object MovizColors {
    val BgPrimary = Color(0xFF09090B)      // zinc-950
    val BgSurface = Color(0xFF18181B)      // zinc-900
    val BgElevated = Color(0xFF27272A)     // zinc-800
    val Border = Color(0xFF27272A)
    val BorderMuted = Color(0xFF3F3F46)
    val TextPrimary = Color(0xFFFAFAFA)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)

    val Emerald = Color(0xFF10B981)
    val EmeraldDark = Color(0xFF059669)
    val Amber = Color(0xFFF59E0B)
    val Sky = Color(0xFF0EA5E9)
    val Blue = Color(0xFF3B82F6)
    val Purple = Color(0xFFA855F7)
    val Pink = Color(0xFFEC4899)
    val Red = Color(0xFFEF4444)
    val Cyan = Color(0xFF06B6D4)
    val Indigo = Color(0xFF6366F1)
}

private val MovizDarkColorScheme = darkColorScheme(
    primary = MovizColors.Emerald,
    onPrimary = Color(0xFF022C22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = MovizColors.Sky,
    onSecondary = Color(0xFF082F49),
    background = MovizColors.BgPrimary,
    onBackground = MovizColors.TextPrimary,
    surface = MovizColors.BgSurface,
    onSurface = MovizColors.TextPrimary,
    surfaceVariant = MovizColors.BgElevated,
    onSurfaceVariant = MovizColors.TextSecondary,
    outline = MovizColors.BorderMuted,
    error = MovizColors.Red,
    onError = Color.White
)

@Composable
fun MovizNowAdminTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MovizDarkColorScheme,
        content = content
    )
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            Text(
                text = text,
                color = color,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

fun parseHexColor(hex: String?, fallback: Color = MovizColors.Emerald): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val clean = hex.trim().removePrefix("#")
        val normalized = if (clean.length == 3) {
            clean.map { "$it$it" }.joinToString("")
        } else clean
        val parsed = normalized.toLong(16)
        when (normalized.length) {
            6 -> Color((0xFF000000L or parsed).toInt())
            8 -> Color(parsed.toInt())
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

fun isLightHex(hex: String?): Boolean {
    if (hex.isNullOrBlank()) return false
    val c = hex.trim().lowercase(Locale.US)
    if (c == "#fff" || c == "#ffffff" || c == "white") return true
    return try {
        var normalized = c.removePrefix("#")
        if (normalized.length == 3) normalized = normalized.map { "$it$it" }.joinToString("")
        if (normalized.length != 6) return false
        val r = normalized.substring(0, 2).toInt(16)
        val g = normalized.substring(2, 4).toInt(16)
        val b = normalized.substring(4, 6).toInt(16)
        ((r * 299 + g * 587 + b * 114) / 1000) >= 180
    } catch (_: Exception) {
        false
    }
}

fun roleColor(role: String): Color = when (role.lowercase(Locale.US)) {
    "owner" -> MovizColors.Emerald
    "admin" -> MovizColors.Purple
    "vip" -> MovizColors.Amber
    "basic" -> MovizColors.Sky
    "selected_content" -> MovizColors.Pink
    "content_manager" -> MovizColors.Blue
    "user_manager" -> MovizColors.Cyan
    "manager" -> MovizColors.Emerald
    "trial" -> Color(0xFFEAB308)
    else -> MovizColors.TextSecondary
}

fun roleLabel(role: String): String = when (role.lowercase(Locale.US)) {
    "vip" -> "VIP"
    "basic" -> "Basic"
    "selected_content" -> "Selected Content"
    "content_manager" -> "Content Manager"
    "user_manager" -> "User Manager"
    "manager" -> "Manager"
    "owner" -> "Owner"
    "admin" -> "Admin"
    "trial" -> "Trial"
    else -> role.replaceFirstChar { it.uppercase() }.replace("_", " ")
}

fun statusColor(status: String): Color = when (status.lowercase(Locale.US)) {
    "active", "approved", "published", "added", "resolved", "ok", "working" -> MovizColors.Emerald
    "expired", "declined", "rejected", "broken", "dead" -> MovizColors.Red
    "suspended" -> MovizColors.Pink
    "draft" -> MovizColors.TextSecondary
    else -> MovizColors.Amber
}

fun formatDurationSeconds(seconds: Long): String {
    if (seconds <= 0) return "0m"
    val mins = seconds / 60
    val hrs = mins / 60
    return when {
        hrs > 0 -> "${hrs}h ${mins % 60}m"
        mins > 0 -> "${mins}m"
        else -> "${seconds}s"
    }
}

fun formatShortDate(iso: String?): String {
    if (iso.isNullOrBlank()) return "—"
    if (iso == "Lifetime") return "Lifetime"
    return try {
        val clean = iso.substringBefore("T")
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val parsed = inFmt.parse(clean) ?: return clean
        outFmt.format(parsed)
    } catch (_: Exception) {
        iso.substringBefore("T")
    }
}
