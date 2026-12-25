package com.moviznow.admin.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.text.Html
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.ReplyAll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moviznow.admin.data.model.ReceivedEmailAttachment
import com.moviznow.admin.data.model.ReceivedEmailDetail
import com.moviznow.admin.data.model.ReceivedEmailSummary
import com.moviznow.admin.data.model.SentEmailDetail
import com.moviznow.admin.data.model.SentEmailSummary
import com.moviznow.admin.ui.theme.MovizColors
import com.moviznow.admin.ui.viewmodel.AdminUiState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private enum class EmailFolder(val label: String) {
    INBOX("Inbox"),
    SENT("Sent")
}

private enum class EmailInboxFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    ATTACHMENTS("Attachments")
}

private enum class EmailSortOption(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    STATUS("Status"),
    CORRESPONDENT("Name"),
    SUBJECT("Subject")
}

private data class SentStatusMeta(
    val key: String,
    val label: String,
    val color: Color,
    val rank: Int
)

private val SENT_STATUS_LIST = listOf(
    SentStatusMeta("opened", "Opened", MovizColors.Emerald, 1),
    SentStatusMeta("clicked", "Clicked", MovizColors.Cyan, 2),
    SentStatusMeta("delivered", "Delivered", MovizColors.Sky, 3),
    SentStatusMeta("sent", "Sent", MovizColors.Blue, 4),
    SentStatusMeta("queued", "Queued", MovizColors.Indigo, 5),
    SentStatusMeta("scheduled", "Scheduled", MovizColors.Purple, 6),
    SentStatusMeta("delivery_delayed", "Delayed", MovizColors.Amber, 7),
    SentStatusMeta("bounced", "Bounced", MovizColors.Red, 8),
    SentStatusMeta("complained", "Complained", MovizColors.Pink, 9),
    SentStatusMeta("failed", "Failed", MovizColors.Red, 10),
    SentStatusMeta("suppressed", "Suppressed", MovizColors.TextMuted, 11),
    SentStatusMeta("canceled", "Canceled", MovizColors.TextMuted, 12)
)

private val SENT_ISSUE_EVENTS = setOf("bounced", "complained", "failed", "suppressed")

private val SENT_STATUS_FILTER_KEYS = listOf(
    "all", "issues", "opened", "clicked", "delivered", "sent", "delivery_delayed", "bounced", "complained", "failed", "scheduled"
)

private fun statusMetaFor(event: String): SentStatusMeta {
    val norm = event.trim().lowercase(Locale.US)
    return SENT_STATUS_LIST.find { it.key == norm }
        ?: SentStatusMeta("sent", norm.replaceFirstChar { it.uppercase(Locale.US) }.ifBlank { "Sent" }, MovizColors.Blue, 99)
}

private data class ComposePrefill(
    val title: String = "New Email",
    val to: String = "",
    val cc: String = "",
    val bcc: String = "",
    val replyTo: String = "",
    val subject: String = "",
    val body: String = "",
    val mode: String = "text",
    val inReplyTo: String = ""
)

private fun formatEmailDate(iso: String): String {
    if (iso.isBlank()) return ""
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"
    )
    for (p in patterns) {
        runCatching {
            val sdf = SimpleDateFormat(p, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = sdf.parse(iso)
            if (parsed != null) {
                return SimpleDateFormat("MMM d, h:mm a", Locale.US).format(parsed)
            }
        }
    }
    return iso.take(16).replace('T', ' ')
}

private fun parseIsoMillis(iso: String): Long {
    if (iso.isBlank()) return 0L
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"
    )
    for (p in patterns) {
        runCatching {
            val sdf = SimpleDateFormat(p, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = sdf.parse(iso)
            if (parsed != null) return parsed.time
        }
    }
    return 0L
}

private fun formatEmailSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    if (bytes < 1024L * 1024L) return String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

private fun emailInitials(name: String): String {
    val clean = name.trim().ifBlank { "?" }
    val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    return if (parts.size >= 2) {
        "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
    } else {
        clean.take(2).uppercase(Locale.US)
    }
}

private fun formatForwardSubject(subject: String): String {
    val clean = subject.trim().ifBlank { "(No subject)" }
    return if (clean.startsWith("fwd:", ignoreCase = true) || clean.startsWith("fw:", ignoreCase = true)) {
        clean
    } else {
        "Fwd: $clean"
    }
}

private fun formatReplySubject(subject: String): String {
    val clean = subject.trim().ifBlank { "(No subject)" }
    return if (clean.startsWith("re:", ignoreCase = true)) clean else "Re: $clean"
}

private fun htmlToPlainText(rawHtml: String): String {
    if (rawHtml.isBlank()) return ""
    val stripped = rawHtml
        .replace(Regex("(?is)<(script|style|head|noscript|svg|math)[^>]*>.*?</\\1>"), " ")
    val parsed = runCatching {
        Html.fromHtml(stripped, Html.FROM_HTML_MODE_LEGACY).toString()
    }.getOrElse {
        stripped.replace(Regex("<[^>]+>"), " ")
    }
    return parsed
        .replace("\u00a0", " ")
        .replace(Regex("[ \\t]+"), " ")
        .replace(Regex(" *\\n *"), "\n")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}

