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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Deposit
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.ModalTopNotificationBanner
import com.example.ui.components.TopNotificationType
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.MessBillingCycle
import com.example.util.MessDateHelper
import com.example.util.PhotoStorageHelper
import com.example.util.str
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepositsTab(
    deposits: List<Deposit>,
    members: List<MessMember>,
    onAddDeposit: (
        memberUid: String,
        memberName: String,
        amount: Double,
        date: String,
        desc: String,
        ref: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onSoftDeleteDeposit: (
        depositId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, onSuccess, _ -> onSuccess() },
    isAdmin: Boolean = true,
    filterMemberUid: String? = null,
    activeCycle: MessBillingCycle? = null
) {
    val langState = LocalLanguage.current
    val topNotification = LocalTopNotification.current
    val todayDate = remember { MessDateHelper.currentMessDateIso() }
    val yesterdayDate = remember { MessDateHelper.dateOffsetIso(-1) }

    var entryTargetMember by remember { mutableStateOf<MessMember?>(null) }
    var historyTargetMember by remember { mutableStateOf<MessMember?>(null) }
    var deleteConfirmDeposit by remember { mutableStateOf<Deposit?>(null) }
    var isDeletingDeposit by remember { mutableStateOf(false) }

    val cycleDeposits = remember(deposits, activeCycle) {
        if (activeCycle == null) deposits
        else deposits.filter { MessDateHelper.isDateInCycle(it.date, activeCycle) }
    }

    val effectiveCycle = remember(activeCycle) {
        activeCycle ?: MessDateHelper.activeCycleRange(null)
    }

    val activeMembers = remember(members, effectiveCycle, cycleDeposits, filterMemberUid) {
        MessDateHelper.resolveMembersForCycle(
            members = members,
            cycle = effectiveCycle,
            cycleMeals = emptyList(),
            cycleDeposits = cycleDeposits.filter { !it.deleted }
        ).let { list ->
            if (filterMemberUid != null) list.filter { it.uid == filterMemberUid } else list
        }
    }

    val activeTotalDeposits = cycleDeposits.filter { dep ->
        !dep.deleted && (filterMemberUid == null || dep.memberUid == filterMemberUid)
    }.sumOf { it.amount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("deposits_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header (cycle badge + total deposits badge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (activeCycle != null) Arrangement.SpaceBetween else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeCycle != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Slate850,
                    border = BorderStroke(0.65.dp, Slate700.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = activeCycle.label,
                        color = CyanGlowLight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EmeraldGlow.copy(alpha = 0.14f),
                border = BorderStroke(0.75.dp, EmeraldGlow.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "${str("total_label")}: ৳${String.format(Locale.US, "%.2f", activeTotalDeposits)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = EmeraldGlowLight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("deposits_total_badge")
                )
            }
        }

        if (activeMembers.isEmpty()) {
            EmptyGlassState(
                message = str("no_active_members"),
                icon = Icons.Default.Savings
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("deposits_member_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(activeMembers, key = { it.uid }) { member ->
                    val memberDeposits = cycleDeposits.filter { it.memberUid == member.uid }
                    val activeMemberTotal = memberDeposits.filter { !it.deleted }.sumOf { it.amount }
                    val activeCount = memberDeposits.count { !it.deleted }

                    GlassCard(
                        borderColor = Slate700.copy(alpha = 0.45f),
                        backgroundColor = Slate850,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (isAdmin && member.status == "ACTIVE") {
                                    entryTargetMember = member
                                } else {
                                    historyTargetMember = member
                                }
                            }
                            .testTag("deposit_member_row_${member.uid}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MemberPhotoAvatar(
                                name = member.name,
                                photoUrl = member.photoUrl,
                                sizeDp = 44
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (member.status != "ACTIVE") {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AmberGlow.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = langState.translateStatus(member.status),
                                                color = AmberGlow,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = langState.translateRole(member.role),
                                        color = CyanGlowLight,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text("•", color = TextMuted, fontSize = 11.sp)
                                    Text(
                                        text = "$activeCount ${str("deposit_count_suffix")}",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldGlow.copy(alpha = 0.13f),
                                border = BorderStroke(0.65.dp, EmeraldGlow.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "৳${String.format(Locale.US, "%.2f", activeMemberTotal)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = EmeraldGlowLight,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            IconButton(
                                onClick = { historyTargetMember = member },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("deposit_member_menu_${member.uid}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = str("deposit_history"),
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet: Enter Deposit for Selected Member
    entryTargetMember?.let { targetMember ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var amountText by remember(targetMember.uid) { mutableStateOf("") }
        var dateText by remember(targetMember.uid) { mutableStateOf(todayDate) }
        var descText by remember(targetMember.uid) { mutableStateOf("") }
        var refText by remember(targetMember.uid) { mutableStateOf("") }
        var isSaving by remember(targetMember.uid) { mutableStateOf(false) }
        var modalError by remember(targetMember.uid) { mutableStateOf<String?>(null) }
        var showDatePicker by remember(targetMember.uid) { mutableStateOf(false) }

        val depositSavedMsg = str("deposit_saved")
        val invalidAmountMsg = str("error_invalid_amount")
        val invalidDateMsg = str("error_invalid_date")
        val savingDotsLabel = str("saving_dots")

        val normalizedDate = MessDateHelper.normalizeIsoDate(dateText)
        val parsedAmount = MessDateHelper.parseLocalizedDouble(amountText)
        val outsideCycle = activeCycle != null &&
            normalizedDate != null &&
            !MessDateHelper.isDateInCycle(normalizedDate, activeCycle)

        ModalBottomSheet(
            onDismissRequest = { if (!isSaving) entryTargetMember = null },
            sheetState = sheetState,
            containerColor = Slate900,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("deposit_entry_bottom_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModalTopNotificationBanner(
                    message = modalError,
                    type = TopNotificationType.ERROR,
                    onDismiss = { modalError = null }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberPhotoAvatar(
                        name = targetMember.name,
                        photoUrl = targetMember.photoUrl,
                        sizeDp = 46
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = targetMember.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = str("record_member_deposit"),
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldGlowLight
                        )
                    }
                    IconButton(
                        onClick = { if (!isSaving) entryTargetMember = null },
                        enabled = !isSaving
                    ) {
                        Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                    }
                }

                HorizontalDivider(color = Slate700.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("500", "1000", "1500", "2000").forEach { preset ->
                        val selected = MessDateHelper.normalizeDigits(amountText.trim()) == preset
                        Surface(
                            onClick = {
                                if (!isSaving) {
                                    amountText = preset
                                    modalError = null
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) EmeraldGlow.copy(alpha = 0.2f) else Slate850,
                            border = BorderStroke(0.75.dp, if (selected) EmeraldGlow else Slate700.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = "৳$preset",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (selected) EmeraldGlowLight else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        modalError = null
                    },
                    enabled = !isSaving,
                    label = { Text(str("deposit_amount")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_deposit_amount")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            modalError = null
                        },
                        enabled = !isSaving,
                        label = { Text(str("date_iso")) },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { if (!isSaving) showDatePicker = true },
                                enabled = !isSaving
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = str("pick_date"),
                                    tint = CyanGlowLight
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_deposit_date")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            str("today") to todayDate,
                            str("yesterday") to yesterdayDate
                        ).forEach { (label, iso) ->
                            val selected = normalizedDate == iso
                            Surface(
                                onClick = {
                                    if (!isSaving) {
                                        dateText = iso
                                        modalError = null
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) CyanGlow.copy(alpha = 0.16f) else Slate850,
                                border = BorderStroke(0.65.dp, if (selected) CyanGlow.copy(alpha = 0.6f) else Slate700.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) CyanGlowLight else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (outsideCycle) {
                        ModalTopNotificationBanner(
                            message = "${str("date_outside_cycle_warning")} (${activeCycle?.label ?: ""})",
                            type = TopNotificationType.WARNING
                        )
                    }
                }

                OutlinedTextField(
                    value = descText,
                    onValueChange = {
                        descText = it
                        modalError = null
                    },
                    enabled = !isSaving,
                    label = { Text(str("description_note")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_deposit_desc")
                )

                OutlinedTextField(
                    value = refText,
                    onValueChange = {
                        refText = it
                        modalError = null
                    },
                    enabled = !isSaving,
                    label = { Text(str("trx_reference")) },
                    placeholder = { Text("bKash / Nagad") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_deposit_ref")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { entryTargetMember = null },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Slate600),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(str("cancel"), color = TextSecondary)
                    }

                    Button(
                        onClick = {
                            val amount = parsedAmount
                            val validDate = normalizedDate
                            when {
                                amount == null || amount <= 0.0 -> {
                                    modalError = invalidAmountMsg
                                    topNotification.showError(invalidAmountMsg)
                                }
                                validDate == null -> {
                                    modalError = invalidDateMsg
                                    topNotification.showError(invalidDateMsg)
                                }
                                else -> {
                                    isSaving = true
                                    modalError = null
                                    onAddDeposit(
                                        targetMember.uid,
                                        targetMember.name,
                                        amount,
                                        validDate,
                                        descText.trim(),
                                        refText.trim().ifBlank { null },
                                        {
                                            isSaving = false
                                            entryTargetMember = null
                                            topNotification.showSuccess(depositSavedMsg)
                                        },
                                        { err ->
                                            isSaving = false
                                            modalError = err
                                            topNotification.showError(err)
                                        }
                                    )
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldGlow,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("save_deposit_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(savingDotsLabel, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(str("save_deposit"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showDatePicker) {
            val initialMillis = remember(normalizedDate) {
                isoToUtcMillis(normalizedDate ?: todayDate)
            }
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateText = utcMillisToIso(millis)
                            modalError = null
                        }
                        showDatePicker = false
                    }) {
                        Text(str("confirm"), color = CyanGlowLight, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text(str("cancel"), color = TextSecondary)
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }

    // Bottom Sheet: Member Deposit History (shows soft-deleted items as faded dead rows)
    historyTargetMember?.let { targetMember ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val memberHistory = cycleDeposits
            .filter { it.memberUid == targetMember.uid }
            .sortedWith(compareByDescending<Deposit> { it.date }.thenByDescending { it.timestamp })
        val activeMemberTotal = memberHistory.filter { !it.deleted }.sumOf { it.amount }

        ModalBottomSheet(
            onDismissRequest = { historyTargetMember = null },
            sheetState = sheetState,
            containerColor = Slate900,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .testTag("deposit_history_bottom_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        MemberPhotoAvatar(
                            name = targetMember.name,
                            photoUrl = targetMember.photoUrl,
                            sizeDp = 42
                        )
                        Column {
                            Text(
                                text = targetMember.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${str("deposit_history")} • ৳${String.format(Locale.US, "%.2f", activeMemberTotal)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = EmeraldGlowLight,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(
                        onClick = { historyTargetMember = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                    }
                }

                HorizontalDivider(color = Slate700.copy(alpha = 0.6f))

                if (memberHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(str("no_deposits_yet"), color = TextSecondary)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(memberHistory, key = { it.id }) { dep ->
                            val isDead = dep.deleted
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDead) Slate950.copy(alpha = 0.5f) else Slate850,
                                border = BorderStroke(
                                    width = 0.75.dp,
                                    color = if (isDead) Slate700.copy(alpha = 0.35f) else Slate700.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (isDead) 0.45f else 1f)
                                    .testTag("deposit_history_row_${dep.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = dep.date,
                                                color = if (isDead) TextMuted else CyanGlowLight,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = if (isDead) TextDecoration.LineThrough else null
                                            )
                                            if (isDead) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Slate800
                                                ) {
                                                    Text(
                                                        text = str("deleted_badge"),
                                                        color = TextMuted,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                            .testTag("deposit_deleted_badge_${dep.id}")
                                                    )
                                                }
                                            }
                                        }

                                        if (dep.description.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = dep.description,
                                                color = if (isDead) TextMuted else TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                textDecoration = if (isDead) TextDecoration.LineThrough else null
                                            )
                                        }

                                        if (!dep.reference.isNullOrBlank()) {
                                            Text(
                                                text = "${str("ref_label")}: ${dep.reference}",
                                                color = if (isDead) TextMuted else TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }

                                    Text(
                                        text = "+৳${String.format(Locale.US, "%.2f", dep.amount)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (isDead) TextMuted else EmeraldGlowLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        textDecoration = if (isDead) TextDecoration.LineThrough else null
                                    )

                                    if (isAdmin && !isDead) {
                                        IconButton(
                                            onClick = { deleteConfirmDeposit = dep },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("soft_delete_deposit_${dep.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = str("delete"),
                                                tint = RoseGlow,
                                                modifier = Modifier.size(20.dp)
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

    // Soft-delete confirmation dialog
    deleteConfirmDeposit?.let { target ->
        val deletedMsg = str("deposit_deleted")
        AlertDialog(
            onDismissRequest = { if (!isDeletingDeposit) deleteConfirmDeposit = null },
            containerColor = Slate900,
            title = {
                Text(
                    text = str("confirm_delete_deposit"),
                    color = RoseGlow,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.memberName} • ৳${String.format(Locale.US, "%.2f", target.amount)} (${target.date})",
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = str("confirm_delete_deposit_desc"),
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDeletingDeposit,
                    onClick = {
                        isDeletingDeposit = true
                        onSoftDeleteDeposit(
                            target.id,
                            {
                                isDeletingDeposit = false
                                deleteConfirmDeposit = null
                                topNotification.showSuccess(deletedMsg)
                            },
                            { err ->
                                isDeletingDeposit = false
                                topNotification.showError(err)
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoseGlow,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_soft_delete_deposit_button")
                ) {
                    Text(if (isDeletingDeposit) str("saving_dots") else str("delete"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingDeposit,
                    onClick = { deleteConfirmDeposit = null }
                ) {
                    Text(str("cancel"), color = TextSecondary)
                }
            }
        )
    }
}

private fun isoToUtcMillis(isoDate: String): Long {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        sdf.parse(MessDateHelper.normalizeDigits(isoDate.trim()))?.time ?: System.currentTimeMillis()
    } catch (_: Exception) {
        System.currentTimeMillis()
    }
}

private fun utcMillisToIso(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}

@Composable
internal fun MemberPhotoAvatar(
    name: String,
    photoUrl: String?,
    sizeDp: Int = 44
) {
    val imageModel = remember(photoUrl) { PhotoStorageHelper.resolveImageModel(photoUrl) }
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Surface(
        shape = CircleShape,
        color = Slate800,
        border = BorderStroke(0.8.dp, Slate700.copy(alpha = 0.7f)),
        modifier = Modifier.size(sizeDp.dp)
    ) {
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(CyanGlow, EmeraldGlow))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (sizeDp * 0.4f).sp
                )
            }
        }
    }
}
