package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

enum class MembersSection {
    ACTIVE,
    REQUESTS,
    SUSPENDED
}

@Composable
fun MembersTab(
    members: List<MessMember>,
    memberLimit: Int,
    onApprove: (memberUid: String) -> Unit,
    onReject: (memberUid: String, reason: String) -> Unit,
    onSuspend: (memberUid: String, reason: String) -> Unit,
    onReactivate: (memberUid: String) -> Unit,
    onRemove: (memberUid: String, reason: String) -> Unit,
    isAdmin: Boolean = true,
    initialSection: MembersSection = MembersSection.ACTIVE
) {
    var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }
    var rejectTarget by remember { mutableStateOf<MessMember?>(null) }
    var suspendTarget by remember { mutableStateOf<MessMember?>(null) }
    var actionReason by remember { mutableStateOf("") }

    val activeMembers = members.filter { it.status == "ACTIVE" }
    val pendingMembers = members.filter { it.status == "PENDING" }
    val suspendedMembers = members.filter { it.status == "SUSPENDED" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (progress >= 0.9f) RoseGlow else CyanGlow,
                    trackColor = Slate700
                )
            }
        }

        // Segmented Option Switcher: Active | Requests | Suspended
        if (isAdmin) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Slate900,
                border = BorderStroke(1.dp, Slate700),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MembersTabOptionPill(
                        label = "Active",
                        count = activeMembers.size,
                        selected = selectedSection == MembersSection.ACTIVE,
                        accentColor = CyanGlow,
                        testTag = "members_tab_active",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedSection = MembersSection.ACTIVE }
                    )
                    MembersTabOptionPill(
                        label = "Requests",
                        count = pendingMembers.size,
                        selected = selectedSection == MembersSection.REQUESTS,
                        accentColor = AmberGlow,
                        highlightBadge = pendingMembers.isNotEmpty(),
                        testTag = "members_tab_requests",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedSection = MembersSection.REQUESTS }
                    )
                    MembersTabOptionPill(
                        label = "Suspended",
                        count = suspendedMembers.size,
                        selected = selectedSection == MembersSection.SUSPENDED,
                        accentColor = RoseGlow,
                        testTag = "members_tab_suspended",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedSection = MembersSection.SUSPENDED }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (if (isAdmin) selectedSection else MembersSection.ACTIVE) {
                MembersSection.REQUESTS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Member Join Requests",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (pendingMembers.isEmpty()) "All requests reviewed" else "${pendingMembers.size} applicant(s) awaiting approval",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (pendingMembers.isEmpty()) TextSecondary else AmberGlow
                                )
                            }
                        }
                    }

                    if (pendingMembers.isEmpty()) {
                        item {
                            EmptyGlassState(
                                message = "No pending member join requests right now. New requests will appear here.",
                                icon = Icons.Default.PersonAdd
                            )
                        }
                    } else {
                        items(pendingMembers, key = { it.uid }) { pending ->
                            GlassCard(
                                borderColor = AmberGlow.copy(alpha = 0.55f),
                                backgroundColor = Slate900.copy(alpha = 0.92f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MemberAvatarBadge(
                                            name = pending.name,
                                            photoUrl = pending.photoUrl,
                                            accentColor = AmberGlow
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pending.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${pending.phone} • ${pending.email}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AmberGlow.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "Pending",
                                                color = AmberGlow,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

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
                                            Text(
                                                text = "${pending.idDocType}: ${pending.idDocNumber}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CyanGlowLight,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Address: ${pending.address}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = { onApprove(pending.uid) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("approve_member_button_${pending.uid}"),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldGlow,
                                                contentColor = Color.Black
                                            ),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Approve", fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = { rejectTarget = pending },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("reject_member_button_${pending.uid}"),
                                            border = BorderStroke(1.dp, RoseGlow),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Reject", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MembersSection.ACTIVE -> {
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
                            EmptyGlassState(message = "No active members in mess yet.", icon = Icons.Default.People)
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
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        name = member.name,
                                        photoUrl = member.photoUrl,
                                        accentColor = if (member.role == "ADMIN") CyanGlow else EmeraldGlow
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = member.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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

                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "${member.phone} • ${member.email}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${member.idDocType}: ${member.idDocNumber}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Slate400,
                                            fontSize = 11.sp
                                        )
                                    }

                                    if (isAdmin && member.role != "ADMIN") {
                                        IconButton(onClick = { suspendTarget = member }) {
                                            Icon(
                                                Icons.Default.Block,
                                                contentDescription = "Suspend",
                                                tint = AmberGlow,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MembersSection.SUSPENDED -> {
                    item {
                        Text(
                            text = "Suspended Accounts (${suspendedMembers.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RoseGlow
                        )
                    }

                    if (suspendedMembers.isEmpty()) {
                        item {
                            EmptyGlassState(
                                message = "No suspended member accounts.",
                                icon = Icons.Default.VerifiedUser
                            )
                        }
                    } else {
                        items(suspendedMembers, key = { it.uid }) { suspended ->
                            GlassCard(
                                borderColor = RoseGlow.copy(alpha = 0.4f),
                                backgroundColor = Slate850,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        name = suspended.name,
                                        photoUrl = suspended.photoUrl,
                                        accentColor = RoseGlow
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(suspended.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                                        Text("Reason: ${suspended.rejectionReason ?: "Account restricted"}", color = RoseGlow, fontSize = 12.sp)
                                    }
                                    if (isAdmin) {
                                        Button(
                                            onClick = { onReactivate(suspended.uid) },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Text("Reactivate", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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

@Composable
private fun MembersTabOptionPill(
    label: String,
    count: Int,
    selected: Boolean,
    accentColor: Color,
    highlightBadge: Boolean = false,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)) else null,
        modifier = modifier
            .heightIn(min = 44.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (selected) TextPrimary else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 20.dp, minHeight = 18.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            highlightBadge -> AmberGlow
                            selected -> accentColor.copy(alpha = 0.3f)
                            else -> Slate800
                        }
                    )
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    color = if (highlightBadge) Color.Black else if (selected) TextPrimary else TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun MemberAvatarBadge(
    name: String,
    photoUrl: String?,
    accentColor: Color
) {
    val initials = remember(name) {
        name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "MB" }
    }

    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.22f))
            .padding(2.dp)
            .clip(CircleShape)
            .background(Slate800),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "$name photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = initials,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
        }
    }
}

