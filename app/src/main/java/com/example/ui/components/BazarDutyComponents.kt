package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.data.model.BazarDuty
import com.example.data.model.MessMember
import com.example.ui.theme.*
import com.example.util.MessDateHelper
import com.example.util.isBengali
import com.example.util.str

@Composable
fun BazarDutyOverviewCard(
    bazarRoster: List<BazarDuty>,
    isAdmin: Boolean,
    currentUid: String,
    onToggleDone: ((dutyId: String, completed: Boolean) -> Unit)? = null,
    onOpenManage: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bn = isBengali()
    val todayIso = remember { MessDateHelper.currentMessDateIso() }
    val tomorrowIso = remember { MessDateHelper.dateOffsetIso(1) }
    val todayDuty = remember(bazarRoster, todayIso) {
        bazarRoster.firstOrNull { it.date == todayIso }
    }
    val tomorrowDuty = remember(bazarRoster, tomorrowIso) {
        bazarRoster.firstOrNull { it.date == tomorrowIso }
    }

    GlassCard(
        borderColor = CyanGlow.copy(alpha = 0.35f),
        backgroundColor = Slate850,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bazar_duty_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = str("bazar_duty_title"),
                        tint = CyanGlowLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = str("bazar_duty_title"),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isAdmin && onOpenManage != null) {
                    Surface(
                        onClick = onOpenManage,
                        shape = RoundedCornerShape(10.dp),
                        color = CyanGlow.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, CyanGlow.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .testTag("bazar_manage_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditCalendar,
                                contentDescription = str("bazar_manage"),
                                tint = CyanGlowLight,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = str("bazar_manage"),
                                color = CyanGlowLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            BazarDutyDayRow(
                dayLabel = str("today"),
                dateIso = todayIso,
                dateFormatted = MessDateHelper.formatShortDate(todayIso, bn),
                duty = todayDuty,
                canToggle = todayDuty != null && onToggleDone != null && (isAdmin || todayDuty.memberUid == currentUid),
                onToggle = {
                    if (todayDuty != null && onToggleDone != null) {
                        onToggleDone(todayDuty.id, !todayDuty.completed)
                    }
                }
            )

            BazarDutyDayRow(
                dayLabel = str("tomorrow"),
                dateIso = tomorrowIso,
                dateFormatted = MessDateHelper.formatShortDate(tomorrowIso, bn),
                duty = tomorrowDuty,
                canToggle = tomorrowDuty != null && onToggleDone != null && (isAdmin || tomorrowDuty.memberUid == currentUid),
                onToggle = {
                    if (tomorrowDuty != null && onToggleDone != null) {
                        onToggleDone(tomorrowDuty.id, !tomorrowDuty.completed)
                    }
                }
            )
        }
    }
}

@Composable
private fun BazarDutyDayRow(
    dayLabel: String,
    dateIso: String,
    dateFormatted: String,
    duty: BazarDuty?,
    canToggle: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Slate900.copy(alpha = 0.8f),
        border = BorderStroke(
            0.7.dp,
            when {
                duty == null -> Slate700.copy(alpha = 0.5f)
                duty.completed -> EmeraldGlow.copy(alpha = 0.45f)
                else -> AmberGlow.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$dayLabel • $dateFormatted",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = duty?.memberName?.takeIf { it.isNotBlank() } ?: str("bazar_unassigned"),
                    color = if (duty != null) TextPrimary else TextSecondary,
                    fontWeight = if (duty != null) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val note = duty?.note?.trim()
                if (!note.isNullOrBlank()) {
                    Text(
                        text = note,
                        color = CyanGlowLight,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (duty != null) {
                val doneColor = if (duty.completed) EmeraldGlowLight else AmberGlow
                val bgColor = if (duty.completed) EmeraldGlow.copy(alpha = 0.14f) else AmberGlow.copy(alpha = 0.12f)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bgColor,
                    border = BorderStroke(0.75.dp, doneColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("bazar_done_toggle_$dateIso")
                        .then(if (canToggle) Modifier.clickable { onToggle() } else Modifier)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (duty.completed) Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = if (duty.completed) str("bazar_done") else str("bazar_pending"),
                            tint = doneColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (duty.completed) str("bazar_done") else str("bazar_pending"),
                            color = doneColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BazarManageSheet(
    members: List<MessMember>,
    bazarRoster: List<BazarDuty>,
    onDismiss: () -> Unit,
    onSaveDuty: (date: String, memberUid: String, note: String?, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onAutoAssign7Days: (startDate: String, days: Int, onSuccess: (Int) -> Unit, onError: (String) -> Unit) -> Unit,
    onDeleteDuty: (dutyId: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit
) {
    val bn = isBengali()
    val topNotification = LocalTopNotification.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeMembers = remember(members) {
        members.filter { it.status == "ACTIVE" && it.uid.isNotBlank() }
    }
    val dateOptions = remember {
        (0..6).map { offset -> MessDateHelper.dateOffsetIso(offset) }
    }
    val todayIso = dateOptions.firstOrNull() ?: MessDateHelper.currentMessDateIso()
    var selectedDate by remember { mutableStateOf(todayIso) }

    val existingDuty = remember(bazarRoster, selectedDate) {
        bazarRoster.firstOrNull { it.date == selectedDate }
    }
    var selectedMemberUid by remember(selectedDate, existingDuty?.memberUid, activeMembers) {
        mutableStateOf(existingDuty?.memberUid ?: activeMembers.firstOrNull()?.uid.orEmpty())
    }
    var noteText by remember(selectedDate, existingDuty?.note) {
        mutableStateOf(existingDuty?.note.orEmpty())
    }
    var isSaving by remember { mutableStateOf(false) }

    val savedMsg = str("bazar_assigned_saved")
    val autoMsg = str("bazar_auto_assigned")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Slate900,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("bazar_manage_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = str("bazar_duty_title"),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanGlowLight,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        if (isSaving) return@OutlinedButton
                        isSaving = true
                        onAutoAssign7Days(
                            todayIso,
                            7,
                            {
                                isSaving = false
                                topNotification.showSuccess(autoMsg)
                                onDismiss()
                            },
                            { err ->
                                isSaving = false
                                topNotification.showError(err)
                            }
                        )
                    },
                    enabled = !isSaving && activeMembers.isNotEmpty(),
                    border = BorderStroke(0.8.dp, EmeraldGlow.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldGlowLight),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("bazar_auto_assign_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Autorenew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(str("bazar_auto_7d"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = str("bazar_assign_date"),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                fontWeight = FontWeight.SemiBold
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(dateOptions) { iso ->
                    val idx = dateOptions.indexOf(iso)
                    val label = when (idx) {
                        0 -> str("today")
                        1 -> str("tomorrow")
                        else -> MessDateHelper.formatShortDate(iso, bn)
                    }
                    val hasDuty = bazarRoster.any { it.date == iso }
                    val selected = selectedDate == iso
                    FilterChip(
                        selected = selected,
                        onClick = { selectedDate = iso },
                        label = {
                            Text(
                                text = if (hasDuty) "$label •" else label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanGlow.copy(alpha = 0.22f),
                            selectedLabelColor = CyanGlowLight,
                            containerColor = Slate850,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("bazar_date_chip_$iso")
                    )
                }
            }

            if (activeMembers.isEmpty()) {
                Text(
                    text = str("no_active_members"),
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(activeMembers, key = { it.uid }) { member ->
                        val isSelected = selectedMemberUid == member.uid
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) CyanGlow.copy(alpha = 0.16f) else Slate850,
                            border = BorderStroke(
                                0.8.dp,
                                if (isSelected) CyanGlow else Slate700.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedMemberUid = member.uid }
                                .testTag("bazar_member_option_${member.uid}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = member.name,
                                        color = TextPrimary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (member.isOffline) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AmberGlow.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = str("offline_member_badge"),
                                                color = AmberGlow,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = CyanGlowLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it.take(120) },
                label = { Text(str("bazar_note_optional")) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bazar_note_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingDuty != null) {
                    OutlinedButton(
                        onClick = {
                            if (isSaving) return@OutlinedButton
                            isSaving = true
                            onDeleteDuty(
                                existingDuty.id,
                                {
                                    isSaving = false
                                    onDismiss()
                                },
                                { err ->
                                    isSaving = false
                                    topNotification.showError(err)
                                }
                            )
                        },
                        enabled = !isSaving,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow),
                        border = BorderStroke(0.8.dp, RoseGlow.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .testTag("bazar_clear_duty_button")
                    ) {
                        Text(str("bazar_remove_duty"), fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = {
                        if (isSaving || selectedMemberUid.isBlank()) return@Button
                        isSaving = true
                        onSaveDuty(
                            selectedDate,
                            selectedMemberUid,
                            noteText.trim().ifBlank { null },
                            {
                                isSaving = false
                                topNotification.showSuccess(savedMsg)
                                onDismiss()
                            },
                            { err ->
                                isSaving = false
                                topNotification.showError(err)
                            }
                        )
                    },
                    enabled = !isSaving && selectedMemberUid.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = Slate950
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .testTag("bazar_save_duty_button")
                ) {
                    Text(str("save"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
