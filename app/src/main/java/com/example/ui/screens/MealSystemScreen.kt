package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Mess
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.theme.*
import com.example.util.MessDateHelper
import com.example.util.isBengali
import com.example.util.str
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class CycleDateTarget {
    START,
    END
}

@Composable
fun MealSystemScreen(
    mess: Mess?,
    onSaveMealSystem: (
        mealCountPerDay: Int,
        enabledMealSlots: List<String>,
        customMealName: String,
        cycleStartDate: String,
        cycleEndDate: String,
        allowMemberSelfMeal: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    val topNotification = LocalTopNotification.current
    val bn = isBengali()

    val initialSlots = remember(mess?.id, mess?.enabledMealSlots) {
        (mess?.enabledMealSlots ?: listOf("BREAKFAST", "LUNCH", "DINNER"))
            .map { it.uppercase() }
            .distinct()
    }
    val initialCycle = remember(mess?.id, mess?.cycleStartDate, mess?.cycleEndDate) {
        MessDateHelper.activeCycleRange(mess)
    }

    var selectedCount by remember(mess?.id, mess?.mealCountPerDay) {
        mutableIntStateOf((mess?.mealCountPerDay ?: initialSlots.size.coerceIn(2, 4)).coerceIn(2, 4))
    }
    var breakfastEnabled by remember(mess?.id, initialSlots) {
        mutableStateOf("BREAKFAST" in initialSlots)
    }
    var lunchEnabled by remember(mess?.id, initialSlots) {
        mutableStateOf("LUNCH" in initialSlots)
    }
    var dinnerEnabled by remember(mess?.id, initialSlots) {
        mutableStateOf("DINNER" in initialSlots)
    }
    var customEnabled by remember(mess?.id, initialSlots) {
        mutableStateOf("CUSTOM" in initialSlots || selectedCount == 4)
    }
    var customName by remember(mess?.id, mess?.customMealName) {
        mutableStateOf(mess?.customMealName.orEmpty())
    }
    var cycleStartDate by remember(mess?.id, initialCycle.startDate) {
        mutableStateOf(initialCycle.startDate)
    }
    var cycleEndDate by remember(mess?.id, initialCycle.endDate) {
        mutableStateOf(initialCycle.endDate)
    }
    var allowMemberSelfMeal by remember(mess?.id, mess?.allowMemberSelfMeal) {
        mutableStateOf(mess?.allowMemberSelfMeal ?: true)
    }
    var pickerTarget by remember { mutableStateOf<CycleDateTarget?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun applyPreset(count: Int) {
        selectedCount = count
        errorMsg = null
        when (count) {
            2 -> {
                breakfastEnabled = false
                lunchEnabled = true
                dinnerEnabled = true
                customEnabled = false
            }
            3 -> {
                breakfastEnabled = true
                lunchEnabled = true
                dinnerEnabled = true
                customEnabled = false
            }
            4 -> {
                breakfastEnabled = true
                lunchEnabled = true
                dinnerEnabled = true
                customEnabled = true
            }
        }
    }

    fun buildSlotList(): List<String> {
        val list = mutableListOf<String>()
        if (breakfastEnabled) list.add("BREAKFAST")
        if (lunchEnabled) list.add("LUNCH")
        if (dinnerEnabled) list.add("DINNER")
        if (customEnabled) list.add("CUSTOM")
        return list
    }

    val isRangeValid = MessDateHelper.isValidIsoDate(cycleStartDate) &&
        MessDateHelper.isValidIsoDate(cycleEndDate) &&
        cycleEndDate >= cycleStartDate
    val rangeDays = if (isRangeValid) MessDateHelper.daysInRangeCount(cycleStartDate, cycleEndDate) else 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("meal_system_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact Mess Management Card: Daily Meal Presets + 2x2 Slot Grid
        item {
            GlassCard(
                borderColor = AmberGlow.copy(alpha = 0.45f),
                backgroundColor = Slate850,
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmberGlow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = str("meal_system_title"),
                                tint = AmberGlow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = str("meal_system_title"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary
                            )
                            Text(
                                text = str("meals_per_day"),
                                color = CyanGlowLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MealCountPresetChip(
                            label = str("two_meals"),
                            selected = selectedCount == 2,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("meal_system_preset_2"),
                            onClick = { applyPreset(2) }
                        )
                        MealCountPresetChip(
                            label = str("three_meals"),
                            selected = selectedCount == 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("meal_system_preset_3"),
                            onClick = { applyPreset(3) }
                        )
                        MealCountPresetChip(
                            label = str("four_meals"),
                            selected = selectedCount == 4,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("meal_system_preset_4"),
                            onClick = { applyPreset(4) }
                        )
                    }

                    HorizontalDivider(color = Slate700.copy(alpha = 0.6f))

                    Text(
                        text = str("active_meal_slots"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlowLight
                    )

                    // Compact 2x2 Grid for Meal Slots
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactMealSlotTile(
                            label = str("breakfast"),
                            icon = Icons.Default.WbSunny,
                            tint = AmberGlow,
                            checked = breakfastEnabled,
                            testTag = "meal_system_switch_breakfast",
                            modifier = Modifier.weight(1f),
                            onCheckedChange = {
                                breakfastEnabled = it
                                selectedCount = buildSlotList().size.coerceIn(1, 4)
                                errorMsg = null
                            }
                        )
                        CompactMealSlotTile(
                            label = str("lunch"),
                            icon = Icons.Default.LunchDining,
                            tint = CyanGlowLight,
                            checked = lunchEnabled,
                            testTag = "meal_system_switch_lunch",
                            modifier = Modifier.weight(1f),
                            onCheckedChange = {
                                lunchEnabled = it
                                selectedCount = buildSlotList().size.coerceIn(1, 4)
                                errorMsg = null
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactMealSlotTile(
                            label = str("dinner"),
                            icon = Icons.Default.NightsStay,
                            tint = EmeraldGlowLight,
                            checked = dinnerEnabled,
                            testTag = "meal_system_switch_dinner",
                            modifier = Modifier.weight(1f),
                            onCheckedChange = {
                                dinnerEnabled = it
                                selectedCount = buildSlotList().size.coerceIn(1, 4)
                                errorMsg = null
                            }
                        )
                        CompactMealSlotTile(
                            label = customName.ifBlank { str("custom_meal_default") },
                            icon = Icons.Default.Fastfood,
                            tint = PurpleGlowLight,
                            checked = customEnabled,
                            testTag = "meal_system_switch_custom",
                            modifier = Modifier.weight(1f),
                            onCheckedChange = {
                                customEnabled = it
                                selectedCount = buildSlotList().size.coerceIn(1, 4)
                                errorMsg = null
                            }
                        )
                    }

                    if (customEnabled) {
                        OutlinedTextField(
                            value = customName,
                            onValueChange = {
                                customName = it
                                errorMsg = null
                            },
                            label = { Text(str("custom_4th_meal_name")) },
                            placeholder = { Text(str("custom_4th_meal_hint")) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = PurpleGlowLight)
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PurpleGlowLight,
                                unfocusedBorderColor = Slate600
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("meal_system_custom_name_input")
                        )
                    }
                }
            }
        }

        // Member Self Meal Entry Control Card (ON/OFF by Admin)
        item {
            GlassCard(
                borderColor = if (allowMemberSelfMeal) EmeraldGlow.copy(alpha = 0.45f) else AmberGlow.copy(alpha = 0.45f),
                backgroundColor = Slate850,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.testTag("mess_management_self_meal_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            allowMemberSelfMeal = !allowMemberSelfMeal
                            errorMsg = null
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background((if (allowMemberSelfMeal) EmeraldGlow else AmberGlow).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (allowMemberSelfMeal) Icons.Default.HowToReg else Icons.Default.Lock,
                            contentDescription = str("member_self_meal_title"),
                            tint = if (allowMemberSelfMeal) EmeraldGlowLight else AmberGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = str("member_self_meal_title"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (allowMemberSelfMeal) str("member_self_meal_on_desc") else str("member_self_meal_off_desc"),
                            color = if (allowMemberSelfMeal) EmeraldGlowLight else AmberGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Switch(
                        checked = allowMemberSelfMeal,
                        onCheckedChange = {
                            allowMemberSelfMeal = it
                            errorMsg = null
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = EmeraldGlow,
                            uncheckedThumbColor = Slate300,
                            uncheckedTrackColor = Slate700
                        ),
                        modifier = Modifier.testTag("meal_system_allow_member_self_meal_switch")
                    )
                }
            }
        }

        // Mess Billing Cycle / Custom Date Range Card (From Month/Date -> Upcoming Month/Date)
        item {
            GlassCard(
                borderColor = CyanGlow.copy(alpha = 0.42f),
                backgroundColor = Slate850,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.testTag("mess_period_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = str("mess_period_title"),
                                tint = CyanGlowLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = str("mess_period_title"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = {
                                val (defStart, defEnd) = MessDateHelper.defaultMonthRange()
                                cycleStartDate = defStart
                                cycleEndDate = defEnd
                                errorMsg = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Slate900,
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cycle_preset_calendar_month")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = str("cycle_full_month_btn"),
                                    color = CyanGlowLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CycleDateTile(
                            label = str("cycle_from_label"),
                            value = MessDateHelper.formatShortDate(cycleStartDate, bn),
                            accent = CyanGlowLight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cycle_start_date_button"),
                            onClick = { pickerTarget = CycleDateTarget.START }
                        )
                        CycleDateTile(
                            label = str("cycle_to_label"),
                            value = MessDateHelper.formatShortDate(cycleEndDate, bn),
                            accent = EmeraldGlowLight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cycle_end_date_button"),
                            onClick = { pickerTarget = CycleDateTarget.END }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isRangeValid) EmeraldGlow.copy(alpha = 0.12f) else RoseGlow.copy(alpha = 0.15f),
                        border = BorderStroke(
                            1.dp,
                            if (isRangeValid) EmeraldGlow.copy(alpha = 0.35f) else RoseGlow.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isRangeValid) {
                                    MessDateHelper.formatCycleLabel(cycleStartDate, cycleEndDate, bn)
                                } else {
                                    str("cycle_invalid_range_error")
                                },
                                color = if (isRangeValid) EmeraldGlowLight else RoseGlow,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (isRangeValid) {
                                Text(
                                    text = "$rangeDays ${str("days_label")}",
                                    color = CyanGlowLight,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            item {
                Text(
                    text = errorMsg!!,
                    color = RoseGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        item {
            val savedToastText = str("meal_system_saved")
            val activeSlotsErrorText = str("active_meal_slots")
            val invalidRangeErrorText = str("cycle_invalid_range_error")
            Button(
                onClick = {
                    val slots = buildSlotList()
                    if (slots.isEmpty()) {
                        errorMsg = activeSlotsErrorText
                        return@Button
                    }
                    if (!isRangeValid) {
                        errorMsg = invalidRangeErrorText
                        return@Button
                    }
                    isSaving = true
                    errorMsg = null
                    val resolvedCount = slots.size.coerceIn(1, 4)
                    val trimmedCustom = if (customEnabled) customName.trim() else ""
                    onSaveMealSystem(
                        resolvedCount,
                        slots,
                        trimmedCustom,
                        cycleStartDate,
                        cycleEndDate,
                        allowMemberSelfMeal,
                        {
                            isSaving = false
                            topNotification.showSuccess(savedToastText)
                        },
                        { err ->
                            isSaving = false
                            errorMsg = err
                            topNotification.showError(err)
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
                    .testTag("meal_system_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.Black,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(str("saving"), fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(str("save_meal_system"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    pickerTarget?.let { target ->
        val initialIso = if (target == CycleDateTarget.START) cycleStartDate else cycleEndDate
        CycleDatePickerDialog(
            title = if (target == CycleDateTarget.START) str("cycle_from_label") else str("cycle_to_label"),
            initialIsoDate = initialIso,
            isBengali = bn,
            onDismiss = { pickerTarget = null },
            onConfirm = { pickedIso ->
                if (target == CycleDateTarget.START) {
                    cycleStartDate = pickedIso
                } else {
                    cycleEndDate = pickedIso
                }
                errorMsg = null
                pickerTarget = null
            }
        )
    }
}

@Composable
private fun MealCountPresetChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CyanGlow.copy(alpha = 0.22f) else Slate900.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, if (selected) CyanGlow else Slate700),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                color = if (selected) CyanGlowLight else TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactMealSlotTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    checked: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Slate900.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, if (checked) tint.copy(alpha = 0.5f) else Slate700),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                color = if (checked) TextPrimary else TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier
                    .scale(0.78f)
                    .testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = tint,
                    uncheckedTrackColor = Slate700
                )
            )
        }
    }
}

@Composable
private fun CycleDateTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Slate900.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = value,
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CycleDatePickerDialog(
    title: String,
    initialIsoDate: String,
    isBengali: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val initialCal = remember(initialIsoDate) {
        MessDateHelper.parseIsoCalendar(initialIsoDate) ?: Calendar.getInstance()
    }
    var displayedYear by remember(initialIsoDate) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayedMonth by remember(initialIsoDate) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedIso by remember(initialIsoDate) { mutableStateOf(MessDateHelper.formatIso(initialCal)) }

    val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
    val monthCal = remember(displayedYear, displayedMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val monthLabel = remember(displayedYear, displayedMonth, isBengali) {
        SimpleDateFormat("MMMM yyyy", locale).format(monthCal.time)
    }
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOffset = monthCal.get(Calendar.DAY_OF_WEEK) - 1 // Sunday = 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Slate900,
        title = {
            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            val prev = (monthCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                            displayedYear = prev.get(Calendar.YEAR)
                            displayedMonth = prev.get(Calendar.MONTH)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cycle_picker_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = str("back"),
                            tint = CyanGlowLight
                        )
                    }

                    Text(
                        text = monthLabel,
                        color = CyanGlowLight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )

                    IconButton(
                        onClick = {
                            val next = (monthCal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
                            displayedYear = next.get(Calendar.YEAR)
                            displayedMonth = next.get(Calendar.MONTH)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cycle_picker_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = str("proceed_next"),
                            tint = CyanGlowLight
                        )
                    }
                }

                // Weekday Header
                val dayHeaders = listOf("S", "M", "T", "W", "T", "F", "S")
                Row(modifier = Modifier.fillMaxWidth()) {
                    dayHeaders.forEach { d ->
                        Text(
                            text = d,
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 7-Column Calendar Grid
                val totalCells = firstDayOffset + daysInMonth
                val rowCount = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - firstDayOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellCal = (monthCal.clone() as Calendar).apply {
                                        set(Calendar.DAY_OF_MONTH, dayNum)
                                    }
                                    val cellIso = MessDateHelper.formatIso(cellCal)
                                    val isSelected = cellIso == selectedIso
                                    Surface(
                                        onClick = { selectedIso = cellIso },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) CyanGlow else Slate850,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) CyanGlowLight else Slate700.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("cycle_picker_day_$dayNum")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$dayNum",
                                                color = if (isSelected) Color.Black else TextPrimary,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedIso) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cycle_picker_confirm")
            ) {
                Text(str("confirm"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(str("cancel"), color = TextSecondary)
            }
        }
    )
}
