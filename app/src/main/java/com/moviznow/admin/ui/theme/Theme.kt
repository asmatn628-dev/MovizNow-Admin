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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

fun roleColor(role: String): Color = when (role.lowercase()) {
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

fun roleLabel(role: String): String = when (role.lowercase()) {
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

fun statusColor(status: String): Color = when (status.lowercase()) {
    "active", "approved", "published", "added", "resolved" -> MovizColors.Emerald
    "expired", "declined", "rejected" -> MovizColors.Red
    "suspended", "selected_content" -> MovizColors.Pink
    "draft" -> Color(0xFFEAB308)
    else -> MovizColors.Amber
}

fun parseHexColorOrDefault(hex: String?, fallback: Color = MovizColors.Emerald): Color {
    if (hex.isNullOrBlank()) return fallback
    val clean = hex.trim().removePrefix("#")
    val expanded = if (clean.length == 3) {
        "${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
    } else clean
    if (expanded.length != 6 && expanded.length != 8) return fallback
    return try {
        val parsed = android.graphics.Color.parseColor("#$expanded")
        Color(parsed)
    } catch (_: Exception) {
        fallback
    }
}

fun contrastTextColor(bg: Color): Color {
    val luminance = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
    return if (luminance > 0.5f) Color.Black else Color.White
}

data class OttBadgeStyle(
    val label: String,
    val bg: Color,
    val fg: Color,
    val border: Color
)

fun getOttBadgeStyle(platform: String?): OttBadgeStyle? {
    val raw = platform?.trim() ?: return null
    if (raw.isEmpty()) return null
    val p = raw.lowercase()
    return when {
        p.contains("netflix") -> OttBadgeStyle("Netflix", Color(0xFFE50914), Color.White, Color(0xFFE50914))
        p.contains("amazon") || p.contains("prime") -> OttBadgeStyle("Prime Video", Color(0xFF00A8E1), Color.White, Color(0xFF00A8E1))
        p.contains("disney") -> OttBadgeStyle("Disney+", Color(0xFF113CCF), Color.White, Color(0xFF113CCF))
        p.contains("apple") -> OttBadgeStyle("Apple TV+", Color(0xFF18181B), Color.White, Color(0xFF3F3F46))
        p.contains("hbo") || p.contains("max") -> OttBadgeStyle("HBO Max", Color(0xFF6814D4), Color.White, Color(0xFF6814D4))
        p.contains("hulu") -> OttBadgeStyle("Hulu", Color(0xFF1CE783), Color.Black, Color(0xFF1CE783))
        p.contains("paramount") -> OttBadgeStyle("Paramount+", Color(0xFF0064FF), Color.White, Color(0xFF0064FF))
        p.contains("peacock") -> OttBadgeStyle("Peacock", Color(0xFF00C2CB), Color.Black, Color(0xFF00C2CB))
        p.contains("jiocinema") || p.contains("jio") -> OttBadgeStyle("JioCinema", Color(0xFFDB2777), Color.White, Color(0xFFEC4899))
        p.contains("hotstar") -> OttBadgeStyle("Hotstar", Color(0xFF0F1014), Color(0xFF38BDF8), Color(0xFF38BDF8))
        p.contains("zee5") -> OttBadgeStyle("ZEE5", Color.White, Color.Black, Color(0xFFD4D4D8))
        p.contains("sonyliv") || p.contains("sony liv") -> OttBadgeStyle("SonyLIV", Color(0xFF1E1B4B), Color(0xFFF59E0B), Color(0xFFF59E0B))
        p.contains("starz") -> OttBadgeStyle("STARZ", Color.Black, Color.White, Color(0xFF3F3F46))
        p.contains("plex") -> OttBadgeStyle("Plex", Color(0xFFE5A00D), Color.Black, Color(0xFFFCD34D))
        p.contains("bbc") -> OttBadgeStyle(if (p.contains("one")) "BBC One" else "BBC", Color(0xFFBB1919), Color.White, Color(0xFFEF4444))
        p.contains("tvn") -> OttBadgeStyle("tvN", Color(0xFFFF0033), Color.White, Color(0xFFF87171))
        p.contains("vod") || p.contains("rental") -> OttBadgeStyle("VOD Rental", Color(0xFFD97706), Color.White, Color(0xFFFBBF24))
        p.contains("natgeo") || p.contains("national geographic") -> OttBadgeStyle("NatGeo", Color(0xFF141414), Color(0xFFFFCC00), Color(0xFFFFCC00))
        p.contains("skyshow") -> OttBadgeStyle("SkyShowtime", Color(0xFF632CA6), Color.White, Color(0xFFEC4899))
        p.contains("crunchyroll") -> OttBadgeStyle("Crunchyroll", Color(0xFFF47521), Color.White, Color(0xFFF47521))
        p.contains("youtube") -> OttBadgeStyle("YouTube", Color(0xFFFF0000), Color.White, Color(0xFFFF0000))
        else -> OttBadgeStyle(raw, Color(0xFF27272A), Color(0xFFFAFAFA), Color(0xFF52525B))
    }
}

@Composable
fun MiniPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color = Color.White,
    borderColor: Color = bgColor,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(0.75.dp, borderColor)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
        )
    }
}

