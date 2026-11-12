package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.data.network.BackendService
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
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
    val coroutineScope = rememberCoroutineScope()
    val backendService = remember { BackendService() }

    var isSendingTestEmail by remember { mutableStateOf(false) }
    var testEmailResult by remember { mutableStateOf<String?>(null) }
    var showSetupGuide by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Mess Settings & Backend Control",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        // Real Email Delivery Service Status Card (Mandatory Requirement)
        item {
            GlassCard(
                borderColor = CyanGlow.copy(alpha = 0.5f),
                backgroundColor = Slate850,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Real Transactional Email Service", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("Resend API / SendGrid / Gmail SMTP", style = MaterialTheme.typography.bodySmall, color = CyanGlowLight)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldGlow.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "LIVE BACKEND",
                                color = EmeraldGlowLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Automated email dispatch configured for Admin & Member 6-digit OTP verification, joining approvals, and balance alerts.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val targetEmail = mess?.ownerEmail ?: "test@gmail.com"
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
                            },
                            enabled = !isSendingTestEmail,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isSendingTestEmail) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black)
                            } else {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Send Test Email", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = { showSetupGuide = !showSetupGuide },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Slate600),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (showSetupGuide) "Hide Guide" else "API Config Guide", fontSize = 12.sp)
                        }
                    }

                    if (testEmailResult != null) {
                        Text(
                            text = testEmailResult!!,
                            color = CyanGlowLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (showSetupGuide) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Slate900,
                            border = BorderStroke(1.dp, Slate700),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Email Delivery Setup Instructions:", style = MaterialTheme.typography.labelSmall, color = AmberGlow, fontWeight = FontWeight.Bold)
                                Text("1. Preferred: Sign up at resend.com and grab your API Key.", color = TextSecondary, fontSize = 11.sp)
                                Text("2. Put RESEND_API_KEY=re_... in functions/.env or Firebase Secrets:", color = TextSecondary, fontSize = 11.sp)
                                Text("   `firebase functions:secrets:set RESEND_API_KEY`", color = CyanGlowLight, fontSize = 10.sp)
                                Text("3. Alternative: Standard Gmail SMTP via 16-character App Password (myaccount.google.com/apppasswords).", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Secret Key Control Card (Section 7)
        item {
            GlassCard(
                borderColor = CyanGlow.copy(alpha = 0.5f),
                backgroundColor = Slate850,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Mess Secret Key", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("Used by members to request entry", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = mess?.secretKeyEnabled ?: true,
                            onCheckedChange = { onToggleKey(it) }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate900,
                        border = BorderStroke(1.dp, Slate700),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mess?.secretKey ?: "MESS-XXXX-YYYY",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = CyanGlowLight,
                                letterSpacing = 1.5.sp
                            )
                            Button(
                                onClick = onRegenerateKey,
                                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Regenerate", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Backup and Recovery Card (Section 23)
        item {
            GlassCard(
                borderColor = EmeraldGlow.copy(alpha = 0.5f),
                backgroundColor = Slate850,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Database Backup Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("Create immutable recovery snapshots", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Button(
                            onClick = {
                                onCreateBackup { b ->
                                    Toast.makeText(context, "Backup #${b.id} saved successfully!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup Now", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (backups.isNotEmpty()) {
                        Text("Recent Backups:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        backups.take(3).forEach { bk ->
                            Text(
                                text = "• Snapshot ${bk.id} (${bk.totalMembers} members, ৳${bk.totalExpenses} exp)",
                                fontSize = 11.sp,
                                color = EmeraldGlowLight
                            )
                        }
                    }
                }
            }
        }

        // Audit Trail Preview (Section 25)
        item {
            Text(
                text = "System Audit Logs (${auditLogs.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        if (auditLogs.isEmpty()) {
            item {
                EmptyGlassState(message = "No audit entries recorded yet.", icon = Icons.AutoMirrored.Filled.FactCheck)
            }
        } else {
            items(auditLogs.take(15), key = { it.id }) { log ->
                GlassCard(
                    borderColor = Slate700,
                    backgroundColor = Slate900.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "[${log.module}] ${log.action}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow
                            )
                            val dateStr = SimpleDateFormat("HH:mm - dd MMM", Locale.getDefault()).format(Date(log.timestamp))
                            Text(text = dateStr, color = TextSecondary, fontSize = 10.sp)
                        }
                        if (!log.newValues.isNullOrBlank()) {
                            Text(text = log.newValues, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        if (!log.reason.isNullOrBlank()) {
                            Text(text = "Reason: ${log.reason}", style = MaterialTheme.typography.bodySmall, color = AmberGlow, fontSize = 11.sp)
                        }
                        Text(text = "By ${log.actorName} (${log.actorRole})", style = MaterialTheme.typography.bodySmall, color = TextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
