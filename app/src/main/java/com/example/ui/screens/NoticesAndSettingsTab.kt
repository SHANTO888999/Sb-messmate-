package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.example.data.network.BackendService
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.LocalLanguage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NoticesTab(
    notices: List<Notice>,
    onPublishNotice: (title: String, content: String, isPinned: Boolean) -> Unit,
    isAdmin: Boolean = true
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Notice Board", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Official announcements & mess updates", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            if (isAdmin) {
                Button(
                    onClick = { showDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Notice", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (notices.isEmpty()) {
            EmptyGlassState(message = "No notices posted yet.", icon = Icons.Default.Campaign)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(notices.sortedByDescending { it.isPinned }, key = { it.id }) { item ->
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
                                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = AmberGlow, modifier = Modifier.size(16.dp))
                                    }
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                                }
                                Text(item.date, style = MaterialTheme.typography.bodySmall, color = TextSecondary, fontSize = 11.sp)
                            }
                            Text(item.content, style = MaterialTheme.typography.bodyMedium, color = Slate200, lineHeight = 20.sp)
                            Text("Posted by: ${item.authorName}", style = MaterialTheme.typography.bodySmall, color = CyanGlowLight, fontSize = 11.sp)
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

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Publish Mess Notice", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Notice Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Announcement Content") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(checked = isPinned, onCheckedChange = { isPinned = it })
                        Text("Pin to top of Notice Board", color = TextPrimary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && content.isNotBlank()) {
                            onPublishNotice(title, content, isPinned)
                            showDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Text("Publish", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }
}

