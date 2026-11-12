package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

@Composable
fun MembersTab(
    members: List<MessMember>,
    memberLimit: Int,
    onApprove: (memberUid: String) -> Unit,
    onReject: (memberUid: String, reason: String) -> Unit,
    onSuspend: (memberUid: String, reason: String) -> Unit,
    onReactivate: (memberUid: String) -> Unit,
    onRemove: (memberUid: String, reason: String) -> Unit,
    isAdmin: Boolean = true
) {
    var rejectTarget by remember { mutableStateOf<MessMember?>(null) }
    var suspendTarget by remember { mutableStateOf<MessMember?>(null) }
    var actionReason by remember { mutableStateOf("") }

    val activeMembers = members.filter { it.status == "ACTIVE" }
    val pendingMembers = members.filter { it.status == "PENDING" }
    val suspendedMembers = members.filter { it.status == "SUSPENDED" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header & Capacity Bar
        GlassCard(
            borderColor = CyanGlow.copy(alpha = 0.35f),
            backgroundColor = Slate850,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mess Capacity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "${activeMembers.size} / $memberLimit Slots",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlowLight
                    )
                }

                val progress = if (memberLimit > 0) (activeMembers.size.toFloat() / memberLimit.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = if (progress >= 0.9f) RoseGlow else CyanGlow,
                    trackColor = Slate700
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pending Requests Section
            if (pendingMembers.isNotEmpty()) {
                item {
                    Text(
                        text = "Pending Join Requests (${pendingMembers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AmberGlow
                    )
                }

                items(pendingMembers, key = { it.uid }) { pending ->
                    GlassCard(
                        borderColor = AmberGlow.copy(alpha = 0.6f),
                        backgroundColor = Slate900.copy(alpha = 0.9f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(pending.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    Text("${pending.phone} • ${pending.email}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AmberGlow.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "Awaiting Approval",
                                        color = AmberGlow,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Doc: ${pending.idDocType} (#${pending.idDocNumber})",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanGlowLight
                            )
                            Text(
                                text = "Address: ${pending.address}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            if (isAdmin) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onApprove(pending.uid) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("approve_member_button_${pending.uid}"),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Approve Member", fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = { rejectTarget = pending },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("reject_member_button_${pending.uid}"),
                                        border = BorderStroke(1.dp, RoseGlow),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Reject", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active Members
            item {
                Text(
                    text = "Active Mess Members (${activeMembers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }

            if (activeMembers.isEmpty()) {
                item {
                    EmptyGlassState(message = "No active members in mess yet.")
                }
            } else {
                items(activeMembers, key = { it.uid }) { member ->
                    GlassCard(
                        borderColor = Slate700,
                        backgroundColor = Slate850,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (member.role == "ADMIN") CyanGlow.copy(alpha = 0.2f) else Slate700
                                    ) {
                                        Text(
                                            text = member.role,
                                            color = if (member.role == "ADMIN") CyanGlowLight else TextSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${member.phone} • ${member.email}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${member.idDocType}: ${member.idDocNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate400,
                                    fontSize = 11.sp
                                )
                            }

                            if (isAdmin && member.role != "ADMIN") {
                                Row {
                                    IconButton(onClick = { suspendTarget = member }) {
                                        Icon(Icons.Default.Block, contentDescription = "Suspend", tint = AmberGlow, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Suspended Members
            if (suspendedMembers.isNotEmpty()) {
                item {
                    Text(
                        text = "Suspended Accounts (${suspendedMembers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RoseGlow
                    )
                }

                items(suspendedMembers, key = { it.uid }) { suspended ->
                    GlassCard(
                        borderColor = RoseGlow.copy(alpha = 0.4f),
                        backgroundColor = Slate850,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(suspended.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                                Text("Reason: ${suspended.rejectionReason ?: "Account restricted"}", color = RoseGlow, fontSize = 12.sp)
                            }
                            if (isAdmin) {
                                Button(
                                    onClick = { onReactivate(suspended.uid) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Reactivate")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Rejection Dialog with Mandatory Reason
    if (rejectTarget != null) {
        val target = rejectTarget!!
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Join Request", color = RoseGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Please enter the reason for rejecting ${target.name}'s join request. This will be visible on their status screen.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = actionReason,
                        onValueChange = { actionReason = it },
                        label = { Text("Rejection Reason") },
                        placeholder = { Text("e.g. Mess slots are fully booked") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (actionReason.isNotBlank()) {
                            onReject(target.uid, actionReason)
                            rejectTarget = null
                            actionReason = ""
                        }
                    },
                    enabled = actionReason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White)
                ) {
                    Text("Confirm Rejection", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }

    // Suspend Dialog
    if (suspendTarget != null) {
        val target = suspendTarget!!
        AlertDialog(
            onDismissRequest = { suspendTarget = null },
            title = { Text("Suspend Member", color = AmberGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Suspend access for ${target.name} until clearance.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = actionReason,
                        onValueChange = { actionReason = it },
                        label = { Text("Suspension Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (actionReason.isNotBlank()) {
                            onSuspend(target.uid, actionReason)
                            suspendTarget = null
                            actionReason = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = Color.Black)
                ) {
                    Text("Suspend", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { suspendTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }
}
