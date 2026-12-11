package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LeaveRequest
import com.example.data.model.MealOffRequest
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.MessDateHelper
import com.example.util.str
import java.util.Locale
import kotlin.math.abs

enum class AdminRequestTab {
    MEMBER,
    MEAL,
    LEAVE
}

@Composable
fun AdminRequestsScreen(
    members: List<MessMember>,
    mealRequests: List<MealOffRequest>,
    leaveRequests: List<LeaveRequest>,
    enabledSlots: List<String>,
    customMealName: String = "",
    initialTab: AdminRequestTab = AdminRequestTab.MEMBER,
    onApproveMember: (memberUid: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onRejectMember: (memberUid: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onReviewMealRequest: (
        requestId: String,
        approved: Boolean,
        rejectionReason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onReviewLeaveRequest: (
        requestId: String,
        approved: Boolean,
        rejectionReason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    val topNotification = LocalTopNotification.current
    val memberUpdatedMsg = str("member_updated")
    val langState = LocalLanguage.current

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var detailTargetMember by remember { mutableStateOf<MessMember?>(null) }

    var rejectMemberTarget by remember { mutableStateOf<MessMember?>(null) }
    var rejectMealId by remember { mutableStateOf<String?>(null) }
    var rejectLeaveId by remember { mutableStateOf<String?>(null) }
    var rejectReasonInput by remember { mutableStateOf("") }

    val pendingMembers = remember(members) { members.filter { it.status == "PENDING" } }
    val pendingMeals = remember(mealRequests) { mealRequests.filter { it.status == "PENDING" } }
    val reviewedMeals = remember(mealRequests) { mealRequests.filter { it.status != "PENDING" } }
    val pendingLeaves = remember(leaveRequests) { leaveRequests.filter { it.status == "PENDING" } }
    val reviewedLeaves = remember(leaveRequests) { leaveRequests.filter { it.status != "PENDING" } }

    val breakfastLabel = str("breakfast")
    val lunchLabel = str("lunch")
    val dinnerLabel = str("dinner")
    val customLabel = customMealName.ifBlank { str("custom_meal_default") }
    fun slotShortLabel(slotKey: String): String = when (slotKey.uppercase()) {
        "BREAKFAST" -> breakfastLabel
        "LUNCH" -> lunchLabel
        "DINNER" -> dinnerLabel
        else -> customLabel
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("admin_requests_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Segmented Selector: Member | Meal | Leave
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
                RequestHubTabPill(
                    label = str("request_member"),
                    count = pendingMembers.size,
                    selected = selectedTab == AdminRequestTab.MEMBER,
                    accentColor = AmberGlow,
                    testTag = "admin_requests_tab_member",
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = AdminRequestTab.MEMBER }
                )
                RequestHubTabPill(
                    label = str("request_meal"),
                    count = pendingMeals.size,
                    selected = selectedTab == AdminRequestTab.MEAL,
                    accentColor = CyanGlow,
                    testTag = "admin_requests_tab_meal",
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = AdminRequestTab.MEAL }
                )
                RequestHubTabPill(
                    label = str("request_leave"),
                    count = pendingLeaves.size,
                    selected = selectedTab == AdminRequestTab.LEAVE,
                    accentColor = RoseGlow,
                    testTag = "admin_requests_tab_leave",
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = AdminRequestTab.LEAVE }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_requests_list"),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                AdminRequestTab.MEMBER -> {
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
                                backgroundColor = Slate850,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detailTargetMember = pending }
                                    .testTag("request_member_card_${pending.uid}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MemberPhotoAvatar(
                                            name = pending.name,
                                            photoUrl = pending.photoUrl,
                                            sizeDp = 42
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
                                        color = Slate900,
                                        border = BorderStroke(1.dp, Slate700),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (pending.idDocNumber.isNotBlank()) {
                                                Text(
                                                    text = "${pending.idDocType}: ${pending.idDocNumber}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CyanGlowLight,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            if (pending.address.isNotBlank()) {
                                                Text(
                                                    text = "${str("address")}: ${pending.address}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                onApproveMember(
                                                    pending.uid,
                                                    { topNotification.showSuccess(memberUpdatedMsg) },
                                                    { err -> topNotification.showError(err) }
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldGlow,
                                                contentColor = Color.Black
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("approve_request_member_${pending.uid}")
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(str("approve"), fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                rejectReasonInput = ""
                                                rejectMemberTarget = pending
                                            },
                                            border = BorderStroke(1.dp, RoseGlow),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("reject_request_member_${pending.uid}")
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

                AdminRequestTab.MEAL -> {
                    if (pendingMeals.isEmpty() && reviewedMeals.isEmpty()) {
                        item {
                            EmptyGlassState(
                                message = str("no_meal_requests_pending"),
                                icon = Icons.Default.EditCalendar
                            )
                        }
                    } else {
                        items(pendingMeals, key = { it.id }) { req ->
                            AdminMealRequestCard(
                                req = req,
                                enabledSlots = enabledSlots,
                                slotLabel = ::slotShortLabel,
                                onApprove = {
                                    onReviewMealRequest(
                                        req.id,
                                        true,
                                        null,
                                        { topNotification.showSuccess(memberUpdatedMsg) },
                                        { err -> topNotification.showError(err) }
                                    )
                                },
                                onRejectClick = {
                                    rejectReasonInput = ""
                                    rejectMealId = req.id
                                }
                            )
                        }

                        if (reviewedMeals.isNotEmpty()) {
                            item {
                                Text(
                                    text = str("reviewed_history"),
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(reviewedMeals.take(15), key = { it.id }) { req ->
                                AdminMealRequestCard(
                                    req = req,
                                    enabledSlots = enabledSlots,
                                    slotLabel = ::slotShortLabel,
                                    onApprove = {},
                                    onRejectClick = {}
                                )
                            }
                        }
                    }
                }

                AdminRequestTab.LEAVE -> {
                    if (pendingLeaves.isEmpty() && reviewedLeaves.isEmpty()) {
                        item {
                            EmptyGlassState(
                                message = str("no_leave_requests"),
                                icon = Icons.AutoMirrored.Filled.ExitToApp
                            )
                        }
                    } else {
                        items(pendingLeaves, key = { it.id }) { req ->
                            AdminLeaveRequestCard(
                                req = req,
                                onApprove = {
                                    onReviewLeaveRequest(
                                        req.id,
                                        true,
                                        null,
                                        { topNotification.showSuccess(memberUpdatedMsg) },
                                        { err -> topNotification.showError(err) }
                                    )
                                },
                                onRejectClick = {
                                    rejectReasonInput = ""
                                    rejectLeaveId = req.id
                                }
                            )
                        }

                        if (reviewedLeaves.isNotEmpty()) {
                            item {
                                Text(
                                    text = str("reviewed_history"),
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(reviewedLeaves.take(15), key = { it.id }) { req ->
                                AdminLeaveRequestCard(
                                    req = req,
                                    onApprove = {},
                                    onRejectClick = {}
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    detailTargetMember?.let { member ->
        MemberDetailDialog(
            member = member,
            onDismiss = { detailTargetMember = null }
        )
    }

    if (rejectMemberTarget != null) {
        val target = rejectMemberTarget!!
        RejectReasonModal(
            title = "${str("reject")}: ${target.name}",
            reason = rejectReasonInput,
            onReasonChange = { rejectReasonInput = it },
            onDismiss = { rejectMemberTarget = null },
            onConfirm = {
                onRejectMember(
                    target.uid,
                    rejectReasonInput.trim().ifBlank { "Declined by Admin" },
                    { topNotification.showSuccess(memberUpdatedMsg) },
                    { err -> topNotification.showError(err) }
                )
                rejectMemberTarget = null
                rejectReasonInput = ""
            }
        )
    }

    if (rejectMealId != null) {
        val id = rejectMealId!!
        RejectReasonModal(
            title = str("reject"),
            reason = rejectReasonInput,
            onReasonChange = { rejectReasonInput = it },
            onDismiss = { rejectMealId = null },
            onConfirm = {
                val r = rejectReasonInput.trim().ifBlank { null }
                rejectMealId = null
                rejectReasonInput = ""
                onReviewMealRequest(
                    id,
                    false,
                    r,
                    { topNotification.showSuccess(memberUpdatedMsg) },
                    { err -> topNotification.showError(err) }
                )
            }
        )
    }

    if (rejectLeaveId != null) {
        val id = rejectLeaveId!!
        RejectReasonModal(
            title = str("reject"),
            reason = rejectReasonInput,
            onReasonChange = { rejectReasonInput = it },
            onDismiss = { rejectLeaveId = null },
            onConfirm = {
                val r = rejectReasonInput.trim().ifBlank { null }
                rejectLeaveId = null
                rejectReasonInput = ""
                onReviewLeaveRequest(
                    id,
                    false,
                    r,
                    { topNotification.showSuccess(memberUpdatedMsg) },
                    { err -> topNotification.showError(err) }
                )
            }
        )
    }
}

@Composable
private fun RequestHubTabPill(
    label: String,
    count: Int,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accentColor.copy(alpha = 0.2f) else Slate850,
        border = BorderStroke(1.dp, if (selected) accentColor else Slate700.copy(alpha = 0.5f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                color = if (selected) accentColor else TextSecondary,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (count > 0) {
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accentColor.copy(alpha = 0.24f)
                ) {
                    Text(
                        text = count.toString(),
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminMealRequestCard(
    req: MealOffRequest,
    enabledSlots: List<String>,
    slotLabel: (String) -> String,
    onApprove: () -> Unit,
    onRejectClick: () -> Unit
) {
    val isPending = req.status == "PENDING"
    val (statusText, statusColor) = when (req.status) {
        "APPROVED" -> str("meal_off_approved_badge") to EmeraldGlowLight
        "REJECTED" -> str("meal_off_rejected_badge") to RoseGlow
        else -> str("meal_off_pending_badge") to AmberGlow
    }
    val (typeText, typeColor) = when (req.requestType.uppercase()) {
        "EXTRA" -> str("meal_extra_badge") to EmeraldGlowLight
        "MIXED" -> str("meal_mixed_badge") to CyanGlowLight
        else -> str("meal_off_type_badge") to RoseGlow
    }
    val dateRange = if (req.startDate == req.endDate) req.startDate else "${req.startDate} → ${req.endDate}"
    val plans = remember(req, enabledSlots) { MessDateHelper.parseDayPlans(req, enabledSlots) }

    GlassCard(
        borderColor = (if (isPending) CyanGlow else statusColor).copy(alpha = 0.5f),
        backgroundColor = Slate850,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("request_meal_card_${req.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = req.memberName.ifBlank { "Member" },
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateRange,
                        color = CyanGlowLight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = typeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = typeText,
                            color = typeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = statusText,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (plans.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    plans.take(5).forEach { plan ->
                        val summaryLine = plan.slots.entries.joinToString(" • ") { (slotKey, count) ->
                            val stateStr = when {
                                count <= 0 -> "OFF"
                                count > 1 -> "×$count"
                                else -> "1"
                            }
                            "${slotLabel(slotKey)}: $stateStr"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Slate900,
                            border = BorderStroke(1.dp, Slate700.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = plan.date,
                                    color = CyanGlowLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = summaryLine,
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                    if (plans.size > 5) {
                        Text(
                            text = "+${plans.size - 5} ${str("days_label")}",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!req.reason.isNullOrBlank()) {
                Text(
                    text = req.reason,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            if (req.status == "REJECTED" && !req.rejectionReason.isNullOrBlank()) {
                Text(
                    text = req.rejectionReason,
                    color = RoseGlow,
                    fontSize = 11.sp
                )
            }

            if (isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("approve_request_meal_${req.id}")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(str("approve"), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onRejectClick,
                        border = BorderStroke(1.dp, RoseGlow),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reject_request_meal_${req.id}")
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

@Composable
private fun AdminLeaveRequestCard(
    req: LeaveRequest,
    onApprove: () -> Unit,
    onRejectClick: () -> Unit
) {
    val isPending = req.status == "PENDING"
    val (statusText, statusColor) = when (req.status) {
        "APPROVED" -> str("meal_off_approved_badge") to EmeraldGlowLight
        "REJECTED" -> str("meal_off_rejected_badge") to RoseGlow
        else -> str("meal_off_pending_badge") to AmberGlow
    }
    val balanceLabel = if (req.netBalance >= 0) str("to_receive") else str("due")
    val balanceColor = if (req.netBalance >= 0) EmeraldGlowLight else RoseGlow

    GlassCard(
        borderColor = (if (isPending) RoseGlow else statusColor).copy(alpha = 0.5f),
        backgroundColor = Slate850,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("request_leave_card_${req.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = req.memberName.ifBlank { "Member" },
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val contact = listOf(req.memberPhone, req.memberEmail)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (contact.isNotBlank()) {
                        Text(
                            text = contact,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Slate900,
                border = BorderStroke(1.dp, balanceColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = balanceLabel,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "৳${String.format(Locale.US, "%.2f", abs(req.netBalance))}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = balanceColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (!req.reason.isNullOrBlank()) {
                Text(
                    text = req.reason,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            if (req.status == "REJECTED" && !req.rejectionReason.isNullOrBlank()) {
                Text(
                    text = req.rejectionReason,
                    color = RoseGlow,
                    fontSize = 11.sp
                )
            }

            if (isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("approve_request_leave_${req.id}")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(str("approve"), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onRejectClick,
                        border = BorderStroke(1.dp, RoseGlow),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reject_request_leave_${req.id}")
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

@Composable
private fun RejectReasonModal(
    title: String,
    reason: String,
    onReasonChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = RoseGlow, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { onReasonChange(it.take(300)) },
                label = { Text(str("reject_reason_hint")) },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("request_reject_reason_input")
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_reject_request_button")
            ) {
                Text(str("reject"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(str("cancel"), color = TextSecondary)
            }
        },
        containerColor = Slate900
    )
}