@Composable
fun SettingsAndBackupTab(
    mess: Mess?,
    onRegenerateKey: () -> Unit,
    onToggleKey: (Boolean) -> Unit,
    onCreateBackup: ((BackupRecord) -> Unit) -> Unit,
    auditLogs: List<AuditLog>,
    backups: List<BackupRecord>
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val backendService = remember { BackendService() }
    val langState = LocalLanguage.current
    val isBengali = langState.currentLanguage == AppLanguage.BENGALI

    var isSendingTestEmail by remember { mutableStateOf(false) }
    var testEmailResult by remember { mutableStateOf<String?>(null) }
    var showSetupGuideDialog by remember { mutableStateOf(false) }
    var showRegenerateDialog by remember { mutableStateOf(false) }
    var showBackupsDialog by remember { mutableStateOf(false) }
    var showAuditLogsDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Mess Overview Summary Banner
        item {
            GlassCard(
                borderColor = CyanGlow.copy(alpha = 0.35f),
                backgroundColor = Slate850,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyanGlow.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = CyanGlowLight,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = mess?.name?.ifBlank { "SB-MessMate" } ?: "SB-MessMate",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${mess?.ownerName ?: "Admin"} • ${mess?.memberLimit ?: 20} Member Capacity",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldGlow.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = mess?.status ?: "ACTIVE",
                            color = EmeraldGlowLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Section 1: Access & Security
        item {
            SettingsSectionGroup(title = "ACCESS & SECURITY") {
                // Row: Enable / Disable Secret Key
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
                            text = "Secret Key Entry Gate",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (mess?.secretKeyEnabled != false) "Members can submit join requests" else "New join requests paused",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = mess?.secretKeyEnabled ?: true,
                        onCheckedChange = { onToggleKey(it) },
                        modifier = Modifier.testTag("settings_secret_key_switch")
                    )
                }

                SettingsRowDivider()

                // Row: Mess Secret Key + Copy + Regenerate
                val keyText = mess?.secretKey?.takeIf { it.isNotBlank() } ?: "MESS-XXXX-YYYY"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable {
                            clipboard.setText(AnnotatedString(keyText))
                            Toast.makeText(context, "Secret Key copied: $keyText", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("settings_copy_key_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.Default.Key, tint = AmberGlow)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Mess Secret Key",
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
                        Text(
                            text = "Tap row to copy key",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }

                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(keyText))
                            Toast.makeText(context, "Copied $keyText", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Secret Key",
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
                            .heightIn(min = 40.dp)
                            .testTag("settings_regenerate_key_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Rotate", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Section 2: Email & OTP Delivery
        item {
            SettingsSectionGroup(title = "EMAIL & OTP DELIVERY") {
                // Status row
                SettingsInfoRow(
                    icon = Icons.Default.MarkEmailRead,
                    iconTint = EmeraldGlow,
                    title = "Transactional Mailer",
                    subtitle = "Resend API • SendGrid • Gmail SMTP",
                    badgeText = "LIVE",
                    badgeColor = EmeraldGlow
                )

                SettingsRowDivider()

                // Send Test Email row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable(enabled = !isSendingTestEmail) {
                            val targetEmail = mess?.ownerEmail?.takeIf { it.isNotBlank() } ?: "test@gmail.com"
                            isSendingTestEmail = true
                            testEmailResult = null
                            coroutineScope.launch {
                                val res = backendService.sendEmailOtp(
                                    email = targetEmail,
                                    name = mess?.ownerName ?: "Manager",
                                    purpose = "ADMIN_REGISTER",
                                    messName = mess?.name
                                )
                                isSendingTestEmail = false
                                testEmailResult = res.message
                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("settings_send_test_email"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.AutoMirrored.Filled.Send, tint = CyanGlow)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Send Test Verification Email",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = testEmailResult ?: "Dispatch test OTP to ${mess?.ownerEmail ?: "admin email"}",
                            color = if (testEmailResult != null) CyanGlowLight else TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSendingTestEmail) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = CyanGlow
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }
                }

                SettingsRowDivider()

                // API Config Guide row
                SettingsActionRow(
                    icon = Icons.Default.Code,
                    iconTint = PurpleGlow,
                    title = "Backend Email Config Guide",
                    subtitle = "Resend secret & SMTP App Password setup",
                    testTag = "settings_email_guide_button",
                    onClick = { showSetupGuideDialog = true }
                )
            }
        }

        // Section 3: Data, Backup & Logs
        item {
            SettingsSectionGroup(title = "DATA, BACKUP & AUDIT") {
                // Create Recovery Snapshot
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable {
                            onCreateBackup { b ->
                                Toast.makeText(context, "Snapshot #${b.id} saved!", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("settings_backup_now_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.Default.Backup, tint = EmeraldGlow)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Create Recovery Snapshot",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Save immutable mess ledger & member state",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldGlow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Backup",
                            color = EmeraldGlowLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                SettingsRowDivider()

                // Saved Backups History
                SettingsActionRow(
                    icon = Icons.Default.History,
                    iconTint = CyanGlow,
                    title = "Saved Backup Snapshots",
                    subtitle = if (backups.isEmpty()) "No snapshots created yet" else "Latest: ${backups.first().id}",
                    trailingBadge = backups.size.toString(),
                    trailingBadgeColor = EmeraldGlow,
                    testTag = "settings_backups_history_button",
                    onClick = { showBackupsDialog = true }
                )

                SettingsRowDivider()

                // System Audit Trail
                SettingsActionRow(
                    icon = Icons.AutoMirrored.Filled.FactCheck,
                    iconTint = AmberGlow,
                    title = "System Audit Logs",
                    subtitle = "View approvals, edits, deletions & security events",
                    trailingBadge = auditLogs.size.toString(),
                    trailingBadgeColor = AmberGlow,
                    testTag = "settings_audit_logs_button",
                    onClick = { showAuditLogsDialog = true }
                )
            }
        }

        // Section 4: App Preferences
        item {
            SettingsSectionGroup(title = "PREFERENCES") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable { langState.toggle() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("settings_language_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(icon = Icons.Default.Language, tint = AmberGlow)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Language",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (isBengali) "বাংলা সক্রিয় (ট্যাপ করে পরিবর্তন করুন)" else "English Active (Tap to switch)",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CyanGlow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (isBengali) "বাংলা" else "EN",
                            color = CyanGlowLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }

    // Regenerate Secret Key Confirmation Dialog
    if (showRegenerateDialog) {
        AlertDialog(
            onDismissRequest = { showRegenerateDialog = false },
            title = { Text("Rotate Mess Secret Key?", color = AmberGlow, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Generating a new key will invalidate the previous key for new member join requests. Share the updated key with invited members.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRegenerateKey()
                        showRegenerateDialog = false
                        Toast.makeText(context, "New Mess Secret Key generated.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Text("Regenerate Key", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }

    // Email API Setup Guide Dialog
    if (showSetupGuideDialog) {
        AlertDialog(
            onDismissRequest = { showSetupGuideDialog = false },
            title = { Text("Email Delivery Setup Guide", color = CyanGlowLight, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Preferred: Sign up at resend.com and generate an API key.", color = TextPrimary, fontSize = 13.sp)
                    Text("2. Configure RESEND_API_KEY in Cloud Functions Secrets:", color = TextPrimary, fontSize = 13.sp)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Slate950,
                        border = BorderStroke(1.dp, Slate700),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "firebase functions:secrets:set RESEND_API_KEY",
                            color = CyanGlowLight,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = "3. Alternative: Use Gmail SMTP with a 16-character App Password (myaccount.google.com/apppasswords).",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showSetupGuideDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Text("Got It", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Slate900
        )
    }

    // Backup Snapshots Modal Dialog
    if (showBackupsDialog) {
        AlertDialog(
            onDismissRequest = { showBackupsDialog = false },
            title = { Text("Saved Backup Snapshots (${backups.size})", color = EmeraldGlowLight, fontWeight = FontWeight.Bold) },
            text = {
                if (backups.isEmpty()) {
                    Text("No snapshots have been created yet. Use 'Create Recovery Snapshot' to save a checkpoint.", color = TextSecondary, fontSize = 13.sp)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        backups.forEach { bk ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Slate850,
                                border = BorderStroke(1.dp, Slate700),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Snapshot ${bk.id}", color = EmeraldGlowLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "${bk.totalMembers} members • ${bk.totalMeals} meals • ৳${"%.2f".format(bk.totalExpenses)} expenses",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupsDialog = false }) {
                    Text("Close", color = CyanGlowLight, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Slate900
        )
    }

    // System Audit Logs Modal Dialog
    if (showAuditLogsDialog) {
        AlertDialog(
            onDismissRequest = { showAuditLogsDialog = false },
            title = { Text("System Audit Logs (${auditLogs.size})", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                if (auditLogs.isEmpty()) {
                    Text("No audit entries recorded yet.", color = TextSecondary, fontSize = 13.sp)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        auditLogs.take(30).forEach { log ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Slate850,
                                border = BorderStroke(1.dp, Slate700),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "[${log.module}] ${log.action}",
                                            color = CyanGlowLight,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        val dateStr = SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault()).format(Date(log.timestamp))
                                        Text(text = dateStr, color = TextMuted, fontSize = 10.sp)
                                    }
                                    if (!log.newValues.isNullOrBlank()) {
                                        Text(text = log.newValues, color = TextPrimary, fontSize = 12.sp)
                                    }
                                    if (!log.reason.isNullOrBlank()) {
                                        Text(text = "Reason: ${log.reason}", color = AmberGlow, fontSize = 11.sp)
                                    }
                                    Text(text = "By ${log.actorName} (${log.actorRole})", color = TextSecondary, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAuditLogsDialog = false }) {
                    Text("Close", color = CyanGlowLight, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Slate900
        )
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

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(icon = icon, tint = iconTint)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(text = subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = badgeColor.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
        ) {
            Text(
                text = badgeText,
                color = badgeColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    trailingBadgeColor: Color = CyanGlow,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(icon = icon, tint = iconTint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!trailingBadge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                    .clip(CircleShape)
                    .background(trailingBadgeColor.copy(alpha = 0.2f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = trailingBadge,
                    color = trailingBadgeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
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

