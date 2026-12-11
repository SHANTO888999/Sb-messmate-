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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.ModalTopNotificationBanner
import com.example.ui.components.TopNotificationType
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.PhotoStorageHelper
import com.example.util.str
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MembersSection {
    ACTIVE,
    REQUESTS,
    SUSPENDED
}

@Composable
fun MembersTab(
    members: List<MessMember>,
    memberLimit: Int,
    onApprove: (memberUid: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onReject: (memberUid: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onSuspend: (memberUid: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onReactivate: (memberUid: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onRemove: (memberUid: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    isAdmin: Boolean = true,
    initialSection: MembersSection = MembersSection.ACTIVE
) {
    val langState = LocalLanguage.current
    val topNotification = LocalTopNotification.current
    val memberUpdatedMsg = str("member_updated")
    var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }
    var rejectTarget by remember { mutableStateOf<MessMember?>(null) }
    var suspendTarget by remember { mutableStateOf<MessMember?>(null) }
    var detailTarget by remember { mutableStateOf<MessMember?>(null) }
    var actionReason by remember { mutableStateOf("") }

    val activeMembers = members.filter { it.status == "ACTIVE" }
    val pendingMembers = members.filter { it.status == "PENDING" }
    val suspendedMembers = members.filter { it.status == "SUSPENDED" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Slim, compact Capacity Bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Slate850,
            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mess_capacity_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = str("mess_capacity"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "${activeMembers.size} / $memberLimit ${str("slots")}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlowLight,
                        fontSize = 12.sp
                    )
                }

                val progress = if (memberLimit > 0) (activeMembers.size.toFloat() / memberLimit.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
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
                        label = str("active"),
                        count = activeMembers.size,
                        selected = selectedSection == MembersSection.ACTIVE,
                        accentColor = CyanGlow,
                        testTag = "members_tab_active",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedSection = MembersSection.ACTIVE }
                    )
                    MembersTabOptionPill(
                        label = str("requests"),
                        count = pendingMembers.size,
                        selected = selectedSection == MembersSection.REQUESTS,
                        accentColor = AmberGlow,
                        highlightBadge = pendingMembers.isNotEmpty(),
                        testTag = "members_tab_requests",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedSection = MembersSection.REQUESTS }
                    )
                    MembersTabOptionPill(
                        label = str("suspended"),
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
            modifier = Modifier
                .fillMaxSize()
                .testTag("members_lazy_list"),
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
                                    text = str("join_requests"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (pendingMembers.isEmpty()) str("none_pending") else "${pendingMembers.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (pendingMembers.isEmpty()) TextSecondary else AmberGlow
                                )
                            }
                        }
                    }

                    if (pendingMembers.isEmpty()) {
                        item {
                            EmptyGlassState(
                                message = str("no_pending_requests"),
                                icon = Icons.Default.PersonAdd
                            )
                        }
                    } else {
                        items(pendingMembers, key = { it.uid }) { pending ->
                            GlassCard(
                                borderColor = AmberGlow.copy(alpha = 0.55f),
                                backgroundColor = Slate900.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detailTarget = pending }
                                    .testTag("member_card_${pending.uid}")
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
                                                text = langState.translateStatus("PENDING"),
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
                                                text = "${str("address")}: ${pending.address}",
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
                                            onClick = {
                                                onApprove(
                                                    pending.uid,
                                                    { topNotification.showSuccess(memberUpdatedMsg) },
                                                    { err -> topNotification.showError(err) }
                                                )
                                            },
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
                                            Text(str("approve"), fontWeight = FontWeight.Bold)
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
                                            Text(str("reject"), fontWeight = FontWeight.Bold)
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
                            text = "${str("active")} (${activeMembers.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }

                    if (activeMembers.isEmpty()) {
                        item {
                            EmptyGlassState(message = str("no_active_members"), icon = Icons.Default.People)
                        }
                    } else {
                        items(activeMembers, key = { it.uid }) { member ->
                            GlassCard(
                                borderColor = Slate700,
                                backgroundColor = Slate850,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detailTarget = member }
                                    .testTag("member_card_${member.uid}")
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
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = when (member.role) {
                                                    "ADMIN" -> CyanGlow.copy(alpha = 0.2f)
                                                    "CASHIER" -> AmberGlow.copy(alpha = 0.2f)
                                                    else -> Slate700
                                                }
                                            ) {
                                                Text(
                                                    text = langState.translateRole(member.role),
                                                    color = when (member.role) {
                                                        "ADMIN" -> CyanGlowLight
                                                        "CASHIER" -> AmberGlow
                                                        else -> TextSecondary
                                                    },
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
                                                contentDescription = str("suspend"),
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
                            text = "${str("suspended_accounts")} (${suspendedMembers.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RoseGlow
                        )
                    }

                    if (suspendedMembers.isEmpty()) {
                        item {
                            EmptyGlassState(
                                message = str("no_suspended_accounts"),
                                icon = Icons.Default.VerifiedUser
                            )
                        }
                    } else {
                        items(suspendedMembers, key = { it.uid }) { suspended ->
                            GlassCard(
                                borderColor = RoseGlow.copy(alpha = 0.4f),
                                backgroundColor = Slate850,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detailTarget = suspended }
                                    .testTag("member_card_${suspended.uid}")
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
                                        Text(
                                            suspended.rejectionReason ?: langState.translateStatus("SUSPENDED"),
                                            color = RoseGlow,
                                            fontSize = 12.sp
                                        )
                                    }
                                    if (isAdmin) {
                                        Button(
                                            onClick = {
                                                onReactivate(
                                                    suspended.uid,
                                                    { topNotification.showSuccess(memberUpdatedMsg) },
                                                    { err -> topNotification.showError(err) }
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Text(str("reactivate"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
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

    // Member Full Profile Details & Photo Download Dialog
    detailTarget?.let { target ->
        MemberDetailDialog(
            member = target,
            onDismiss = { detailTarget = null }
        )
    }

    // Rejection Dialog with Mandatory Reason
    if (rejectTarget != null) {
        val target = rejectTarget!!
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text(str("reject"), color = RoseGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = target.name,
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = actionReason,
                        onValueChange = { actionReason = it },
                        label = { Text(str("deletion_reason")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (actionReason.isNotBlank()) {
                            onReject(
                                target.uid,
                                actionReason,
                                { topNotification.showSuccess(memberUpdatedMsg) },
                                { err -> topNotification.showError(err) }
                            )
                            rejectTarget = null
                            actionReason = ""
                        }
                    },
                    enabled = actionReason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White)
                ) {
                    Text(str("confirm"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) {
                    Text(str("cancel"), color = TextSecondary)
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
            title = { Text(str("suspend"), color = AmberGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = target.name,
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = actionReason,
                        onValueChange = { actionReason = it },
                        label = { Text(str("deletion_reason")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (actionReason.isNotBlank()) {
                            onSuspend(
                                target.uid,
                                actionReason,
                                { topNotification.showSuccess(memberUpdatedMsg) },
                                { err -> topNotification.showError(err) }
                            )
                            suspendTarget = null
                            actionReason = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = Color.Black)
                ) {
                    Text(str("suspend"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { suspendTarget = null }) {
                    Text(str("cancel"), color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }
}

@Composable
fun MemberDetailDialog(
    member: MessMember,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val langState = LocalLanguage.current
    val coroutineScope = rememberCoroutineScope()
    var isDownloading by remember(member.uid) { mutableStateOf(false) }
    var showPhotoLightbox by remember(member.uid) { mutableStateOf(false) }
    var dialogNotice by remember(member.uid) { mutableStateOf<Pair<String, TopNotificationType>?>(null) }

    LaunchedEffect(dialogNotice) {
        if (dialogNotice != null) {
            delay(3200L)
            dialogNotice = null
        }
    }

    val initials = remember(member.name) {
        member.name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "MB" }
    }

    val joinedDate = remember(member.joiningDate) {
        if (member.joiningDate > 0L) {
            SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(member.joiningDate))
        } else "-"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Slate900,
            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("member_detail_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModalTopNotificationBanner(
                    message = dialogNotice?.first,
                    type = dialogNotice?.second ?: TopNotificationType.INFO,
                    onDismiss = { dialogNotice = null }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = str("member_details"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = CyanGlowLight
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("member_detail_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                    }
                }

                // Large Avatar Photo (tap to view full size)
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(CyanGlow.copy(alpha = 0.25f))
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Slate850)
                        .clickable(enabled = !member.photoUrl.isNullOrBlank()) {
                            showPhotoLightbox = true
                        }
                        .testTag("member_detail_avatar_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (!member.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = PhotoStorageHelper.resolveImageModel(member.photoUrl),
                            contentDescription = "${member.name} ${str("profile_photo")}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = initials,
                            color = CyanGlowLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 32.sp
                        )
                    }
                }

                Text(
                    text = member.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CyanGlow.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = langState.translateRole(member.role),
                            color = CyanGlowLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (member.status) {
                            "ACTIVE" -> EmeraldGlow.copy(alpha = 0.16f)
                            "PENDING" -> AmberGlow.copy(alpha = 0.16f)
                            else -> RoseGlow.copy(alpha = 0.16f)
                        }
                    ) {
                        Text(
                            text = langState.translateStatus(member.status),
                            color = when (member.status) {
                                "ACTIVE" -> EmeraldGlowLight
                                "PENDING" -> AmberGlow
                                else -> RoseGlow
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Download Photo Button
                val photoSavedMsg = str("photo_saved")
                val noPhotoMsg = str("no_photo_available")
                Button(
                    onClick = {
                        if (member.photoUrl.isNullOrBlank()) {
                            dialogNotice = noPhotoMsg to TopNotificationType.WARNING
                        } else if (!isDownloading) {
                            isDownloading = true
                            coroutineScope.launch {
                                val res = PhotoStorageHelper.downloadMemberPhotoToDownloads(
                                    context = context,
                                    photoUrl = member.photoUrl,
                                    memberName = member.name
                                )
                                isDownloading = false
                                res.onSuccess {
                                    dialogNotice = photoSavedMsg to TopNotificationType.SUCCESS
                                }.onFailure { err ->
                                    dialogNotice = (err.localizedMessage ?: noPhotoMsg) to TopNotificationType.ERROR
                                }
                            }
                        }
                    },
                    enabled = !isDownloading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!member.photoUrl.isNullOrBlank()) CyanGlow else Slate800,
                        contentColor = if (!member.photoUrl.isNullOrBlank()) Color.Black else TextSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("member_detail_download_photo_button")
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(str("downloading"), fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (member.photoUrl.isNullOrBlank()) noPhotoMsg else str("download_photo"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                // Details Info Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Slate850,
                    border = BorderStroke(1.dp, Slate700),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MemberDetailInfoRow(Icons.Default.Phone, str("phone"), member.phone.ifBlank { "-" })
                        MemberDetailInfoRow(Icons.Default.Email, str("email"), member.email.ifBlank { "-" })
                        MemberDetailInfoRow(Icons.Default.Home, str("address"), member.address.ifBlank { "-" })
                        MemberDetailInfoRow(
                            Icons.Default.Badge,
                            member.idDocType.ifBlank { str("id_doc_type_label") },
                            member.idDocNumber.ifBlank { "-" }
                        )
                        MemberDetailInfoRow(Icons.Default.CalendarMonth, str("joined_on"), joinedDate)
                        if (!member.rejectionReason.isNullOrBlank()) {
                            MemberDetailInfoRow(Icons.Default.Info, str("deletion_reason"), member.rejectionReason)
                        }
                    }
                }
            }
        }
    }

    if (showPhotoLightbox && !member.photoUrl.isNullOrBlank()) {
        val photoSavedMsg = str("photo_saved")
        val noPhotoMsg = str("no_photo_available")
        Dialog(onDismissRequest = { showPhotoLightbox = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Slate950,
                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_photo_lightbox")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ModalTopNotificationBanner(
                        message = dialogNotice?.first,
                        type = dialogNotice?.second ?: TopNotificationType.INFO,
                        onDismiss = { dialogNotice = null }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = member.name,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showPhotoLightbox = false },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                        }
                    }

                    AsyncImage(
                        model = PhotoStorageHelper.resolveImageModel(member.photoUrl),
                        contentDescription = "${member.name} ${str("profile_photo")}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 320.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Slate900)
                    )

                    Button(
                        onClick = {
                            if (!isDownloading) {
                                isDownloading = true
                                coroutineScope.launch {
                                    val res = PhotoStorageHelper.downloadMemberPhotoToDownloads(
                                        context = context,
                                        photoUrl = member.photoUrl,
                                        memberName = member.name
                                    )
                                    isDownloading = false
                                    res.onSuccess {
                                        dialogNotice = photoSavedMsg to TopNotificationType.SUCCESS
                                    }.onFailure { err ->
                                        dialogNotice = (err.localizedMessage ?: noPhotoMsg) to TopNotificationType.ERROR
                                    }
                                }
                            }
                        },
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("member_lightbox_download_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(str("download_photo"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberDetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = CyanGlowLight, modifier = Modifier.size(17.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text(text = value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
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
                model = PhotoStorageHelper.resolveImageModel(photoUrl),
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