private fun dedupeReplyAllCc(
    cc: List<String>,
    selfTo: List<String>,
    primaryReplyTo: String
): List<String> {
    fun extractEmail(raw: String): String {
        val m = Regex("<([^<>\\s@]+@[^<>\\s@]+)>").find(raw)
        return (m?.groupValues?.getOrNull(1) ?: raw).trim().lowercase(Locale.US)
    }
    val excluded = mutableSetOf<String>()
    if (primaryReplyTo.isNotBlank()) excluded.add(extractEmail(primaryReplyTo))
    selfTo.forEach { excluded.add(extractEmail(it)) }
    val seen = mutableSetOf<String>()
    return cc.mapNotNull { raw ->
        val clean = extractEmail(raw)
        if (clean.isBlank() || !clean.contains('@') || excluded.contains(clean) || !seen.add(clean)) {
            null
        } else {
            clean
        }
    }
}

private fun buildQuotedEmailText(
    from: String,
    to: String,
    createdAt: String,
    subject: String,
    text: String,
    html: String
): String {
    val rawPlain = text.trim().ifBlank { htmlToPlainText(html) }
    val plain = if (rawPlain.length > 40000) "${rawPlain.take(40000)}\n...(truncated)" else rawPlain
    val lines = buildList {
        add("")
        add("---------- Original message ----------")
        if (from.isNotBlank()) add("From: $from")
        if (to.isNotBlank()) add("To: $to")
        if (createdAt.isNotBlank()) add("Date: ${formatEmailDate(createdAt)}")
        if (subject.isNotBlank()) add("Subject: $subject")
        add("")
        if (plain.isNotBlank()) add(plain)
    }
    return lines.joinToString("\n")
}

private fun wrapEmailHtml(sanitizedHtml: String): String =
    """
    <!doctype html>
    <html>
      <head>
        <meta charset="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1.0" />
        <style>
          html, body {
            margin: 0;
            padding: 12px;
            background: #ffffff;
            color: #18181b;
            font-family: -apple-system, BlinkMacSystemFont, Roboto, sans-serif;
            font-size: 14px;
            line-height: 1.5;
            word-wrap: break-word;
          }
          img { max-width: 100%; height: auto; }
          table { max-width: 100%; }
          a { color: #059669; }
        </style>
      </head>
      <body>$sanitizedHtml</body>
    </html>
    """.trimIndent()

