package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MealEntry
import com.example.ui.theme.*
import com.example.util.MessBillingCycle
import com.example.util.MessDateHelper
import com.example.util.MessDayItem
import com.example.util.isBengali
import com.example.util.str

private data class MealTimelineRecord(
    val day: MessDayItem,
    val totalMeals: Double,
    val slotBreakdown: String,
    val statusText: String,
    val statusType: MealTimelineStatus
)

private enum class MealTimelineStatus {
    RECORDED,
    TODAY_PENDING,
    OFF
}

private fun formatTimelineQty(qty: Double): String {
    return if (qty % 1.0 == 0.0) qty.toInt().toString() else "%.1f".format(qty)
}

@Composable
fun MemberMealHistoryTimeline(
    meals: List<MealEntry>,
    memberUid: String,
    activeCycle: MessBillingCycle,
    enabledSlots: List<String> = listOf("BREAKFAST", "LUNCH", "DINNER"),
    customMealName: String = "",
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis(),
    availableCycles: List<MessBillingCycle> = listOf(activeCycle)
) {
    val bn = isBengali()
    val cyclesList = remember(availableCycles, activeCycle) {
        availableCycles.ifEmpty { listOf(activeCycle) }
    }
    var selectedCycleStart by remember(activeCycle.startDate) {
        mutableStateOf(activeCycle.startDate)
    }
    val displayedCycle = cyclesList.firstOrNull { it.startDate == selectedCycleStart } ?: activeCycle

    val activeSlots = remember(enabledSlots) {
        enabledSlots.map { it.uppercase() }.distinct().ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
    }
    val customLabel = customMealName.ifBlank { str("custom_meal_default") }
    val brkLabel = str("breakfast_short")
    val lunLabel = str("lunch_short")
    val dinLabel = str("dinner_short")
    val recordedStatus = str("status_recorded")
    val todayPendingStatus = str("status_pending_today")
    val noMealStatus = str("status_no_meal")

    val cycleDays = remember(displayedCycle, nowMillis, bn) {
        MessDateHelper.cycleDatesUpToToday(
            cycle = displayedCycle,
            nowMillis = nowMillis,
            isBengali = bn
        ).reversed()
    }

    val entryByDate = remember(meals, memberUid) {
        meals.filter { it.memberUid == memberUid }.associateBy { it.date }
    }

    val records = remember(
        cycleDays,
        entryByDate,
        activeSlots,
        brkLabel,
        lunLabel,
        dinLabel,
        customLabel,
        recordedStatus,
        todayPendingStatus,
        noMealStatus
    ) {
        cycleDays.map { day ->
            val entry = entryByDate[day.isoDate]
            val daySum = if (entry == null) {
                0.0
            } else {
                (if ("BREAKFAST" in activeSlots) entry.breakfast else 0.0) +
                    (if ("LUNCH" in activeSlots) entry.lunch else 0.0) +
                    (if ("DINNER" in activeSlots) entry.dinner else 0.0) +
                    (if ("CUSTOM" in activeSlots) entry.snacks else 0.0)
            }
            val breakdownParts = buildList {
                if (entry != null) {
                    if ("BREAKFAST" in activeSlots && entry.breakfast > 0.0) {
                        add("$brkLabel ${formatTimelineQty(entry.breakfast)}")
                    }
                    if ("LUNCH" in activeSlots && entry.lunch > 0.0) {
                        add("$lunLabel ${formatTimelineQty(entry.lunch)}")
                    }
                    if ("DINNER" in activeSlots && entry.dinner > 0.0) {
                        add("$dinLabel ${formatTimelineQty(entry.dinner)}")
                    }
                    if ("CUSTOM" in activeSlots && entry.snacks > 0.0) {
                        add("${customLabel.take(6)} ${formatTimelineQty(entry.snacks)}")
                    }
                }
            }
            val statusType = when {
                daySum > 0.0 -> MealTimelineStatus.RECORDED
                day.isToday -> MealTimelineStatus.TODAY_PENDING
                else -> MealTimelineStatus.OFF
            }
            val statusText = when (statusType) {
                MealTimelineStatus.RECORDED -> recordedStatus
                MealTimelineStatus.TODAY_PENDING -> todayPendingStatus
                MealTimelineStatus.OFF -> noMealStatus
            }
            MealTimelineRecord(
                day = day,
                totalMeals = daySum,
                slotBreakdown = breakdownParts.joinToString(" • "),
                statusText = statusText,
                statusType = statusType
            )
        }
    }

    val totalCycleMeals = remember(records) { records.sumOf { it.totalMeals } }
    val activeDaysCount = remember(records) { records.count { it.totalMeals > 0.0 } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("member_meal_history_timeline"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(
            borderColor = CyanGlow.copy(alpha = 0.45f),
            backgroundColor = Slate900.copy(alpha = 0.88f),
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("member_meal_history_summary_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = CyanGlowLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = str("my_meal_history_title"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "${displayedCycle.label} • $activeDaysCount/${records.size} ${str("days_label")}",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldGlow.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${formatTimelineQty(totalCycleMeals)} ${str("nav_meal")}",
                        color = EmeraldGlowLight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (cyclesList.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_cycle_chip_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(cyclesList, key = { it.startDate }) { cycle ->
                    val isSelected = cycle.startDate == displayedCycle.startDate
                    Surface(
                        onClick = { selectedCycleStart = cycle.startDate },
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSelected) CyanGlow.copy(alpha = 0.2f) else Slate850,
                        border = BorderStroke(1.dp, if (isSelected) CyanGlowLight else Slate700),
                        modifier = Modifier.testTag("history_cycle_chip_${cycle.startDate}")
                    ) {
                        Text(
                            text = cycle.label,
                            color = if (isSelected) CyanGlowLight else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (records.isEmpty()) {
            EmptyGlassState(
                message = str("cycle_not_started_yet"),
                icon = Icons.Default.Restaurant
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("member_meal_history_timeline_list"),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(
                    items = records,
                    key = { _, item -> item.day.isoDate }
                ) { index, record ->
                    MealTimelineRow(
                        record = record,
                        isFirst = index == 0,
                        isLast = index == records.lastIndex,
                        isBengali = bn
                    )
                }
            }
        }
    }
}

@Composable
private fun MealTimelineRow(
    record: MealTimelineRecord,
    isFirst: Boolean,
    isLast: Boolean,
    isBengali: Boolean
) {
    val accent = when (record.statusType) {
        MealTimelineStatus.RECORDED -> EmeraldGlowLight
        MealTimelineStatus.TODAY_PENDING -> AmberGlow
        MealTimelineStatus.OFF -> TextMuted
    }
    val statusIcon = when (record.statusType) {
        MealTimelineStatus.RECORDED -> Icons.Default.CheckCircle
        MealTimelineStatus.TODAY_PENDING -> Icons.Default.Schedule
        MealTimelineStatus.OFF -> Icons.Default.RadioButtonUnchecked
    }
    val borderColor = when (record.statusType) {
        MealTimelineStatus.RECORDED -> EmeraldGlow.copy(alpha = 0.38f)
        MealTimelineStatus.TODAY_PENDING -> AmberGlow.copy(alpha = 0.42f)
        MealTimelineStatus.OFF -> Slate700.copy(alpha = 0.7f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("meal_timeline_item_${record.day.isoDate}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Timeline Rail + Node
        Column(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(if (isFirst) Color.Transparent else Slate700)
            )
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(if (isLast) Color.Transparent else Slate700)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Surface(
            shape = RoundedCornerShape(13.dp),
            color = Slate850.copy(alpha = if (record.statusType == MealTimelineStatus.OFF) 0.65f else 0.95f),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = MessDateHelper.formatReadableDate(record.day.isoDate, isBengali = isBengali),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("meal_timeline_date_${record.day.isoDate}")
                        )
                        if (record.day.isToday) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CyanGlow.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = str("today"),
                                    color = CyanGlowLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (record.slotBreakdown.isNotBlank()) {
                        Text(
                            text = record.slotBreakdown,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = record.day.isoDate,
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Meal Count Pill
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (record.totalMeals > 0.0) CyanGlow.copy(alpha = 0.14f) else Slate800,
                        border = BorderStroke(
                            0.8.dp,
                            if (record.totalMeals > 0.0) CyanGlow.copy(alpha = 0.45f) else Slate700
                        )
                    ) {
                        Text(
                            text = "${formatTimelineQty(record.totalMeals)} ${str("nav_meal")}",
                            color = if (record.totalMeals > 0.0) CyanGlowLight else TextMuted,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("meal_timeline_count_${record.day.isoDate}")
                        )
                    }

                    // Status Pill
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.15f)
                    ) {
                        Row(
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("meal_timeline_status_${record.day.isoDate}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = record.statusText,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
