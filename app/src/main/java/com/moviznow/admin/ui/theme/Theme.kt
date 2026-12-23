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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
    val Indigo = Color(0xFF6366F1)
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

fun getQualityPillColors(qualityLabel: String, qualityColorHex: String?): Pair<Color, Color> {
    val resolvedHex = qualityColorHex?.trim().orEmpty().ifEmpty {
        val qLower = qualityLabel.lowercase()
        when {
            qLower.contains("v2") || qLower.contains("hdtv") -> "#10b981"
            qLower.contains("hdtc") || qLower.contains("predvd") || qLower.contains("cam") || qLower.contains("ts") -> "#ff0000"
            qLower.contains("web") || qLower.contains("bluray") || qLower.contains("hdrip") || qLower.contains("4k") -> "#00ff00"
            else -> "#10b981"
        }
    }
    val bgColor = parseHexColorOrDefault(resolvedHex, MovizColors.Emerald)
    val luminance = 0.299f * bgColor.red + 0.587f * bgColor.green + 0.114f * bgColor.blue
    val textColor = if (luminance > 0.56f) Color(0xFF09090B) else Color.White
    return bgColor to textColor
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
    val (bg, fg) = when {
        p.contains("netflix") -> Color(0xFFE50914) to Color.White
        p.contains("amazon") || p.contains("prime") -> Color(0xFF00A8E1) to Color.White
        p.contains("disney") -> Color(0xFF113CCF) to Color.White
        p.contains("apple") -> Color(0xFF18181B) to Color.White
        p.contains("hbo") || p.contains("max") -> Color(0xFF6814D4) to Color.White
        p.contains("hulu") -> Color(0xFF1CE783) to Color.Black
        p.contains("paramount") -> Color(0xFF0064FF) to Color.White
        p.contains("peacock") -> Color(0xFF00C2CB) to Color.Black
        p.contains("jiocinema") || p.contains("jio") -> Color(0xFFDB2777) to Color.White
        p.contains("globo") -> Color(0xFF1D71B8) to Color.White
        p.contains("natgeo") || p.contains("national geographic") -> Color(0xFF141414) to Color(0xFFFFCC00)
        p.contains("skyshowtime") || p.contains("skyshow") -> Color(0xFF003B95) to Color.White
        p.contains("gmm") -> Color(0xFF00529C) to Color.White
        p.contains("one31") || p.contains("one 31") -> Color(0xFFD3122A) to Color.White
        p.contains("starz") -> Color.Black to Color.White
        p.contains("vod") || p.contains("rental") -> Color(0xFFD97706) to Color.White
        p.contains("freeform") -> Color(0xFF00A8B5) to Color.White
        p.contains("zee5") || p.contains("zee") -> Color.White to Color.Black
        p.contains("kableone") || p.contains("kable one") -> Color(0xFF581C87) to Color.White
        p.contains("sbs") -> Color(0xFF004799) to Color.White
        p.contains("bloodstream") -> Color(0xFF450A0A) to Color(0xFFFEE2E2)
        p.contains("wavve") -> Color(0xFF0051FF) to Color.White
        p.contains("kocowa") -> Color(0xFF5D3BFF) to Color.White
        p.contains("philo") -> Color(0xFF00D09C) to Color.White
        p.contains("xumo") -> Color(0xFFFFD800) to Color.Black
        p.contains("fandango") || p.contains("vudu") -> Color(0xFF0073E6) to Color.White
        p.contains("nippon") -> Color(0xFFE60012) to Color.White
        p.contains("hoopla") -> Color(0xFF0082C8) to Color.White
        p.contains("fuji") -> Color(0xFFE60012) to Color.White
        p.contains("bbc") -> Color(0xFFBB1919) to Color.White
        p.contains("tvn") -> Color(0xFFFF0033) to Color.White
        p.contains("angel") -> Color(0xFF064E3B) to Color(0xFFFDE68A)
        p.contains("plex") -> Color(0xFFE5A00D) to Color.Black
        p.contains("player") -> Color(0xFFFF5500) to Color.White
        p.contains("spectrum") -> Color(0xFF0066CC) to Color.White
        p.contains("hungama") -> Color(0xFFE91E63) to Color.White
        p.contains("gunma") -> Color(0xFF008080) to Color.White
        p.contains("color") -> Color(0xFF8E24AA) to Color.White
        p.contains("fox") -> Color(0xFF09090B) to Color.White
        p.contains("kbs") -> Color(0xFF003B7A) to Color.White
        p.contains("mbc") -> Color(0xFF0055A5) to Color.White
        p.contains("kutingg") -> Color(0xFFFF5722) to Color.White
        p.contains("youku") -> Color(0xFF0084FF) to Color.White
        p.contains("hoichoi") -> Color(0xFFE31E24) to Color.White
        p.contains("sun nxt") || p.contains("sunnxt") -> Color(0xFFE41B23) to Color.White
        p.contains("google play") || p.contains("google tv") || p.contains("play movies") -> Color(0xFF4285F4) to Color.White
        p.contains("shemaroo") -> Color(0xFFEC1C24) to Color.White
        p.contains("fubo") -> Color(0xFFFF4E00) to Color.White
        p.contains("brew") -> Color(0xFF78350F) to Color(0xFFFEF3C7)
        p.contains("tubi") -> Color(0xFFFA2E00) to Color.White
        p.contains("tencent") -> Color(0xFF0072FF) to Color.White
        p.contains("watcha") -> Color(0xFFFF0558) to Color.White
        p.contains("tokyo mx") || p.contains("tokyomx") -> Color(0xFF00A1E9) to Color.White
        p.contains("youtube") -> Color(0xFFFF0000) to Color.White
        p.contains("aha") -> Color(0xFFFF5000) to Color.White
        p.contains("epix") || p.contains("mgm") -> Color(0xFF09090B) to Color(0xFFFBBF24)
        p.contains("sonyliv") || p.contains("sony") -> Color(0xFFD97706) to Color.White
        p.contains("hotstar") -> Color(0xFF0C2044) to Color(0xFFFBBF24)
        p.contains("crunchyroll") -> Color(0xFFF97316) to Color.White
        p.contains("viki") || p.contains("rakuten") -> Color(0xFF0D9488) to Color.White
        p.contains("lionsgate") -> Color(0xFFCA8A04) to Color.White
        else -> Color(0xFF27272A) to Color.White
    }
    return OttBadgeStyle(
        label = raw,
        bg = bg,
        fg = fg,
        border = fg.copy(alpha = 0.3f)
    )
}

private val CompactPillTextStyle = TextStyle(
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

@Composable
fun MiniPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color = Color.White,
    borderColor: Color = bgColor,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.5.sp,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    letterSpacing: TextUnit = 0.2.sp,
    borderWidth: Dp = 0.5.dp,
    horizontalPadding: Dp = 6.dp,
    verticalPadding: Dp = 2.dp,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.5.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            Text(
                text = text,
                color = textColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                letterSpacing = letterSpacing,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = CompactPillTextStyle
            )
        }
    }
}

