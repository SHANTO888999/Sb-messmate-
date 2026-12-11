package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.util.MessDateHelper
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

@OptIn(ExperimentalMaterial3Api::class)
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
    initialSection: MembersSection = MembersSection.ACTIVE,
    onAddManualMember: ((
        name: String,
        phone: String,
        address: String,
        idDocType: String,
        idDocNumber: String,
        photoUrl: String?,
        openingDeposit: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onUpdateManualMember: ((
        memberUid: String,
        name: String,
        phone: String,
        address: String,
        idDocType: String,
        idDocNumber: String,
        photoUrl: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null
) {
    val langState = LocalLanguage.current
    val topNotification = LocalTopNotification.current
    val memberUpdatedMsg = str("member_updated")
    var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }
    var rejectTarget by remember { mutableStateOf<MessMember?>(null) }
    var suspendTarget by remember { mutableStateOf<MessMember?>(null) }
    var detailTarget by remember { mutableStateOf<MessMember?>(null) }
    var showAddManualSheet by remember { mutableStateOf(false) }
    var editManualTarget by remember { mutableStateOf<MessMember?>(null) }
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
        // Slim, compact Capacity Bar + Admin Add Member button
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Slate850,
            border = BorderStroke(0.8.dp, CyanGlow.copy(alpha = 0.38f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mess_capacity_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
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
                    if (isAdmin && onAddManualMember != null) {
                        Button(
                            onClick = { showAddManualSheet = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldGlow,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_manual_member_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = str("add_member_btn"),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = str("add_member_btn"),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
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
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                            if (member.isOffline || member.uid.startsWith("MEM_")) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = PurpleGlow.copy(alpha = 0.2f),
                                                    modifier = Modifier.testTag("offline_member_badge_${member.uid}")
                                                ) {
                                                    Text(
                                                        text = str("offline_member_badge"),
                                                        color = PurpleGlowLight,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(3.dp))
                                        val contactLine = listOfNotNull(
                                            member.phone.takeIf { it.isNotBlank() },
                                            member.email.takeIf { it.isNotBlank() },
                                            member.address.takeIf { member.email.isBlank() && it.isNotBlank() }
                                        ).joinToString(" • ").ifBlank { str("no_email_label") }
                                        Text(
                                            text = contactLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (member.idDocNumber.isNotBlank()) {
                                            Text(
                                                text = "${member.idDocType}: ${member.idDocNumber}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Slate400,
                                                fontSize = 11.sp
                                            )
                                        }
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
        val canEditOffline = isAdmin &&
            onUpdateManualMember != null &&
            (target.isOffline || target.uid.startsWith("MEM_"))
        MemberDetailDialog(
            member = target,
            canEdit = canEditOffline,
            onEditClick = if (canEditOffline) {
                {
                    detailTarget = null
                    editManualTarget = target
                }
            } else null,
            onDismiss = { detailTarget = null }
        )
    }

    if (showAddManualSheet && onAddManualMember != null) {
        val addedMsg = str("member_added_msg")
        ManualMemberFormSheet(
            existingMember = null,
            onDismiss = { showAddManualSheet = false },
            onSave = { name, phone, address, idType, idNum, photoUrl, openingDeposit, onDone, onErr ->
                onAddManualMember(
                    name,
                    phone,
                    address,
                    idType,
                    idNum,
                    photoUrl,
                    openingDeposit,
                    {
                        onDone()
                        showAddManualSheet = false
                        topNotification.showSuccess(addedMsg)
                    },
                    onErr
                )
            }
        )
    }

    editManualTarget?.let { target ->
        val savedMsg = str("member_updated_msg")
        onUpdateManualMember?.let { updateFn ->
            ManualMemberFormSheet(
                existingMember = target,
                onDismiss = { editManualTarget = null },
                onSave = { name, phone, address, idType, idNum, photoUrl, _, onDone, onErr ->
                    updateFn(
                        target.uid,
                        name,
                        phone,
                        address,
                        idType,
                        idNum,
                        photoUrl,
                        {
                            onDone()
                            editManualTarget = null
                            topNotification.showSuccess(savedMsg)
                        },
                        onErr
                    )
                }
            )
        }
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
    canEdit: Boolean = false,
    onEditClick: (() -> Unit)? = null,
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (canEdit && onEditClick != null) {
                            IconButton(
                                onClick = onEditClick,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("member_detail_edit_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = str("edit_btn"), tint = EmeraldGlowLight)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("member_detail_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                        }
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
                        MemberDetailInfoRow(
                            Icons.Default.Email,
                            str("email"),
                            member.email.ifBlank {
                                if (member.isOffline || member.uid.startsWith("MEM_")) str("no_email_label") else "-"
                            }
                        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualMemberFormSheet(
    existingMember: MessMember?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        phone: String,
        address: String,
        idDocType: String,
        idDocNumber: String,
        photoUrl: String?,
        openingDeposit: Double,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val isEdit = existingMember != null
    val enterNameMsg = str("error_enter_name")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existingMember?.uid) { mutableStateOf(existingMember?.name.orEmpty()) }
    var phone by remember(existingMember?.uid) { mutableStateOf(existingMember?.phone.orEmpty()) }
    var address by remember(existingMember?.uid) { mutableStateOf(existingMember?.address.orEmpty()) }
    var idDocType by remember(existingMember?.uid) {
        mutableStateOf(existingMember?.idDocType?.ifBlank { "National ID" } ?: "National ID")
    }
    var idDocNumber by remember(existingMember?.uid) { mutableStateOf(existingMember?.idDocNumber.orEmpty()) }
    var photoUrl by remember(existingMember?.uid) { mutableStateOf(existingMember?.photoUrl) }
    var openingDepositText by remember(existingMember?.uid) { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            photoUrl = PhotoStorageHelper.persistProfileAvatarDataUri(
                context,
                it,
                existingMember?.uid ?: "manual_${System.currentTimeMillis()}"
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Slate900,
        contentColor = TextPrimary,
        modifier = Modifier.testTag(if (isEdit) "edit_manual_member_sheet" else "add_manual_member_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEdit) str("edit_member_title") else str("add_manual_member_title"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmeraldGlowLight
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                }
            }

            // Optional photo picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Slate800)
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = PhotoStorageHelper.resolveImageModel(photoUrl),
                            contentDescription = str("profile_photo"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(Icons.Default.AddAPhoto, contentDescription = str("profile_photo"), tint = CyanGlowLight)
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Slate700),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(
                        text = if (photoUrl.isNullOrBlank()) str("profile_photo") else str("profile_attached"),
                        color = CyanGlowLight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(80)
                    formError = null
                },
                label = { Text(str("full_name_label")) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_member_name_input")
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.take(20) },
                label = { Text(str("phone")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_member_phone_input")
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it.take(140) },
                label = { Text(str("address")) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_member_address_input")
            )

            // Compact ID Document Type selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("National ID", "Student ID", "Passport").forEach { docOption ->
                    val selected = idDocType == docOption
                    Surface(
                        onClick = { idDocType = docOption },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) CyanGlow.copy(alpha = 0.2f) else Slate850,
                        border = BorderStroke(1.dp, if (selected) CyanGlowLight else Slate700),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = docOption,
                                color = if (selected) CyanGlowLight else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = idDocNumber,
                onValueChange = { idDocNumber = it.take(50) },
                label = { Text(str("id_doc_number_label")) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_member_id_number_input")
            )

            if (!isEdit) {
                OutlinedTextField(
                    value = openingDepositText,
                    onValueChange = { openingDepositText = it.take(12) },
                    label = { Text(str("opening_deposit_optional")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_member_deposit_input")
                )
            }

            if (!formError.isNullOrBlank()) {
                Text(
                    text = formError!!,
                    color = RoseGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isBlank()) {
                        formError = enterNameMsg
                        return@Button
                    }
                    val depositVal = if (isEdit || openingDepositText.isBlank()) {
                        0.0
                    } else {
                        (MessDateHelper.parseLocalizedDouble(openingDepositText) ?: 0.0).coerceAtLeast(0.0)
                    }
                    isSaving = true
                    formError = null
                    onSave(
                        trimmedName,
                        phone.trim(),
                        address.trim(),
                        idDocType,
                        idDocNumber.trim(),
                        photoUrl,
                        depositVal,
                        { isSaving = false },
                        { err ->
                            isSaving = false
                            formError = err
                        }
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldGlow,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("save_manual_member_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(str("saving_dots"), fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(str("save"), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
            }
        }
    }
}
