package com.primebox.app.pro.ui.settings.pages

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.primebox.app.pro.core.telemetry.*
import com.primebox.app.pro.data.preferences.PreferencesRepository
import com.primebox.app.pro.data.sync.supabase.SupabaseSyncManager
import com.primebox.app.pro.data.telemetry.AppCrashReporter
import com.primebox.app.pro.ui.settings.components.*
import com.primebox.app.pro.ui.theme.*
import kotlinx.coroutines.launch

private val StatusAnsweredMint = EuthopiarColors.Success
private val StatusOpenCyan = EuthopiarColors.TextWhite82
private val StatusErrorRose = EuthopiarColors.DestructiveText

/**
 * Settings -> Help & Feedback
 *
 * Monochrome Editorial Liquid Glass surface matching PrimeBox's Settings system:
 * - Guided modal forms for Bug Reports (auto-attaches device/version/plugins), Feature Requests,
 *   and Private Support Tickets.
 * - Live 2-way "My Support Tickets" inbox for signed-in Google users (receives replies sent from
 *   Discord #admin-alerts or PrimeBox Studio directly inside the app).
 * - Transparent Automatic Crash Reporting toggle with zero-PII guarantee.
 * - Live official community links hydrated from Cloudflare Worker `/ecosystem/config`.
 */
