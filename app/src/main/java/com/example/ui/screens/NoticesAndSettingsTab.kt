package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.ModalTopNotificationBanner
import com.example.ui.components.TopNotificationType
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.str

@Composable
fun NoticesTab(
    notices: List<Notice>,
    onPublishNotice: (
        title: String,
        content: String,
        isPinned: Boolean,
        notifyAdmin: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    isAdmin: Boolean = true
) {
    val topNotification = LocalTopNotification.current
    var showDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isAdmin) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { showDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_new_notice_dialog_button")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(str("new_notice"), fontWeight = FontWeight.Bold)
                }
            }
        }

        if (notices.isEmpty()) {
            EmptyGlassState(message = str("no_notices_yet"), icon = Icons.Default.Campaign)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    notices.sortedWith(compareByDescending<Notice> { it.isPinned }.thenByDescending { it.timestamp }),
                    key = { it.id }
                ) { item ->
                    GlassCard(
                        borderColor = if (item.isPinned) AmberGlow.copy(alpha = 0.5f) else Slate700,
                        backgroundColor = Slate850,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (item.isPinned) {
                                        Icon(Icons.Default.PushPin, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(16.dp))
                                    }
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                                }
                                Text(item.date, style = MaterialTheme.typography.bodySmall, color = TextSecondary, fontSize = 11.sp)
                            }
                            Text(item.content, style = MaterialTheme.typography.bodyMedium, color = Slate200, lineHeight = 20.sp)
                            Text(item.authorName, style = MaterialTheme.typography.bodySmall, color = CyanGlowLight, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var isPinned by remember { mutableStateOf(false) }
        var notifyAdmin by remember { mutableStateOf(false) }
        var isPublishing by remember { mutableStateOf(false) }
        var modalError by remember { mutableStateOf<String?>(null) }

        val noticePublishedMsg = str("notice_published")
        val enterNoticeMsg = str("error_enter_notice")

        AlertDialog(
            onDismissRequest = { if (!isPublishing) showDialog = false },
            title = { Text(str("new_notice"), color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModalTopNotificationBanner(
                        message = modalError,
                        type = TopNotificationType.ERROR,
                        onDismiss = { modalError = null }
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            modalError = null
                        },
                        enabled = !isPublishing,
                        label = { Text(str("notice_title")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_notice_title")
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(str("notice_message")) },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_notice_content")
                    )

                    Text(
                        text = str("notification_recipients"),
                        color = CyanGlowLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = { notifyAdmin = false },
                            shape = RoundedCornerShape(10.dp),
                            color = if (!notifyAdmin) CyanGlow.copy(alpha = 0.16f) else Slate850,
                            border = BorderStroke(1.dp, if (!notifyAdmin) CyanGlow else Slate700),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("notice_target_members_only")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = !notifyAdmin,
                                    onClick = { notifyAdmin = false }
                                )
                                Text(
                                    text = str("notify_members_only"),
                                    color = if (!notifyAdmin) CyanGlowLight else TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Surface(
                            onClick = { notifyAdmin = true },
                            shape = RoundedCornerShape(10.dp),
                            color = if (notifyAdmin) EmeraldGlow.copy(alpha = 0.16f) else Slate850,
                            border = BorderStroke(1.dp, if (notifyAdmin) EmeraldGlow else Slate700),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("notice_target_everyone")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = notifyAdmin,
                                    onClick = { notifyAdmin = true }
                                )
                                Text(
                                    text = str("notify_everyone_including_me"),
                                    color = if (notifyAdmin) EmeraldGlowLight else TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(checked = isPinned, onCheckedChange = { isPinned = it })
                        Text(str("pin_to_top"), color = TextPrimary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isPublishing,
                    onClick = {
                        if (title.isBlank() || content.isBlank()) {
                            modalError = enterNoticeMsg
                            topNotification.showError(enterNoticeMsg)
                        } else {
                            isPublishing = true
                            modalError = null
                            onPublishNotice(
                                title.trim(),
                                content.trim(),
                                isPinned,
                                notifyAdmin,
                                {
                                    isPublishing = false
                                    showDialog = false
                                    topNotification.showSuccess(noticePublishedMsg)
                                },
                                { err ->
                                    isPublishing = false
                                    modalError = err
                                    topNotification.showError(err)
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                    modifier = Modifier.testTag("publish_notice_button")
                ) {
                    Text(if (isPublishing) str("saving_dots") else str("publish"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isPublishing,
                    onClick = { showDialog = false }
                ) {
                    Text(str("cancel"), color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndBackupTab(
    mess: Mess?,
    members: List<MessMember> = emptyList(),
    currentUid: String = "",
    onRegenerateKey: (
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { onSuccess, _ -> onSuccess() },
    onToggleKey: (
        enabled: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, onSuccess, _ -> onSuccess() },
    onAssignMemberRole: (
        targetUid: String,
        newRole: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    onTransferOwnership: (
        targetUid: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, onSuccess, _ -> onSuccess() },
    onSignOut: () -> Unit = {}
) {
    val topNotification = LocalTopNotification.current
    val clipboard = LocalClipboardManager.current
    val langState = LocalLanguage.current

    var showRegenerateDialog by remember { mutableStateOf(false) }
    var showAdminMaintainSheet by remember { mutableStateOf(false) }
    var transferTarget by remember { mutableStateOf<MessMember?>(null) }
    var isUpdatingRole by remember { mutableStateOf(false) }
    var maintainModalError by remember { mutableStateOf<String?>(null) }

    val activeMembers = remember(members) { members.filter { it.status == "ACTIVE" } }
    val elevatedRolesCount = remember(activeMembers) {
        activeMembers.count { it.role == "ADMIN" || it.role == "CASHIER" }
    }
    val isPrimaryOwner = currentUid.isNotBlank() && (mess?.ownerUid.isNullOrBlank() || currentUid == mess?.ownerUid)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("admin_settings_screen"),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Card 1: Mess Key
        item {
            SettingsSectionGroup(title = str("mess_key")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.Default.Lock, tint = CyanGlow)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = str("join_requests"),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (mess?.secretKeyEnabled != false) str("open") else str("paused"),
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    val joiningOpenMsg = str("joining_open")
                    val joiningPausedMsg = str("joining_paused")
                    Switch(
                        checked = mess?.secretKeyEnabled ?: true,
                        onCheckedChange = { enabled ->
                            onToggleKey(
                                enabled,
                                {
                                    topNotification.showSuccess(if (enabled) joiningOpenMsg else joiningPausedMsg)
                                },
                                { err ->
                                    topNotification.showError(err)
                                }
                            )
                        },
                        modifier = Modifier.testTag("settings_secret_key_switch")
                    )
                }

                SettingsRowDivider()

                val keyText = mess?.secretKey?.takeIf { it.isNotBlank() } ?: "MESS-XXXX-YYYY"
                val copiedLabel = str("copied_to_clipboard")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable {
                            clipboard.setText(AnnotatedString(keyText))
                            topNotification.showInfo("$copiedLabel: $keyText")
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("settings_copy_key_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.Default.Key, tint = AmberGlow)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = str("secret_key"),
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = keyText,
                            color = CyanGlowLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            letterSpacing = 1.sp
                        )
                    }

                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(keyText))
                            topNotification.showInfo("$copiedLabel: $keyText")
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = str("secret_key"),
                            tint = CyanGlowLight,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = { showRegenerateDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CyanGlow.copy(alpha = 0.16f),
                            contentColor = CyanGlowLight
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("settings_regenerate_key_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(str("rotate"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Card 2: Admin Maintain (opens bottom sheet to manage Co-Admins, Cashier & Ownership Transfer)
        item {
            SettingsSectionGroup(title = str("admin_maintain")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .clickable { showAdminMaintainSheet = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_admin_maintain_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.Default.AdminPanelSettings, tint = EmeraldGlowLight)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = str("admin_maintain"),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = str("admin_maintain_sub"),
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = EmeraldGlow.copy(alpha = 0.2f),
                        modifier = Modifier.defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 7.dp)) {
                            Text(
                                text = elevatedRolesCount.toString(),
                                color = EmeraldGlowLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
            }
        }

        // Item 3: Logout Button (placed cleanly inside Settings)
        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, RoseGlow.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = RoseGlow.copy(alpha = 0.1f),
                    contentColor = RoseGlowLight
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("settings_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(str("logout"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }

    if (showRegenerateDialog) {
        val keyRotatedMsg = str("secret_key_rotated")
        AlertDialog(
            onDismissRequest = { showRegenerateDialog = false },
            title = { Text(str("rotate_key_question"), color = AmberGlow, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = str("rotate_key_desc"),
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRegenerateDialog = false
                        onRegenerateKey(
                            { topNotification.showSuccess(keyRotatedMsg) },
                            { err -> topNotification.showError(err) }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Text(str("rotate"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateDialog = false }) {
                    Text(str("cancel"), color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }

    // Bottom Sheet for Admin Maintain: Assign Co-Admins, Cashiers, or Transfer Ownership
    if (showAdminMaintainSheet) {
        val roleUpdatedMsg = str("role_updated")
        ModalBottomSheet(
            onDismissRequest = { if (!isUpdatingRole) showAdminMaintainSheet = false },
            containerColor = Slate900,
            modifier = Modifier.testTag("admin_maintain_bottom_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModalTopNotificationBanner(
                    message = maintainModalError,
                    type = TopNotificationType.ERROR,
                    onDismiss = { maintainModalError = null }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = str("admin_maintain"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                        Text(
                            text = str("co_admins_count"),
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(
                        onClick = { showAdminMaintainSheet = false },
                        modifier = Modifier.testTag("admin_maintain_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                    }
                }

                if (activeMembers.size <= 1) {
                    EmptyGlassState(
                        message = str("no_other_active_members"),
                        icon = Icons.Default.People
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .testTag("admin_maintain_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(activeMembers, key = { it.uid }) { member ->
                        val isOwner = !mess?.ownerUid.isNullOrBlank() && member.uid == mess?.ownerUid
                        val isSelf = member.uid == currentUid
                        GlassCard(
                            borderColor = when {
                                isOwner -> CyanGlow.copy(alpha = 0.5f)
                                member.role == "ADMIN" -> EmeraldGlow.copy(alpha = 0.4f)
                                member.role == "CASHIER" -> AmberGlow.copy(alpha = 0.4f)
                                else -> Slate700
                            },
                            backgroundColor = Slate850,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = member.email.ifBlank { member.phone },
                                            color = TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isOwner || member.role == "ADMIN") CyanGlow.copy(alpha = 0.18f)
                                        else if (member.role == "CASHIER") AmberGlow.copy(alpha = 0.18f)
                                        else Slate700
                                    ) {
                                        Text(
                                            text = if (isOwner) str("primary_owner_tag") else langState.translateRole(member.role),
                                            color = if (isOwner || member.role == "ADMIN") CyanGlowLight
                                            else if (member.role == "CASHIER") AmberGlow
                                            else TextSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (!isOwner && !isSelf) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RoleSelectPill(
                                            label = langState.translateRole("ADMIN"),
                                            selected = member.role == "ADMIN",
                                            accent = CyanGlowLight,
                                            enabled = !isUpdatingRole,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_maintain_role_${member.uid}_ADMIN"),
                                            onClick = {
                                                if (member.role != "ADMIN") {
                                                    isUpdatingRole = true
                                                    maintainModalError = null
                                                    onAssignMemberRole(
                                                        member.uid,
                                                        "ADMIN",
                                                        {
                                                            isUpdatingRole = false
                                                            topNotification.showSuccess(roleUpdatedMsg)
                                                        },
                                                        { err ->
                                                            isUpdatingRole = false
                                                            maintainModalError = err
                                                            topNotification.showError(err)
                                                        }
                                                    )
                                                }
                                            }
                                        )
                                        RoleSelectPill(
                                            label = langState.translateRole("CASHIER"),
                                            selected = member.role == "CASHIER",
                                            accent = AmberGlow,
                                            enabled = !isUpdatingRole,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_maintain_role_${member.uid}_CASHIER"),
                                            onClick = {
                                                if (member.role != "CASHIER") {
                                                    isUpdatingRole = true
                                                    maintainModalError = null
                                                    onAssignMemberRole(
                                                        member.uid,
                                                        "CASHIER",
                                                        {
                                                            isUpdatingRole = false
                                                            topNotification.showSuccess(roleUpdatedMsg)
                                                        },
                                                        { err ->
                                                            isUpdatingRole = false
                                                            maintainModalError = err
                                                            topNotification.showError(err)
                                                        }
                                                    )
                                                }
                                            }
                                        )
                                        RoleSelectPill(
                                            label = langState.translateRole("MEMBER"),
                                            selected = member.role != "ADMIN" && member.role != "CASHIER",
                                            accent = EmeraldGlowLight,
                                            enabled = !isUpdatingRole,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_maintain_role_${member.uid}_MEMBER"),
                                            onClick = {
                                                if (member.role != "MEMBER") {
                                                    isUpdatingRole = true
                                                    maintainModalError = null
                                                    onAssignMemberRole(
                                                        member.uid,
                                                        "MEMBER",
                                                        {
                                                            isUpdatingRole = false
                                                            topNotification.showSuccess(roleUpdatedMsg)
                                                        },
                                                        { err ->
                                                            isUpdatingRole = false
                                                            maintainModalError = err
                                                            topNotification.showError(err)
                                                        }
                                                    )
                                                }
                                            }
                                        )
                                    }

                                    if (isPrimaryOwner) {
                                        OutlinedButton(
                                            onClick = { transferTarget = member },
                                            enabled = !isUpdatingRole,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, PurpleGlowLight.copy(alpha = 0.6f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PurpleGlowLight),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                                .testTag("admin_maintain_transfer_${member.uid}")
                                        ) {
                                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = str("make_primary_admin"),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
    }

    // Confirmation Dialog for Admin Ownership Transfer
    transferTarget?.let { target ->
        val transferredMsg = str("ownership_transferred")
        AlertDialog(
            onDismissRequest = { if (!isUpdatingRole) transferTarget = null },
            containerColor = Slate900,
            title = {
                Text(str("transfer_ownership_title"), color = PurpleGlowLight, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "${target.name} ${str("transfer_ownership_desc")}",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    enabled = !isUpdatingRole,
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleGlow, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_transfer_ownership_button"),
                    onClick = {
                        isUpdatingRole = true
                        onTransferOwnership(
                            target.uid,
                            {
                                isUpdatingRole = false
                                transferTarget = null
                                showAdminMaintainSheet = false
                                topNotification.showSuccess(transferredMsg)
                            },
                            { err ->
                                isUpdatingRole = false
                                maintainModalError = err
                                topNotification.showError(err)
                            }
                        )
                    }
                ) {
                    Text(str("confirm"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUpdatingRole,
                    onClick = { transferTarget = null }
                ) {
                    Text(str("cancel"), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun MemberSettingsTab(
    mess: Mess?,
    hasPendingLeaveRequest: Boolean = false,
    onLeaveMess: (() -> Unit)? = null,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("member_settings_screen"),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SettingsSectionGroup(title = str("mess_info")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.Default.HomeWork, tint = CyanGlowLight)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mess?.name?.ifBlank { "SB-MessMate" } ?: "SB-MessMate",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        if (!mess?.address.isNullOrBlank()) {
                            Text(
                                text = mess!!.address,
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        if (onLeaveMess != null) {
            item {
                OutlinedButton(
                    onClick = onLeaveMess,
                    enabled = !hasPendingLeaveRequest,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (hasPendingLeaveRequest) Slate600 else AmberGlow.copy(alpha = 0.55f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (hasPendingLeaveRequest) Slate850 else AmberGlow.copy(alpha = 0.08f),
                        contentColor = if (hasPendingLeaveRequest) AmberGlow else AmberGlow,
                        disabledContainerColor = Slate850,
                        disabledContentColor = AmberGlow.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("submit_leave_request_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasPendingLeaveRequest) str("leave_pending_badge") else str("leave_mess"),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, RoseGlow.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = RoseGlow.copy(alpha = 0.1f),
                    contentColor = RoseGlowLight
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("settings_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(str("logout"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun RoleSelectPill(
    label: String,
    selected: Boolean,
    accent: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Slate900,
        border = BorderStroke(1.dp, if (selected) accent else Slate700),
        modifier = modifier.heightIn(min = 42.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Text(
                text = label,
                color = if (selected) accent else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = CyanGlowLight,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Slate850,
            border = BorderStroke(1.dp, Slate700.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun SettingsIconBadge(
    icon: ImageVector,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        color = Slate700.copy(alpha = 0.45f),
        modifier = Modifier.padding(start = 64.dp, end = 14.dp)
    )
}
