package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Remove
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
import com.example.data.model.MealDayPlan
import com.example.data.model.MealOffRequest
import com.example.ui.theme.*
import com.example.util.MessDateHelper
import com.example.util.isBengali
import com.example.util.str
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun shiftIsoDate(isoDate: String, deltaDays: Int): String {
    val cal = MessDateHelper.parseIsoCalendar(isoDate) ?: return isoDate
    cal.add(Calendar.DAY_OF_YEAR, deltaDays)
    return MessDateHelper.formatIso(cal)
}

@Composable
fun MemberMealRequestScreen(
    enabledSlots: List<String>,
    customMealName: String,
    myRequests: List<MealOffRequest>,
    onSubmitMealRequest: (
        dayPlans: List<MealDayPlan>,
        reason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val bn = isBengali()
    val messToday = remember { MessDateHelper.currentMessDateIso() }
    val messTomorrow = remember(messToday) { shiftIsoDate(messToday, 1) }

    val availableSlots = remember(enabledSlots) {
        enabledSlots.map { it.uppercase() }.distinct().ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
    }
    val upcoming7Days = remember(messToday) {
        (0..6).map { shiftIsoDate(messToday, it) }
    }

    // Per-date -> (slotKey -> desired count: 0 = Off, 1 = Regular, 2+ = Extra)
    val dayScheduleMap = remember {
        mutableStateMapOf<String, Map<String, Int>>().apply {
            put(messToday, availableSlots.associateWith { 0 })
        }
    }
    var showRangePicker by remember { mutableStateOf(false) }
    var rangeStart by remember { mutableStateOf(messToday) }
    var rangeEnd by remember { mutableStateOf(messTomorrow) }
    var reasonInput by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var feedbackError by remember { mutableStateOf<String?>(null) }
    var feedbackSuccess by remember { mutableStateOf<String?>(null) }

    val breakfastStr = str("breakfast")
    val lunchStr = str("lunch")
    val dinnerStr = str("dinner")
    val customLabel = customMealName.ifBlank { str("custom_meal_default") }
    fun slotDisplayLabel(slotKey: String): String = when (slotKey.uppercase()) {
        "BREAKFAST" -> breakfastStr
        "LUNCH" -> lunchStr
        "DINNER" -> dinnerStr
        else -> customLabel
    }

    val selectedDates = remember(dayScheduleMap.keys.toList()) {
        dayScheduleMap.keys.sorted()
    }

    fun applyQuickPresetToSelected(targetQty: Int) {
        val keys = dayScheduleMap.keys.toList().ifEmpty { listOf(messToday) }
        keys.forEach { d ->
            dayScheduleMap[d] = availableSlots.associateWith { targetQty }
        }
    }

    fun applyCustomRange(from: String, to: String) {
        val dates = MessDateHelper.enumerateDatesInRange(from, to, maxDays = 31)
        if (dates.isNotEmpty()) {
            dayScheduleMap.clear()
            dates.forEach { d ->
                dayScheduleMap[d] = availableSlots.associateWith { 0 }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("meal_off_request_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Card
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CyanGlow.copy(alpha = 0.16f)
            ) {
                Icon(
                    imageVector = Icons.Default.EditCalendar,
                    contentDescription = str("meal_off_request"),
                    tint = CyanGlowLight,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = str("meal_off_request"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                Text(
                    text = str("request_dates"),
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Day Selection Strip + Range Toggle
        GlassCard(
            borderColor = Slate700.copy(alpha = 0.7f),
            backgroundColor = Slate850,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${str("select_days_label")} (${selectedDates.size})",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    FilterChip(
                        selected = showRangePicker,
                        onClick = {
                            showRangePicker = !showRangePicker
                            if (showRangePicker) {
                                applyCustomRange(rangeStart, rangeEnd)
                            }
                        },
                        label = { Text(str("custom_range"), fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("meal_request_range_toggle")
                    )
                }

                // 7-day multi-select grid (2 clean rows of chips)
                val firstRow = upcoming7Days.take(4)
                val secondRow = upcoming7Days.drop(4)
                listOf(firstRow, secondRow).forEach { rowDates ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowDates.forEach { d ->
                            val isSelected = dayScheduleMap.containsKey(d)
                            val dayCal = MessDateHelper.parseIsoCalendar(d)
                            val shortName = when (d) {
                                messToday -> str("today")
                                messTomorrow -> str("tomorrow")
                                else -> if (dayCal != null) {
                                    val locale = if (bn) Locale.forLanguageTag("bn-BD") else Locale.US
                                    SimpleDateFormat("dd MMM", locale).format(dayCal.time)
                                } else d
                            }
                            Surface(
                                onClick = {
                                    if (isSelected) {
                                        if (dayScheduleMap.size > 1) {
                                            dayScheduleMap.remove(d)
                                        }
                                    } else {
                                        dayScheduleMap[d] = availableSlots.associateWith { 0 }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) CyanGlow.copy(alpha = 0.22f) else Slate900,
                                border = BorderStroke(1.dp, if (isSelected) CyanGlowLight else Slate700),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("meal_request_day_chip_$d")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = shortName,
                                        color = if (isSelected) CyanGlowLight else TextSecondary,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (rowDates.size < 4) {
                            Spacer(modifier = Modifier.weight((4 - rowDates.size).toFloat()))
                        }
                    }
                }

                if (showRangePicker) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DateStepperCard(
                            label = str("from_date"),
                            isoDate = rangeStart,
                            isBengali = bn,
                            prevTag = "meal_off_from_prev",
                            nextTag = "meal_off_from_next",
                            onPrev = {
                                val candidate = shiftIsoDate(rangeStart, -1)
                                if (candidate >= messToday) {
                                    rangeStart = candidate
                                    applyCustomRange(rangeStart, rangeEnd)
                                }
                            },
                            onNext = {
                                val candidate = shiftIsoDate(rangeStart, 1)
                                rangeStart = candidate
                                if (rangeEnd < candidate) rangeEnd = candidate
                                applyCustomRange(rangeStart, rangeEnd)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DateStepperCard(
                            label = str("to_date"),
                            isoDate = rangeEnd,
                            isBengali = bn,
                            prevTag = "meal_off_to_prev",
                            nextTag = "meal_off_to_next",
                            onPrev = {
                                val candidate = shiftIsoDate(rangeEnd, -1)
                                if (candidate >= rangeStart) {
                                    rangeEnd = candidate
                                    applyCustomRange(rangeStart, rangeEnd)
                                }
                            },
                            onNext = {
                                val candidate = shiftIsoDate(rangeEnd, 1)
                                if (MessDateHelper.daysInRangeCount(rangeStart, candidate) <= 31) {
                                    rangeEnd = candidate
                                    applyCustomRange(rangeStart, rangeEnd)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Quick Fill Presets for all selected days
                HorizontalDivider(color = Slate700.copy(alpha = 0.5f))
                Text(
                    text = str("quick_apply"),
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = { applyQuickPresetToSelected(0) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = RoseGlow.copy(alpha = 0.16f),
                            contentColor = RoseGlow
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("meal_request_preset_off")
                    ) {
                        Text(str("all_off"), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { applyQuickPresetToSelected(1) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Slate700.copy(alpha = 0.5f),
                            contentColor = TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("meal_request_preset_regular")
                    ) {
                        Text(str("regular_1"), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { applyQuickPresetToSelected(2) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = EmeraldGlow.copy(alpha = 0.18f),
                            contentColor = EmeraldGlowLight
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("meal_request_preset_extra")
                    ) {
                        Text(str("extra_2"), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Organized Per-Day Meal Count Configurator Cards
        selectedDates.forEach { dateIso ->
            val currentMap = dayScheduleMap[dateIso] ?: availableSlots.associateWith { 0 }
            val readableDay = when (dateIso) {
                messToday -> "${str("today")} ($dateIso)"
                messTomorrow -> "${str("tomorrow")} ($dateIso)"
                else -> "${MessDateHelper.formatReadableDate(dateIso, isBengali = bn)} ($dateIso)"
            }
            val totalForDay = currentMap.values.sum()
            val dayBadgeColor = when {
                totalForDay == 0 -> RoseGlow
                currentMap.values.any { it > 1 } -> EmeraldGlowLight
                else -> CyanGlowLight
            }

            GlassCard(
                borderColor = dayBadgeColor.copy(alpha = 0.4f),
                backgroundColor = Slate850,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meal_request_day_card_$dateIso")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = readableDay,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = dayBadgeColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = if (totalForDay == 0) str("opted_off") else "${str("total_label")}: $totalForDay",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = dayBadgeColor,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = Slate700.copy(alpha = 0.5f))

                    availableSlots.forEach { slotKey ->
                        val qty = currentMap[slotKey] ?: 0
                        val stateColor = when {
                            qty == 0 -> RoseGlow
                            qty > 1 -> EmeraldGlowLight
                            else -> CyanGlowLight
                        }
                        val stateLabel = when {
                            qty == 0 -> str("opted_off")
                            qty > 1 -> "${str("meal_extra_badge")} ×$qty"
                            else -> "×1"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slotDisplayLabel(slotKey),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = stateLabel,
                                    color = stateColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // One-tap OFF toggle pill
                                Surface(
                                    onClick = {
                                        val nextVal = if (qty == 0) 1 else 0
                                        dayScheduleMap[dateIso] = currentMap.toMutableMap().apply { put(slotKey, nextVal) }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (qty == 0) RoseGlow.copy(alpha = 0.2f) else Slate900,
                                    border = BorderStroke(1.dp, if (qty == 0) RoseGlow else Slate700),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("meal_request_slot_off_${dateIso}_$slotKey")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(
                                            text = "OFF",
                                            color = if (qty == 0) RoseGlow else TextSecondary,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Slate900,
                                    border = BorderStroke(1.dp, stateColor.copy(alpha = 0.55f))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val nextVal = (qty - 1).coerceAtLeast(0)
                                                dayScheduleMap[dateIso] = currentMap.toMutableMap().apply { put(slotKey, nextVal) }
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("meal_request_slot_dec_${dateIso}_$slotKey")
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = TextPrimary, modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = qty.toString(),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                            color = stateColor,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                val nextVal = (qty + 1).coerceAtMost(10)
                                                dayScheduleMap[dateIso] = currentMap.toMutableMap().apply { put(slotKey, nextVal) }
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("meal_request_slot_inc_${dateIso}_$slotKey")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Increase", tint = EmeraldGlowLight, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = reasonInput,
            onValueChange = { reasonInput = it.take(300) },
            label = { Text(str("reason_optional")) },
            singleLine = false,
            maxLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanGlow,
                unfocusedBorderColor = Slate700,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedLabelColor = CyanGlowLight,
                unfocusedLabelColor = TextSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("meal_off_reason_input")
        )

        feedbackError?.let { err ->
            Text(
                text = err,
                color = RoseGlow,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("meal_off_error_text")
            )
        }

        feedbackSuccess?.let { msg ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGlowLight, modifier = Modifier.size(16.dp))
                Text(
                    text = msg,
                    color = EmeraldGlowLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val submittedMessage = str("meal_off_submitted")
        Button(
            onClick = {
                val plans = selectedDates.map { dateIso ->
                    val map = dayScheduleMap[dateIso] ?: availableSlots.associateWith { 0 }
                    MealDayPlan(date = dateIso, slots = map)
                }
                isSubmitting = true
                feedbackError = null
                feedbackSuccess = null
                onSubmitMealRequest(
                    plans,
                    reasonInput.trim().ifBlank { null },
                    {
                        isSubmitting = false
                        reasonInput = ""
                        feedbackSuccess = submittedMessage
                    },
                    { err ->
                        isSubmitting = false
                        feedbackError = err
                    }
                )
            },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("submit_meal_off_request_button")
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(str("send_meal_off_request"), fontWeight = FontWeight.ExtraBold)
        }

        HorizontalDivider(color = Slate700.copy(alpha = 0.7f))

        Text(
            text = str("my_meal_off_requests"),
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )

        if (myRequests.isEmpty()) {
            Text(
                text = str("no_meal_off_requests"),
                color = TextMuted,
                fontSize = 12.sp
            )
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                myRequests.take(12).forEach { req ->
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
                    val dateText = if (req.startDate == req.endDate) req.startDate else "${req.startDate} → ${req.endDate}"
                    val plans = remember(req, availableSlots) { MessDateHelper.parseDayPlans(req, availableSlots) }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Slate850,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("my_meal_off_item_${req.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dateText,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = typeColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = typeText,
                                            color = typeColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            plans.take(3).forEach { plan ->
                                val slotSummary = plan.slots.entries.joinToString(" • ") { (k, v) ->
                                    "${slotDisplayLabel(k)}: ${if (v <= 0) "OFF" else "×$v"}"
                                }
                                Text(
                                    text = if (plans.size > 1) "${plan.date} → $slotSummary" else slotSummary,
                                    color = CyanGlowLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (plans.size > 3) {
                                Text(
                                    text = "+${plans.size - 3} ${str("days_label")}",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            if (!req.reason.isNullOrBlank()) {
                                Text(
                                    text = req.reason,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (req.status == "REJECTED" && !req.rejectionReason.isNullOrBlank()) {
                                Text(
                                    text = req.rejectionReason,
                                    color = RoseGlow,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateStepperCard(
    label: String,
    isoDate: String,
    isBengali: Boolean,
    prevTag: String,
    nextTag: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Slate900,
        border = BorderStroke(1.dp, Slate700),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPrev,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(prevTag)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(16.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = MessDateHelper.formatReadableDate(isoDate, isBengali = isBengali).substringBefore(","),
                        color = CyanGlowLight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                    Text(
                        text = isoDate,
                        color = TextMuted,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(nextTag)
                ) {
                    Icon(Icons.Default.Add, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