@Composable
private fun SentStatusBadge(event: String) {
    val meta = statusMetaFor(event)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = meta.color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, meta.color.copy(alpha = 0.35f))
    ) {
        Text(
            meta.label,
            color = meta.color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EmailsScreen(
    state: AdminUiState,
    onRefreshEmails: () -> Unit,
    onLoadMoreEmails: () -> Unit,
    onOpenEmail: (ReceivedEmailSummary) -> Unit,
    onCloseEmail: () -> Unit,
    onToggleRead: (String, Boolean) -> Unit,
    onOpenAttachment: (emailId: String, attachmentId: String, onUrlReady: (String) -> Unit) -> Unit,
    onSendReply: (emailId: String, to: String, cc: String, subject: String, body: String, onDone: (Boolean) -> Unit) -> Unit,
    onRefreshSent: () -> Unit,
    onLoadMoreSent: () -> Unit,
    onOpenSent: (SentEmailSummary) -> Unit,
    onCloseSent: () -> Unit,
    onSendNewEmail: (
        to: String,
        cc: String,
        bcc: String,
        replyTo: String,
        fromEmail: String,
        senderName: String,
        subject: String,
        body: String,
        mode: String,
        inReplyTo: String,
        onDone: (Boolean) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    var activeFolder by remember { mutableStateOf(EmailFolder.INBOX) }
    var search by remember { mutableStateOf("") }
    var inboxFilter by remember { mutableStateOf(EmailInboxFilter.ALL) }
    var sentStatusFilter by remember { mutableStateOf("all") }
    var sortOption by remember { mutableStateOf(EmailSortOption.NEWEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var composePrefill by remember { mutableStateOf<ComposePrefill?>(null) }

    LaunchedEffect(Unit) {
        if (state.receivedEmails.isEmpty() && !state.isLoadingReceivedEmails && state.receivedEmailsError == null) {
            onRefreshEmails()
        }
    }

    val unreadCount = remember(state.receivedEmails, state.readEmailIds) {
        state.receivedEmails.count { !state.readEmailIds.contains(it.id) }
    }

    val sentCounts = remember(state.sentEmails, state.sentEmailEventCounts) {
        if (state.sentEmails.isNotEmpty()) {
            state.sentEmails.groupingBy { it.lastEvent.lowercase(Locale.US) }.eachCount()
        } else {
            state.sentEmailEventCounts
        }
    }

    val filteredInbox = remember(state.receivedEmails, state.readEmailIds, search, inboxFilter, sortOption) {
        val q = search.trim().lowercase(Locale.US)
        val base = state.receivedEmails.filter { item ->
            when (inboxFilter) {
                EmailInboxFilter.ALL -> true
                EmailInboxFilter.UNREAD -> !state.readEmailIds.contains(item.id)
                EmailInboxFilter.ATTACHMENTS -> item.attachmentCount > 0
            } && (
                q.isBlank() ||
                    item.subject.lowercase(Locale.US).contains(q) ||
                    item.from.lowercase(Locale.US).contains(q) ||
                    item.fromName.lowercase(Locale.US).contains(q) ||
                    item.fromEmail.lowercase(Locale.US).contains(q) ||
                    item.to.any { it.lowercase(Locale.US).contains(q) }
                )
        }
        when (sortOption) {
            EmailSortOption.NEWEST, EmailSortOption.STATUS -> base.sortedByDescending { parseIsoMillis(it.createdAt) }
            EmailSortOption.OLDEST -> base.sortedBy { parseIsoMillis(it.createdAt) }
            EmailSortOption.CORRESPONDENT -> base.sortedBy {
                it.fromName.ifBlank { it.fromEmail }.lowercase(Locale.US)
            }
            EmailSortOption.SUBJECT -> base.sortedBy { it.subject.lowercase(Locale.US) }
        }
    }

    val filteredSent = remember(state.sentEmails, search, sentStatusFilter, sortOption) {
        val q = search.trim().lowercase(Locale.US)
        val base = state.sentEmails.filter { item ->
            val matchesStatus = when (sentStatusFilter) {
                "all" -> true
                "issues" -> SENT_ISSUE_EVENTS.contains(item.lastEvent.lowercase(Locale.US))
                else -> item.lastEvent.equals(sentStatusFilter, ignoreCase = true)
            }
            matchesStatus && (
                q.isBlank() ||
                    item.subject.lowercase(Locale.US).contains(q) ||
                    item.from.lowercase(Locale.US).contains(q) ||
                    item.fromEmail.lowercase(Locale.US).contains(q) ||
                    item.to.any { it.lowercase(Locale.US).contains(q) } ||
                    item.cc.any { it.lowercase(Locale.US).contains(q) } ||
                    item.lastEvent.lowercase(Locale.US).contains(q)
                )
        }
        when (sortOption) {
            EmailSortOption.NEWEST -> base.sortedByDescending { parseIsoMillis(it.createdAt) }
            EmailSortOption.OLDEST -> base.sortedBy { parseIsoMillis(it.createdAt) }
            EmailSortOption.STATUS -> base.sortedWith(
                compareBy<SentEmailSummary> { statusMetaFor(it.lastEvent).rank }
                    .thenByDescending { parseIsoMillis(it.createdAt) }
            )
            EmailSortOption.CORRESPONDENT -> base.sortedBy {
                it.to.firstOrNull().orEmpty().lowercase(Locale.US)
            }
            EmailSortOption.SUBJECT -> base.sortedBy { it.subject.lowercase(Locale.US) }
        }
    }

    val activeError = if (activeFolder == EmailFolder.INBOX) state.receivedEmailsError else state.sentEmailsError
    val activeHint = if (activeFolder == EmailFolder.INBOX) state.receivedEmailsHint else state.sentEmailsHint
    val activeLoading = if (activeFolder == EmailFolder.INBOX) state.isLoadingReceivedEmails else state.isLoadingSentEmails
    val activeDomain = if (activeFolder == EmailFolder.INBOX) state.receivedEmailsDomain else state.sentEmailsDomain

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MovizColors.BgPrimary)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MovizColors.Emerald.copy(alpha = 0.14f)
                        ) {
                            Icon(
                                Icons.Default.Email,
                                contentDescription = null,
                                tint = MovizColors.Emerald,
                                modifier = Modifier.padding(9.dp).size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Emails",
                                color = MovizColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                if (activeDomain.isNotBlank()) "Resend • @$activeDomain" else "Resend Mail Center",
                                color = MovizColors.TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = { composePrefill = ComposePrefill() },
                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Compose", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(
                            onClick = {
                                if (activeFolder == EmailFolder.INBOX) onRefreshEmails() else onRefreshSent()
                            },
                            enabled = !activeLoading,
                            modifier = Modifier.size(34.dp)
                        ) {
                            if (activeLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MovizColors.Emerald
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MovizColors.Emerald)
                            }
                        }
                    }
                }

                // Folder Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmailFolder.entries.forEach { folder ->
                        val selected = activeFolder == folder
                        val badgeCount = when (folder) {
                            EmailFolder.INBOX -> if (unreadCount > 0) "$unreadCount" else "${state.receivedEmails.size}"
                            EmailFolder.SENT -> "${state.sentEmails.size}"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MovizColors.Emerald.copy(alpha = 0.16f) else MovizColors.BgElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MovizColors.Emerald.copy(alpha = 0.5f) else MovizColors.Border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    activeFolder = folder
                                    if (folder == EmailFolder.INBOX && sortOption == EmailSortOption.STATUS) {
                                        sortOption = EmailSortOption.NEWEST
                                    }
                                    if (folder == EmailFolder.SENT && state.sentEmails.isEmpty() && !state.isLoadingSentEmails) {
                                        onRefreshSent()
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    if (folder == EmailFolder.INBOX) Icons.Default.Inbox else Icons.Default.Send,
                                    contentDescription = null,
                                    tint = if (selected) MovizColors.Emerald else MovizColors.TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    folder.label,
                                    color = if (selected) MovizColors.Emerald else MovizColors.TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (selected) MovizColors.Emerald.copy(alpha = 0.22f) else MovizColors.BgSurface
                                ) {
                                    Text(
                                        badgeCount,
                                        color = if (selected) MovizColors.Emerald else MovizColors.TextMuted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Error / Setup Banner
        if (!activeError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MovizColors.Amber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MovizColors.Amber.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MovizColors.Amber,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            activeError,
                            color = MovizColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!activeHint.isNullOrBlank()) {
                            Text(
                                activeHint,
                                color = MovizColors.TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }

        // Search + Sort Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text(
                        if (activeFolder == EmailFolder.INBOX) "Search sender, subject..." else "Search recipient, status...",
                        fontSize = 12.sp
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MovizColors.TextMuted) },
                trailingIcon = {
                    if (search.isNotBlank()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = MovizColors.TextMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MovizColors.BgSurface,
                    unfocusedContainerColor = MovizColors.BgSurface,
                    focusedBorderColor = MovizColors.Emerald,
                    unfocusedBorderColor = MovizColors.Border,
                    focusedTextColor = MovizColors.TextPrimary,
                    unfocusedTextColor = MovizColors.TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )

            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MovizColors.BgSurface,
                    border = BorderStroke(1.dp, MovizColors.Border),
                    modifier = Modifier
                        .height(52.dp)
                        .clickable { sortMenuExpanded = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Sort, contentDescription = "Sort", tint = MovizColors.Emerald, modifier = Modifier.size(16.dp))
                        Text(sortOption.label, color = MovizColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                    containerColor = MovizColors.BgSurface
                ) {
                    val options = if (activeFolder == EmailFolder.SENT) {
                        EmailSortOption.entries
                    } else {
                        EmailSortOption.entries.filterNot { it == EmailSortOption.STATUS }
                    }
                    options.forEach { opt ->
                        val label = if (opt == EmailSortOption.CORRESPONDENT) {
                            if (activeFolder == EmailFolder.INBOX) "Sender" else "Recipient"
                        } else {
                            opt.label
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    label,
                                    color = if (sortOption == opt) MovizColors.Emerald else MovizColors.TextPrimary,
                                    fontWeight = if (sortOption == opt) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                sortOption = opt
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Filter Chips
        if (activeFolder == EmailFolder.INBOX) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmailInboxFilter.entries.forEach { f ->
                    val countLabel = when (f) {
                        EmailInboxFilter.ALL -> "${f.label} (${state.receivedEmails.size})"
                        EmailInboxFilter.UNREAD -> "${f.label} ($unreadCount)"
                        EmailInboxFilter.ATTACHMENTS -> "${f.label} (${state.receivedEmails.count { it.attachmentCount > 0 }})"
                    }
                    FilterChip(
                        selected = inboxFilter == f,
                        onClick = { inboxFilter = f },
                        label = { Text(countLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MovizColors.Emerald.copy(alpha = 0.2f),
                            selectedLabelColor = MovizColors.Emerald,
                            containerColor = MovizColors.BgSurface,
                            labelColor = MovizColors.TextSecondary
                        )
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SENT_STATUS_FILTER_KEYS.forEach { key ->
                    val count = when (key) {
                        "all" -> state.sentEmails.size
                        "issues" -> state.sentEmails.count { SENT_ISSUE_EVENTS.contains(it.lastEvent.lowercase(Locale.US)) }
                        else -> sentCounts[key] ?: 0
                    }
                    val meta = if (key == "all" || key == "issues") null else statusMetaFor(key)
                    val labelText = when (key) {
                        "all" -> "All"
                        "issues" -> "Issues"
                        else -> meta?.label ?: key
                    }
                    val selected = sentStatusFilter == key
                    val activeColor = when (key) {
                        "issues" -> MovizColors.Red
                        "all" -> MovizColors.Emerald
                        else -> meta?.color ?: MovizColors.Emerald
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { sentStatusFilter = key },
                        label = {
                            Text(
                                "$labelText ($count)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeColor.copy(alpha = 0.2f),
                            selectedLabelColor = activeColor,
                            containerColor = MovizColors.BgSurface,
                            labelColor = MovizColors.TextSecondary
                        )
                    )
                }
            }
        }

        // Folder Content List
        if (activeFolder == EmailFolder.INBOX) {
            if (state.isLoadingReceivedEmails && state.receivedEmails.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = MovizColors.Emerald)
                        Text("Loading inbox from Resend...", color = MovizColors.TextMuted, fontSize = 12.sp)
                    }
                }
            } else if (filteredInbox.isEmpty()) {
                EmptyEmailsBox(
                    title = if (state.receivedEmails.isEmpty()) "No received emails yet" else "No matching inbox emails",
                    subtitle = if (state.receivedEmails.isEmpty()) {
                        "Messages sent to your Resend receiving domain will appear here."
                    } else {
                        "Try clearing your search or switching filters."
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredInbox, key = { it.id }) { email ->
                        val isRead = state.readEmailIds.contains(email.id)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(
                                1.dp,
                                if (!isRead) MovizColors.Emerald.copy(alpha = 0.45f) else MovizColors.Border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenEmail(email) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (!isRead) MovizColors.Emerald.copy(alpha = 0.16f)
                                            else MovizColors.BgElevated
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        emailInitials(email.fromName.ifBlank { email.fromEmail }),
                                        color = if (!isRead) MovizColors.Emerald else MovizColors.TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (!isRead) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(MovizColors.Emerald)
                                                )
                                            }
                                            Text(
                                                email.fromName.ifBlank { email.fromEmail.ifBlank { "Unknown" } },
                                                color = if (!isRead) MovizColors.TextPrimary else MovizColors.TextSecondary,
                                                fontWeight = if (!isRead) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            formatEmailDate(email.createdAt),
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }

                                    Text(
                                        email.subject.ifBlank { "(No subject)" },
                                        color = if (!isRead) MovizColors.TextPrimary else MovizColors.TextSecondary,
                                        fontWeight = if (!isRead) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "To: ${email.to.joinToString(", ").ifBlank { "—" }}",
                                            color = MovizColors.TextMuted,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (email.attachmentCount > 0) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.AttachFile,
                                                    contentDescription = "Attachments",
                                                    tint = MovizColors.TextMuted,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    "${email.attachmentCount}",
                                                    color = MovizColors.TextMuted,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.receivedEmailsHasMore) {
                        item(key = "load_more_inbox") {
                            OutlinedButton(
                                onClick = onLoadMoreEmails,
                                enabled = !state.isLoadingMoreReceivedEmails,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                if (state.isLoadingMoreReceivedEmails) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Load older inbox emails", fontSize = 12.sp, color = MovizColors.Emerald)
                            }
                        }
                    }
                }
            }
        } else {
            if (state.isLoadingSentEmails && state.sentEmails.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = MovizColors.Emerald)
                        Text("Loading sent emails from Resend...", color = MovizColors.TextMuted, fontSize = 12.sp)
                    }
                }
            } else if (filteredSent.isEmpty()) {
                EmptyEmailsBox(
                    title = if (state.sentEmails.isEmpty()) "No sent emails yet" else "No matching sent emails",
                    subtitle = if (state.sentEmails.isEmpty()) {
                        "Tap Compose to send an email via Resend."
                    } else {
                        "Try clearing your search or selecting another delivery status."
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredSent, key = { it.id }) { email ->
                        val meta = statusMetaFor(email.lastEvent)
                        val recipientLabel = email.to.joinToString(", ").ifBlank { "No recipient" }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.BgSurface,
                            border = BorderStroke(1.dp, MovizColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSent(email) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(meta.color.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        emailInitials(recipientLabel),
                                        color = meta.color,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "To: $recipientLabel",
                                            color = MovizColors.TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            formatEmailDate(email.createdAt),
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }

                                    Text(
                                        email.subject.ifBlank { "(No subject)" },
                                        color = MovizColors.TextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SentStatusBadge(email.lastEvent)
                                        Text(
                                            email.fromEmail.ifBlank { email.from },
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.sentEmailsHasMore) {
                        item(key = "load_more_sent") {
                            OutlinedButton(
                                onClick = onLoadMoreSent,
                                enabled = !state.isLoadingMoreSentEmails,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                if (state.isLoadingMoreSentEmails) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Load older sent emails", fontSize = 12.sp, color = MovizColors.Emerald)
                            }
                        }
                    }
                }
            }
        }
    }

    // Inbox Detail Dialog
    state.selectedReceivedEmail?.let { detail ->
        InboxEmailDetailDialog(
            detail = detail,
            isLoadingDetail = state.isLoadingEmailDetail,
            isRead = state.readEmailIds.contains(detail.id),
            isSendingReply = state.isSendingEmailReply,
            onDismiss = onCloseEmail,
            onToggleRead = { onToggleRead(detail.id, !state.readEmailIds.contains(detail.id)) },
            onOpenAttachment = { att ->
                onOpenAttachment(detail.id, att.id) { safeUrl ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                    }
                }
            },
            onForward = {
                onCloseEmail()
                composePrefill = ComposePrefill(
                    title = "Forward Email",
                    subject = formatForwardSubject(detail.subject),
                    body = buildQuotedEmailText(
                        from = detail.from.ifBlank { detail.fromEmail },
                        to = detail.to.joinToString(", "),
                        createdAt = detail.createdAt,
                        subject = detail.subject,
                        text = detail.text,
                        html = detail.html
                    )
                )
            },
            onSendReply = { to, cc, subject, body, onDone ->
                onSendReply(detail.id, to, cc, subject, body, onDone)
            }
        )
    }

    // Sent Detail Dialog
    state.selectedSentEmail?.let { detail ->
        SentEmailDetailDialog(
            detail = detail,
            isLoadingDetail = state.isLoadingSentEmailDetail,
            onDismiss = onCloseSent,
            onResendOrFollowUp = {
                onCloseSent()
                composePrefill = ComposePrefill(
                    title = "Follow Up",
                    to = detail.to.joinToString(", "),
                    cc = detail.cc.joinToString(", "),
                    subject = formatReplySubject(detail.subject),
                    inReplyTo = detail.messageId,
                    body = buildQuotedEmailText(
                        from = detail.from.ifBlank { detail.fromEmail },
                        to = detail.to.joinToString(", "),
                        createdAt = detail.createdAt,
                        subject = detail.subject,
                        text = detail.text,
                        html = detail.html
                    )
                )
            },
            onForward = {
                onCloseSent()
                composePrefill = ComposePrefill(
                    title = "Forward Email",
                    subject = formatForwardSubject(detail.subject),
                    body = buildQuotedEmailText(
                        from = detail.from.ifBlank { detail.fromEmail },
                        to = detail.to.joinToString(", "),
                        createdAt = detail.createdAt,
                        subject = detail.subject,
                        text = detail.text,
                        html = detail.html
                    )
                )
            }
        )
    }

    // Compose Dialog
    composePrefill?.let { prefill ->
        ComposeEmailDialog(
            prefill = prefill,
            defaultFromEmail = state.sentEmailsSenderEmail,
            isSending = state.isSendingNewEmail,
            onDismiss = { composePrefill = null },
            onSend = { to, cc, bcc, replyTo, fromEmail, senderName, subject, body, mode, inReplyTo ->
                onSendNewEmail(to, cc, bcc, replyTo, fromEmail, senderName, subject, body, mode, inReplyTo) { ok ->
                    if (ok) {
                        composePrefill = null
                        activeFolder = EmailFolder.SENT
                    }
                }
            }
        )
    }
}

@Composable
private fun EmptyEmailsBox(title: String, subtitle: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                Icons.Default.Email,
                contentDescription = null,
                tint = MovizColors.TextMuted.copy(alpha = 0.5f),
                modifier = Modifier.size(40.dp)
            )
            Text(title, color = MovizColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = MovizColors.TextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun EnvelopeCard(
    from: String,
    to: List<String>,
    cc: List<String>,
    bcc: List<String>,
    replyTo: List<String>,
    createdAt: String,
    scheduledAt: String? = null,
    messageId: String = "",
    statusEvent: String? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showMoreHeaders by remember { mutableStateOf(false) }
    val hasExtra = cc.isNotEmpty() || bcc.isNotEmpty() || replyTo.isNotEmpty() || messageId.isNotBlank() || !scheduledAt.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MovizColors.BgElevated,
        border = BorderStroke(1.dp, MovizColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "From: ${from.ifBlank { "—" }}",
                    color = MovizColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                if (!statusEvent.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    SentStatusBadge(statusEvent)
                }
            }
            Text(
                "To: ${to.joinToString(", ").ifBlank { "—" }}",
                color = MovizColors.TextSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(formatEmailDate(createdAt), color = MovizColors.TextMuted, fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(from.ifBlank { to.joinToString(", ") }))
                            Toast.makeText(context, "Email address copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Copy address",
                            tint = MovizColors.TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (hasExtra) {
                        IconButton(
                            onClick = { showMoreHeaders = !showMoreHeaders },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                if (showMoreHeaders) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle details",
                                tint = MovizColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            if (showMoreHeaders) {
                HorizontalDivider(color = MovizColors.BorderMuted, modifier = Modifier.padding(vertical = 2.dp))
                if (cc.isNotEmpty()) {
                    Text("Cc: ${cc.joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                if (bcc.isNotEmpty()) {
                    Text("Bcc: ${bcc.joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                if (replyTo.isNotEmpty()) {
                    Text("Reply-To: ${replyTo.joinToString(", ")}", color = MovizColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                if (!scheduledAt.isNullOrBlank()) {
                    Text("Scheduled: ${formatEmailDate(scheduledAt)}", color = MovizColors.Purple, fontSize = 10.sp)
                }
                if (messageId.isNotBlank()) {
                    Text("Message-ID: $messageId", color = MovizColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmailBodyViewer(
    html: String,
    text: String,
    hasHtml: Boolean,
    isLoadingDetail: Boolean,
    resetKey: String
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showHtml by remember(resetKey, hasHtml) { mutableStateOf(hasHtml) }
    var expanded by remember(resetKey) { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasHtml) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showHtml,
                    onClick = { showHtml = true },
                    leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Safe HTML", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = !showHtml,
                    onClick = { showHtml = false },
                    leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Plain Text", fontSize = 11.sp) }
                )
            }
        } else {
            Spacer(Modifier.width(1.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (text.isNotBlank() || html.isNotBlank()) {
                IconButton(
                    onClick = {
                        val plain = text.ifBlank { htmlToPlainText(html) }
                        clipboard.setText(AnnotatedString(plain))
                        Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Copy text",
                        tint = MovizColors.TextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            if (hasHtml && showHtml) {
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        if (expanded) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Expand preview",
                        tint = MovizColors.TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }

    if (isLoadingDetail) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MovizColors.Emerald)
        }
    } else if (showHtml && hasHtml) {
        val minH = if (expanded) 440.dp else 240.dp
        val maxH = if (expanded) 720.dp else 400.dp
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MovizColors.Border),
            modifier = Modifier.fillMaxWidth().heightIn(min = minH, max = maxH)
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.domStorageEnabled = false
                        settings.setSupportMultipleWindows(false)
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                if (uri.scheme == "https" || uri.scheme == "http" || uri.scheme == "mailto") {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                }
                                return true
                            }
                        }
                    }
                },
                update = { wv ->
                    wv.loadDataWithBaseURL(
                        null,
                        wrapEmailHtml(html),
                        "text/html",
                        "UTF-8",
                        null
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = minH, max = maxH)
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MovizColors.BgPrimary,
            border = BorderStroke(1.dp, MovizColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text.ifBlank { "(No text content)" },
                color = MovizColors.TextPrimary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun InboxEmailDetailDialog(
    detail: ReceivedEmailDetail,
    isLoadingDetail: Boolean,
    isRead: Boolean,
    isSendingReply: Boolean,
    onDismiss: () -> Unit,
    onToggleRead: () -> Unit,
    onOpenAttachment: (ReceivedEmailAttachment) -> Unit,
    onForward: () -> Unit,
    onSendReply: (to: String, cc: String, subject: String, body: String, onDone: (Boolean) -> Unit) -> Unit
) {
    var showReply by remember(detail.id) { mutableStateOf(false) }
    var includeQuote by remember(detail.id) { mutableStateOf(true) }
    var replyTo by remember(detail.id, detail.suggestedReplyTo) {
        mutableStateOf(detail.suggestedReplyTo.ifBlank { detail.fromEmail })
    }
    var replyCc by remember(detail.id) { mutableStateOf("") }
    var replySubject by remember(detail.id, detail.subject) {
        mutableStateOf(formatReplySubject(detail.subject))
    }
    var replyBody by remember(detail.id) { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        detail.subject.ifBlank { "(No subject)" },
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleRead) {
                            Icon(
                                if (isRead) Icons.Default.MarkEmailUnread else Icons.Default.MarkEmailRead,
                                contentDescription = if (isRead) "Mark unread" else "Mark read",
                                tint = MovizColors.TextSecondary
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                        }
                    }
                }
                HorizontalDivider(color = MovizColors.Border)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnvelopeCard(
                        from = detail.from.ifBlank { detail.fromEmail },
                        to = detail.to,
                        cc = detail.cc,
                        bcc = emptyList(),
                        replyTo = detail.replyTo,
                        createdAt = detail.createdAt,
                        messageId = detail.messageId
                    )

                    EmailBodyViewer(
                        html = detail.html,
                        text = detail.text,
                        hasHtml = detail.hasHtml,
                        isLoadingDetail = isLoadingDetail,
                        resetKey = detail.id
                    )

                    if (detail.attachments.isNotEmpty()) {
                        Text(
                            "ATTACHMENTS (${detail.attachments.size})",
                            color = MovizColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        detail.attachments.forEach { att ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MovizColors.BgElevated,
                                border = BorderStroke(1.dp, MovizColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAttachment(att) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            att.filename,
                                            color = MovizColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${formatEmailSize(att.size)} • ${att.contentType}",
                                            color = MovizColors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = "Open attachment",
                                        tint = MovizColors.Emerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (showReply) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MovizColors.Emerald.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, MovizColors.Emerald.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Reply via Resend",
                                    color = MovizColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                OutlinedTextField(
                                    value = replyTo,
                                    onValueChange = { replyTo = it },
                                    label = { Text("To") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = replyCc,
                                    onValueChange = { replyCc = it },
                                    label = { Text("Cc (optional, comma-separated)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = replySubject,
                                    onValueChange = { replySubject = it },
                                    label = { Text("Subject") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = replyBody,
                                    onValueChange = { replyBody = it },
                                    label = { Text("Message") },
                                    minLines = 4,
                                    maxLines = 8,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Switch(checked = includeQuote, onCheckedChange = { includeQuote = it })
                                        Text("Include quoted original message", color = MovizColors.TextSecondary, fontSize = 11.sp)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = { showReply = false }) {
                                            Text("Cancel", color = MovizColors.TextSecondary)
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Button(
                                            enabled = !isSendingReply && replyTo.isNotBlank() && replyBody.isNotBlank(),
                                            onClick = {
                                                val finalBody = if (includeQuote) {
                                                    replyBody.trim() + "\n" + buildQuotedEmailText(
                                                        from = detail.from.ifBlank { detail.fromEmail },
                                                        to = detail.to.joinToString(", "),
                                                        createdAt = detail.createdAt,
                                                        subject = detail.subject,
                                                        text = detail.text,
                                                        html = detail.html
                                                    )
                                                } else replyBody.trim()
                                                onSendReply(replyTo.trim(), replyCc.trim(), replySubject.trim(), finalBody) { ok ->
                                                    if (ok) {
                                                        replyBody = ""
                                                        showReply = false
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald)
                                        ) {
                                            if (isSendingReply) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color.White
                                                )
                                            } else {
                                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text("Send", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onForward, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Default.Forward, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Forward", fontSize = 12.sp)
                    }
                    val replyAllCc = remember(detail.cc, detail.to, detail.suggestedReplyTo, detail.fromEmail) {
                        dedupeReplyAllCc(
                            cc = detail.cc,
                            selfTo = detail.to,
                            primaryReplyTo = detail.suggestedReplyTo.ifBlank { detail.fromEmail }
                        )
                    }
                    if (replyAllCc.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                replyCc = replyAllCc.joinToString(", ")
                                showReply = true
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.ReplyAll, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reply All", fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = { showReply = !showReply },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Reply, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showReply) "Hide Reply" else "Reply", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SentEmailDetailDialog(
    detail: SentEmailDetail,
    isLoadingDetail: Boolean,
    onDismiss: () -> Unit,
    onResendOrFollowUp: () -> Unit,
    onForward: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        detail.subject.ifBlank { "(No subject)" },
                        color = MovizColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }
                HorizontalDivider(color = MovizColors.Border)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnvelopeCard(
                        from = detail.from.ifBlank { detail.fromEmail },
                        to = detail.to,
                        cc = detail.cc,
                        bcc = detail.bcc,
                        replyTo = detail.replyTo,
                        createdAt = detail.createdAt,
                        scheduledAt = detail.scheduledAt,
                        messageId = detail.messageId,
                        statusEvent = detail.lastEvent
                    )

                    EmailBodyViewer(
                        html = detail.html,
                        text = detail.text,
                        hasHtml = detail.hasHtml,
                        isLoadingDetail = isLoadingDetail,
                        resetKey = detail.id
                    )
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onForward, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Default.Forward, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Forward", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onResendOrFollowUp,
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Reply, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Follow Up", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposeEmailDialog(
    prefill: ComposePrefill,
    defaultFromEmail: String,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onSend: (
        to: String,
        cc: String,
        bcc: String,
        replyTo: String,
        fromEmail: String,
        senderName: String,
        subject: String,
        body: String,
        mode: String,
        inReplyTo: String
    ) -> Unit
) {
    var senderName by remember { mutableStateOf("MovizNow") }
    var fromEmail by remember(defaultFromEmail) { mutableStateOf(defaultFromEmail) }
    var to by remember(prefill) { mutableStateOf(prefill.to) }
    var cc by remember(prefill) { mutableStateOf(prefill.cc) }
    var bcc by remember(prefill) { mutableStateOf(prefill.bcc) }
    var replyTo by remember(prefill) { mutableStateOf(prefill.replyTo) }
    var showExtras by remember(prefill) { mutableStateOf(prefill.cc.isNotBlank() || prefill.bcc.isNotBlank() || prefill.replyTo.isNotBlank()) }
    var subject by remember(prefill) { mutableStateOf(prefill.subject) }
    var body by remember(prefill) { mutableStateOf(prefill.body) }
    var mode by remember(prefill) { mutableStateOf(prefill.mode) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MovizColors.BgSurface,
            border = BorderStroke(1.dp, MovizColors.Border),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = MovizColors.Emerald, modifier = Modifier.size(18.dp))
                        Text(prefill.title, color = MovizColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MovizColors.TextSecondary)
                    }
                }
                HorizontalDivider(color = MovizColors.Border)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!validationError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MovizColors.Red.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MovizColors.Red.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                validationError.orEmpty(),
                                color = MovizColors.Red,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = senderName,
                            onValueChange = { senderName = it },
                            label = { Text("From Name", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fromEmail,
                            onValueChange = { fromEmail = it },
                            label = { Text("From Email", fontSize = 11.sp) },
                            placeholder = { Text("contactus@...", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    OutlinedTextField(
                        value = to,
                        onValueChange = { to = it },
                        label = { Text("To (comma-separated)") },
                        placeholder = { Text("user@example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    TextButton(
                        onClick = { showExtras = !showExtras },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            if (showExtras) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MovizColors.Emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (showExtras) "Hide Cc / Bcc / Reply-To" else "Add Cc / Bcc / Reply-To",
                            color = MovizColors.Emerald,
                            fontSize = 12.sp
                        )
                    }

                    if (showExtras) {
                        OutlinedTextField(
                            value = cc,
                            onValueChange = { cc = it },
                            label = { Text("Cc (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bcc,
                            onValueChange = { bcc = it },
                            label = { Text("Bcc (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = replyTo,
                            onValueChange = { replyTo = it },
                            label = { Text("Reply-To (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mode == "text",
                            onClick = { mode = "text" },
                            leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text("Plain Text", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = mode == "html",
                            onClick = { mode = "html" },
                            leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text("HTML", fontSize = 12.sp) }
                        )
                    }

                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(if (mode == "html") "HTML Message" else "Message") },
                        minLines = 8,
                        maxLines = 16,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider(color = MovizColors.Border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = MovizColors.TextSecondary)
                    }
                    Button(
                        enabled = !isSending,
                        onClick = {
                            when {
                                to.isBlank() -> validationError = "Please enter at least one recipient email."
                                subject.isBlank() -> validationError = "Please enter an email subject."
                                body.isBlank() -> validationError = "Message body cannot be empty."
                                else -> {
                                    validationError = null
                                    onSend(
                                        to.trim(),
                                        cc.trim(),
                                        bcc.trim(),
                                        replyTo.trim(),
                                        fromEmail.trim(),
                                        senderName.trim(),
                                        subject.trim(),
                                        body,
                                        mode,
                                        prefill.inReplyTo
                                    )
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MovizColors.Emerald),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSending) "Sending..." else "Send Email", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