@Composable
fun HelpAndFeedbackSettingsPage(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { PreferencesRepository.getInstance(context) }
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val session by syncManager.sessionFlow.collectAsState()
    val crashReportingEnabled by prefsRepo.crashReportingEnabled.collectAsState(initial = true)

    var activeFormKind by remember { mutableStateOf<FeedbackKind?>(null) }
    var selectedTicket by remember { mutableStateOf<UserSupportTicket?>(null) }
    var tickets by remember { mutableStateOf<List<UserSupportTicket>>(emptyList()) }
    var isLoadingTickets by remember { mutableStateOf(false) }
    var ticketsError by remember { mutableStateOf<String?>(null) }
    var ecosystemLinks by remember { mutableStateOf(EcosystemLinks()) }
    var pendingCrashes by remember { mutableIntStateOf(AppCrashReporter.pendingCrashCount(context)) }
    val diagnostics = remember(context) { AppCrashReporter.collectDiagnostics(context) }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            onShowMessage("Could not open link")
        }
    }

    fun reloadTickets() {
        scope.launch {
            isLoadingTickets = true
            ticketsError = null
            val installToken = com.primebox.app.pro.data.telemetry.FeedbackInboxManager.getOrCreateInstallToken(context)
            val accessToken = if (session != null) {
                syncManager.giftClient.getValidAccessToken()
            } else null
            if (session != null && accessToken.isNullOrBlank()) {
                isLoadingTickets = false
                ticketsError = "Sign in again to refresh your reports."
                return@launch
            }
            if (!accessToken.isNullOrBlank()) {
                com.primebox.app.pro.data.telemetry.FeedbackInboxManager.claimAnonReportsIfNeeded(context, accessToken)
            }
            FeedbackHubClient.fetchMyTickets(accessToken, installToken)
                .onSuccess { list ->
                    tickets = list
                    com.primebox.app.pro.data.telemetry.FeedbackInboxManager.setUnreadCount(list.count { it.isUnread })
                    selectedTicket?.let { current ->
                        selectedTicket = list.firstOrNull { it.id == current.id } ?: current
                    }
                }
                .onFailure { err ->
                    if (session == null && (err.message?.contains("401") == true)) {
                        tickets = emptyList()
                    } else {
                        ticketsError = err.message ?: "Unable to load reports right now."
                    }
                }
            isLoadingTickets = false
        }
    }

    LaunchedEffect(Unit) {
        ecosystemLinks = FeedbackHubClient.fetchEcosystemLinks()
        pendingCrashes = AppCrashReporter.pendingCrashCount(context)
    }

    LaunchedEffect(session?.userId) {
        reloadTickets()
    }

    SettingsScaffold(
        title = "Help & Feedback",
        onBack = onBack,
        modifier = modifier,
        overlay = {
            activeFormKind?.let { kind ->
                FeedbackComposerDialog(
                    kind = kind,
                    isSignedIn = session != null,
                    diagnostics = diagnostics,
                    onDismiss = { activeFormKind = null },
                    onSubmit = { title, body, steps, contact ->
                        val installToken = com.primebox.app.pro.data.telemetry.FeedbackInboxManager.getOrCreateInstallToken(context)
                        val token = if (session != null) syncManager.giftClient.getValidAccessToken() else null
                        val req = FeedbackSubmitRequest(
                            kind = kind.wireName,
                            title = title,
                            body = body,
                            stepsToReproduce = steps.takeIf { it.isNotBlank() },
                            contactHandle = if (kind == FeedbackKind.TICKET) contact.takeIf { it.isNotBlank() } else null,
                            platform = "mobile",
                            appVersion = diagnostics.appVersion,
                            versionCode = diagnostics.versionCode,
                            deviceModel = diagnostics.deviceModel,
                            androidSdk = diagnostics.androidSdk,
                            activePlugins = diagnostics.activePlugins,
                            breadcrumbs = diagnostics.breadcrumbs,
                            installHash = diagnostics.installHash,
                        )
                        val result = FeedbackHubClient.submitFeedback(req, token, installToken)
                        result.onSuccess { resp ->
                            com.primebox.app.pro.data.telemetry.FeedbackInboxManager.recordSubmission(
                                context = context,
                                linkedToAccount = resp.linkedToAccount,
                            )
                            val toast = when (kind) {
                                FeedbackKind.BUG -> "Bug report sent (${resp.shortCode})"
                                FeedbackKind.FEATURE -> "Feature idea posted (${resp.shortCode})"
                                FeedbackKind.TICKET -> "Ticket opened (${resp.shortCode})"
                            }
                            onShowMessage(toast)
                            reloadTickets()
                        }
                        result
                    },
                )
            }

            selectedTicket?.let { ticket ->
                LaunchedEffect(ticket.id, ticket.lastAdminReplyAt, ticket.replies.size) {
                    if (ticket.isUnread) {
                        val readUpTo = listOfNotNull(
                            ticket.lastAdminReplyAt,
                            ticket.replies.lastOrNull()?.createdAt,
                        ).maxByOrNull { ts ->
                            runCatching { java.time.OffsetDateTime.parse(ts).toInstant().toEpochMilli() }
                                .getOrElse { runCatching { java.time.Instant.parse(ts).toEpochMilli() }.getOrDefault(0L) }
                        } ?: ticket.lastAdminReplyAt
                        val installToken = com.primebox.app.pro.data.telemetry.FeedbackInboxManager.getOrCreateInstallToken(context)
                        val accessToken = if (session != null) syncManager.giftClient.getValidAccessToken() else null
                        val ok = FeedbackHubClient.markTicketRead(ticket.id, readUpTo, accessToken, installToken).getOrDefault(false)
                        if (ok) {
                            val updatedList = tickets.map { if (it.id == ticket.id) it.copy(isUnread = false, userLastReadAt = readUpTo ?: it.userLastReadAt) else it }
                            tickets = updatedList
                            if (selectedTicket?.id == ticket.id) {
                                selectedTicket = updatedList.firstOrNull { it.id == ticket.id }
                            }
                            com.primebox.app.pro.data.telemetry.FeedbackInboxManager.setUnreadCount(updatedList.count { it.isUnread })
                        }
                    }
                }
                TicketConversationDialog(
                    ticket = ticket,
                    onDismiss = { selectedTicket = null },
                    onSendReply = { message ->
                        val installToken = com.primebox.app.pro.data.telemetry.FeedbackInboxManager.getOrCreateInstallToken(context)
                        val token = if (session != null) syncManager.giftClient.getValidAccessToken() else null
                        if (session != null && token.isNullOrBlank()) {
                            return@TicketConversationDialog Result.failure(IllegalStateException("Please sign in again."))
                        }
                        val res = FeedbackHubClient.replyToTicketWithStatus(ticket.id, message, token, installToken)
                        res.onSuccess { submitted ->
                            val updated = ticket.copy(
                                status = submitted.status,
                                replies = if (ticket.replies.any { it.id == submitted.reply.id }) ticket.replies else ticket.replies + submitted.reply,
                            )
                            selectedTicket = updated
                            tickets = tickets.map { if (it.id == ticket.id) updated else it }
                        }
                        res.map { it.reply }
                    },
                )
            }
        },
    ) { hazeState ->
        // Section 1: Guided Feedback & Support Forms
        OpenSettingsSectionHeader(title = "Send Feedback")

        OpenSettingsRow(
            title = "Report a Bug",
            subtitle = "Auto-attaches app version, device & active plugins — posted straight to our bug tracker",
            onClick = { activeFormKind = FeedbackKind.BUG },
            trailingContent = {
                FeedbackRowChevron(icon = Icons.Outlined.BugReport)
            },
        )

        OpenSettingsRow(
            title = "Request a Feature",
            subtitle = "Share an idea directly to Discord #feature-requests with community voting",
            onClick = { activeFormKind = FeedbackKind.FEATURE },
            trailingContent = {
                FeedbackRowChevron(icon = Icons.Outlined.Lightbulb)
            },
        )

        OpenSettingsRow(
            title = "Open Private Support Ticket",
            subtitle = if (session != null) {
                "Private 1-on-1 help for gifts, sync or billing — replies appear right here in-app"
            } else {
                "Private 1-on-1 help for gifts, sync or billing (only visible to you & PrimeBox admins)"
            },
            onClick = { activeFormKind = FeedbackKind.TICKET },
            trailingContent = {
                FeedbackRowChevron(icon = Icons.Outlined.SupportAgent)
            },
        )

        // Section 2: 2-Way In-App Reports & Tickets (Google-linked OR Device-linked)
        Spacer(modifier = Modifier.height(Dimens.spacing8))
        OpenSettingsSectionHeader(title = "My Reports & Tickets")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Dimens.spacing8),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when {
                    isLoadingTickets -> "Checking for replies…"
                    ticketsError != null -> ticketsError ?: ""
                    tickets.isEmpty() && session == null -> "Any bug, idea, or ticket sent from this phone will appear here with replies."
                    tickets.isEmpty() -> "No submissions linked to your account yet"
                    else -> {
                        val unread = tickets.count { it.isUnread }
                        if (unread > 0) "${tickets.size} submission${if (tickets.size == 1) "" else "s"} · $unread new repl${if (unread == 1) "y" else "ies"}"
                        else "${tickets.size} submission${if (tickets.size == 1) "" else "s"}"
                    }
                },
                style = AppGlassTypography.caption.copy(
                    color = if (ticketsError != null) StatusErrorRose else SettingsTokens.TextWhite54,
                ),
                modifier = Modifier.weight(1f),
            )
            SettingsPillButton(
                text = "Refresh",
                isLoading = isLoadingTickets,
                onClick = { reloadTickets() },
            )
        }

        if (tickets.isNotEmpty()) {
            tickets.forEach { item ->
                val statusLabel = feedbackStatusLabel(item.status)
                val statusColor = feedbackStatusColor(item.status)
                val kindTag = when (item.kind.lowercase()) {
                    "bug" -> "Bug"
                    "feature" -> "Feature"
                    else -> "Ticket"
                }
                val extraMeta = listOfNotNull(
                    item.customTag?.takeIf { it.isNotBlank() },
                    item.targetVersion?.takeIf { it.isNotBlank() },
                )
                val replyHint = when {
                    item.isUnread -> "New reply"
                    item.replies.isNotEmpty() -> "${item.replies.size} repl${if (item.replies.size == 1) "y" else "ies"}"
                    else -> "Tap to view"
                }
                val subtitleParts = buildList {
                    add(item.shortCode)
                    add(kindTag)
                    addAll(extraMeta)
                    add(replyHint)
                }
                OpenSettingsRow(
                    title = item.title,
                    subtitle = subtitleParts.joinToString(" · "),
                    titleBadge = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (item.isUnread) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(StatusAnsweredMint),
                                )
                            }
                            StatusDotPill(text = statusLabel, color = statusColor)
                        }
                    },
                    onClick = { selectedTicket = item },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = SettingsTokens.TextWhite42,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        } else {
            HorizontalDivider(
                thickness = SettingsTokens.HairlineWidth,
                color = SettingsTokens.HairlineDivider,
            )
        }

        // Section 3: Automatic Crash Reporting & Privacy
        Spacer(modifier = Modifier.height(Dimens.spacing8))
        OpenSettingsSectionHeader(title = "Diagnostics & Privacy")

        OpenSettingsToggleRow(
            title = "Automatic Crash Reporting",
            subtitle = "Sends anonymous stack traces and screen trail on next launch so crashes get fixed fast. Zero emails, tokens, or watch history ever leave your phone.",
            checked = crashReportingEnabled,
            onCheckedChange = { enabled ->
                AppCrashReporter.setEnabledSync(context, enabled)
                scope.launch {
                    prefsRepo.setCrashReportingEnabled(enabled)
                    if (enabled) {
                        AppCrashReporter.flushPendingAsync(context, initialDelayMs = 200L)
                    }
                }
            },
            hazeState = hazeState,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.spacing12),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsMetadataChip(
                text = if (pendingCrashes == 0) "Crash queue synced" else "$pendingCrashes pending upload",
                hazeState = hazeState,
            )
            SettingsMetadataChip(
                text = "v${diagnostics.appVersion}",
                hazeState = hazeState,
            )
        }

        // Section 4: Official Community Links (Live from /ecosystem/config)
        Spacer(modifier = Modifier.height(Dimens.spacing8))
        OpenSettingsSectionHeader(title = "Community Channels")

        OpenSettingsRow(
            title = "Discord Community",
            subtitle = "Live help, #support-hub forms, releases & Member perks",
            onClick = { openExternalUrl(ecosystemLinks.discord) },
            trailingContent = {
                FeedbackRowChevron(icon = Icons.Outlined.Forum)
            },
        )

        OpenSettingsRow(
            title = "Telegram Channel",
            subtitle = "Release drops & quick announcements (@PrimeBox)",
            onClick = { openExternalUrl(ecosystemLinks.telegram) },
            trailingContent = {
                FeedbackRowChevron(icon = Icons.Outlined.Send)
            },
        )

        OpenSettingsRow(
            title = "GitHub Issues",
            subtitle = "Public technical issue tracker & open-source changelog",
            onClick = { openExternalUrl(ecosystemLinks.githubIssues) },
            trailingContent = {
                FeedbackRowChevron(icon = Icons.Outlined.OpenInNew)
            },
        )
    }
}

private fun feedbackStatusLabel(rawStatus: String): String = when (rawStatus.lowercase()) {
    "needs_info" -> "Needs Info"
    "acknowledged" -> "Taken In"
    "in_progress" -> "In Progress"
    "planned" -> "Next Update"
    "answered" -> "Replied"
    "fixed" -> "Fixed"
    "resolved" -> "Resolved"
    "wont_fix" -> "Won't Fix"
    "closed" -> "Closed"
    else -> "Open"
}

private fun feedbackStatusColor(rawStatus: String): Color = when (rawStatus.lowercase()) {
    "answered", "fixed", "resolved" -> EuthopiarColors.Success
    "needs_info" -> EuthopiarColors.Warning
    "acknowledged", "in_progress", "planned" -> EuthopiarColors.TextWhite82
    "wont_fix", "closed" -> SettingsTokens.TextWhite54
    else -> EuthopiarColors.TextWhite82
}

@Composable
private fun FeedbackRowChevron(icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SettingsTokens.TextWhite54,
            modifier = Modifier.size(18.dp),
        )
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = SettingsTokens.TextWhite42,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun StatusDotPill(text: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .border(0.5.dp, color.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = text,
            style = AppGlassTypography.caption.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = color,
            ),
        )
    }
}

@Composable
private fun FeedbackComposerDialog(
    kind: FeedbackKind,
    isSignedIn: Boolean,
    diagnostics: com.primebox.app.pro.data.telemetry.AppDiagnosticsSnapshot,
    onDismiss: () -> Unit,
    onSubmit: suspend (title: String, body: String, steps: String, contact: String) -> Result<FeedbackSubmitResponse>,
) {
    val scope = rememberCoroutineScope()
    val isAmoled = LocalAmoledMode.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var submittedCode by remember { mutableStateOf<String?>(null) }

    val heading = when (kind) {
        FeedbackKind.BUG -> "Report a Bug"
        FeedbackKind.FEATURE -> "Request a Feature"
        FeedbackKind.TICKET -> "Open Private Support Ticket"
    }
    val titlePlaceholder = when (kind) {
        FeedbackKind.BUG -> "e.g. Player stalls when switching audio track"
        FeedbackKind.FEATURE -> "e.g. Sleep timer inside the video player"
        FeedbackKind.TICKET -> "e.g. Missing supporter badge or sync issue"
    }
    val bodyPlaceholder = when (kind) {
        FeedbackKind.BUG -> "Describe what happened and what you expected…"
        FeedbackKind.FEATURE -> "Why would this help and how should it work?"
        FeedbackKind.TICKET -> "Share details privately (only visible to you & admins)…"
    }

    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val context = LocalContext.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        com.primebox.app.pro.ui.components.IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(
                enabled = uiBlurEnabled && !isLowEnd,
                blurRadiusPx = EuthopiarDialogTokens.DefaultWindowBlurPx,
                adjustResizeOnLegacy = true,
            )
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentAlignment = Alignment.Center,
            ) {
                val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
                val spotlightBrush = remember(glassStyle, spotlightRadiusPx) {
                    EuthopiarDialogTokens.spotlightScrimBrush(glassStyle, spotlightRadiusPx, overlayDepth = 0)
                }
                Box(modifier = Modifier.fillMaxSize().background(spotlightBrush))
                val maxH = EuthopiarDialogTokens.maxDialogHeight(maxHeight, isCuratedHero = false, imeVisible = false)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EuthopiarDialogTokens.OuterMarginWide)
                        .widthIn(max = DialogSizeClass.WIDE.maxWidth)
                        .heightIn(max = maxH)
                        .euthopiarGlassCard(shape = ShapeDialog, isAmoled = isAmoled, useSpecularBrush = true, scrimBacked = true)
                        .dialogContentMorph(reduceMotion = reduceMotion)
                        .padding(EuthopiarDialogTokens.OuterMarginWide),
                ) {
            if (submittedCode != null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = StatusAnsweredMint,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Submitted · $submittedCode",
                            style = AppTypography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                                color = EuthopiarColors.TextWhite96,
                            ),
                        )
                    }
                    Text(
                        text = when (kind) {
                            FeedbackKind.BUG -> "Your bug report and device diagnostics are logged for triage and synced to Discord #bug-reports."
                            FeedbackKind.FEATURE -> "Your idea is live in Discord #feature-requests so the community can upvote it."
                            FeedbackKind.TICKET -> if (isSignedIn) {
                                "Your private ticket is with PrimeBox Support. Check My Reports & Tickets right here to see our reply."
                            } else {
                                "Your private ticket is with PrimeBox Support."
                            }
                        },
                        style = AppTypography.bodySmall.copy(color = SettingsTokens.TextWhite72),
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing4))
                    SettingsPillButton(
                        text = "Done",
                        isSolidWhite = true,
                        fillMaxWidth = true,
                        onClick = onDismiss,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                ) {
                    Text(
                        text = heading,
                        style = AppTypography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite96,
                        ),
                    )

                    if (kind != FeedbackKind.TICKET) {
                        Text(
                            text = "Posted publicly to Discord — don't include emails, tokens, or receipts. Use Private Ticket for account or billing help.",
                            style = AppGlassTypography.caption.copy(color = SettingsTokens.TextWhite54),
                        )
                    }

                    if (kind != FeedbackKind.FEATURE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(0.5.dp, SettingsTokens.HairlineDivider, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = SettingsTokens.TextWhite54,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Auto-attached: ${diagnostics.shortSummaryLabel()}",
                                style = AppGlassTypography.caption.copy(color = SettingsTokens.TextWhite72),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    GlassInputField(
                        label = "Title",
                        value = title,
                        onValueChange = { title = it.take(100); errorMsg = null },
                        placeholder = titlePlaceholder,
                        singleLine = true,
                    )

                    GlassInputField(
                        label = "Details",
                        value = body,
                        onValueChange = { body = it.take(2000); errorMsg = null },
                        placeholder = bodyPlaceholder,
                        singleLine = false,
                        minLines = 3,
                    )

                    if (kind == FeedbackKind.BUG) {
                        GlassInputField(
                            label = "Steps to Reproduce (Optional)",
                            value = steps,
                            onValueChange = { steps = it.take(1000) },
                            placeholder = "1. Open…  2. Tap…",
                            singleLine = false,
                            minLines = 2,
                        )
                    }

                    if (kind == FeedbackKind.TICKET && !isSignedIn) {
                        GlassInputField(
                            label = "Discord @handle or Email (Optional)",
                            value = contact,
                            onValueChange = { contact = it.take(100) },
                            placeholder = "How should we reach back out?",
                            singleLine = true,
                        )
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Text(
                            text = errorMsg!!,
                            style = AppGlassTypography.caption.copy(color = StatusErrorRose),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                    ) {
                        SettingsPillButton(
                            text = "Cancel",
                            enabled = !isSubmitting,
                            modifier = Modifier.weight(1f),
                            fillMaxWidth = true,
                            onClick = onDismiss,
                        )
                        SettingsPillButton(
                            text = when (kind) {
                                FeedbackKind.BUG -> "Send Bug"
                                FeedbackKind.FEATURE -> "Post Idea"
                                FeedbackKind.TICKET -> "Open Ticket"
                            },
                            isSolidWhite = true,
                            isLoading = isSubmitting,
                            enabled = !isSubmitting,
                            modifier = Modifier.weight(1f),
                            fillMaxWidth = true,
                            onClick = {
                                val t = title.trim()
                                val b = body.trim()
                                if (t.length < 3 || b.length < 5) {
                                    errorMsg = "Please add a short title and a few words describing the issue."
                                    return@SettingsPillButton
                                }
                                scope.launch {
                                    isSubmitting = true
                                    errorMsg = null
                                    onSubmit(t, b, steps.trim(), contact.trim())
                                        .onSuccess { resp -> submittedCode = resp.shortCode }
                                        .onFailure { err -> errorMsg = err.message ?: "Submission failed. Please try again." }
                                    isSubmitting = false
                                }
                            },
                        )
                    }
                }
            }
        }
            }
        }
    }
}

@Composable
private fun TicketConversationDialog(
    ticket: UserSupportTicket,
    onDismiss: () -> Unit,
    onSendReply: suspend (String) -> Result<TicketReplyItem>,
) {
    val scope = rememberCoroutineScope()
    val isAmoled = LocalAmoledMode.current
    var replyText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }

    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val context = LocalContext.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    Dialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        com.primebox.app.pro.ui.components.IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(
                enabled = uiBlurEnabled && !isLowEnd,
                blurRadiusPx = EuthopiarDialogTokens.DefaultWindowBlurPx,
                adjustResizeOnLegacy = true,
            )
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentAlignment = Alignment.Center,
            ) {
                val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
                val spotlightBrush = remember(glassStyle, spotlightRadiusPx) {
                    EuthopiarDialogTokens.spotlightScrimBrush(glassStyle, spotlightRadiusPx, overlayDepth = 0)
                }
                Box(modifier = Modifier.fillMaxSize().background(spotlightBrush))
                val maxH = EuthopiarDialogTokens.maxDialogHeight(maxHeight, isCuratedHero = true, imeVisible = false)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EuthopiarDialogTokens.OuterMarginWide)
                        .widthIn(max = DialogSizeClass.WIDE.maxWidth)
                        .heightIn(max = maxH)
                        .euthopiarGlassCard(shape = ShapeDialog, isAmoled = isAmoled, useSpecularBrush = true, scrimBacked = true)
                        .dialogContentMorph(reduceMotion = reduceMotion)
                        .padding(EuthopiarDialogTokens.OuterMarginWide),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ticket.title,
                        style = AppTypography.titleMedium.copy(
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite96,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildList {
                            add(ticket.shortCode)
                            add(feedbackStatusLabel(ticket.status))
                            ticket.customTag?.takeIf { it.isNotBlank() }?.let(::add)
                            ticket.targetVersion?.takeIf { it.isNotBlank() }?.let(::add)
                        }.joinToString(" · "),
                        style = AppGlassTypography.caption.copy(color = SettingsTokens.TextWhite54),
                    )
                }
                SettingsPillButton(text = "Close", onClick = onDismiss)
            }

            HorizontalDivider(thickness = SettingsTokens.HairlineWidth, color = SettingsTokens.HairlineDivider)

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing8),
            ) {
                ConversationBubble(
                    sender = "You",
                    message = ticket.body,
                    isAdmin = false,
                )
                ticket.replies.forEach { reply ->
                    ConversationBubble(
                        sender = if (reply.senderRole == "admin") reply.senderLabel.ifBlank { "PrimeBox Support" } else "You",
                        message = reply.message,
                        isAdmin = reply.senderRole == "admin",
                    )
                }
                if (ticket.replies.isEmpty()) {
                    Text(
                        text = "Waiting for PrimeBox Support to reply. You can add more details below anytime.",
                        style = AppGlassTypography.caption.copy(color = SettingsTokens.TextWhite54),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (ticket.status.lowercase() != "closed" && ticket.status.lowercase() != "wont_fix") {
                GlassInputField(
                    label = "Add Follow-Up",
                    value = replyText,
                    onValueChange = { replyText = it.take(1200); sendError = null },
                    placeholder = "Write a reply…",
                    singleLine = false,
                    minLines = 2,
                )
                if (!sendError.isNullOrBlank()) {
                    Text(
                        text = sendError!!,
                        style = AppGlassTypography.caption.copy(color = StatusErrorRose),
                    )
                }
                SettingsPillButton(
                    text = "Send Reply",
                    isSolidWhite = true,
                    isLoading = isSending,
                    enabled = !isSending && replyText.trim().length >= 2,
                    fillMaxWidth = true,
                    onClick = {
                        val msg = replyText.trim()
                        if (msg.length < 2) return@SettingsPillButton
                        scope.launch {
                            isSending = true
                            sendError = null
                            onSendReply(msg)
                                .onSuccess { replyText = "" }
                                .onFailure { err -> sendError = err.message ?: "Could not send reply." }
                            isSending = false
                        }
                    },
                )
            }
        }
            }
        }
    }
}

@Composable
private fun ConversationBubble(
    sender: String,
    message: String,
    isAdmin: Boolean,
) {
    val bg = if (isAdmin) StatusAnsweredMint.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.06f)
    val border = if (isAdmin) StatusAnsweredMint.copy(alpha = 0.30f) else SettingsTokens.HairlineDivider
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(0.5.dp, border, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = sender,
            style = AppGlassTypography.caption.copy(
                fontWeight = FontWeight.Medium,
                color = if (isAdmin) StatusAnsweredMint else SettingsTokens.TextWhite72,
            ),
        )
        Text(
            text = message,
            style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite96),
        )
    }
}

@Composable
private fun GlassInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    minLines: Int = 1,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = AppGlassTypography.caption.copy(
                fontWeight = FontWeight.Medium,
                color = SettingsTokens.TextWhite72,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(0.5.dp, SettingsTokens.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = AppTypography.bodySmall.copy(color = SettingsTokens.TextWhite54),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = if (singleLine) 1 else 6,
                textStyle = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite96),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
