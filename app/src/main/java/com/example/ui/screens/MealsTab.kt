package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MealEntry
import com.example.data.model.MealOffRequest
import com.example.data.model.MealSlot
import com.example.data.model.Mess
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.MemberMealHistoryTimeline
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.MessBillingCycle
import com.example.util.MessDateHelper
import com.example.util.MessDayItem
import com.example.util.ShareTextHelper
import com.example.util.isBengali
import com.example.util.str
import kotlinx.coroutines.delay
import java.util.Locale

private fun formatMealQty(qty: Double): String {
    return if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format(Locale.US, "%.1f", qty)
}

private fun MealEntry.sumForActiveSlots(activeSlots: List<String>): Double {
    return (if ("BREAKFAST" in activeSlots) breakfast else 0.0) +
        (if ("LUNCH" in activeSlots) lunch else 0.0) +
        (if ("DINNER" in activeSlots) dinner else 0.0) +
        (if ("CUSTOM" in activeSlots) snacks else 0.0)
}

enum class MemberMealSubTab {
    DAILY,
    HISTORY,
    LEDGER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsTab(
    members: List<MessMember>,
    meals: List<MealEntry>,
    onAddMeal: (memberUid: String, memberName: String, date: String, b: Double, l: Double, d: Double, s: Double, reason: String?, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onDeleteMeal: (mealId: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    isAdmin: Boolean = true,
    currentUid: String = "",
    isMealSyncing: Boolean = false,
    enabledSlots: List<String> = listOf("BREAKFAST", "LUNCH", "DINNER"),
    customMealName: String = "",
    activeCycle: MessBillingCycle? = null,
    mess: Mess? = null,
    initialShowMyHistory: Boolean = false,
    initialMemberSubTab: MemberMealSubTab = MemberMealSubTab.DAILY,
    allowMemberSelfMeal: Boolean = true,
    ledgerContent: (@Composable () -> Unit)? = null,
    onToggleDailyMeal: (slot: MealSlot, optedIn: Boolean, date: String) -> Unit = { _, _, _ -> },
    mealOffRequests: List<MealOffRequest> = emptyList(),
    onReviewMealOffRequest: ((
        requestId: String,
        approved: Boolean,
        rejectionReason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onSetAllMembersMeals: ((
        date: String,
        activeSlots: List<String>,
        turnOn: Boolean,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onSetSelfAllMealsOn: ((
        date: String,
        activeSlots: List<String>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null
) {
    val context = LocalContext.current
    val topNotification = LocalTopNotification.current
    val bn = isBengali()
    val langState = LocalLanguage.current
    val activeSlots = remember(enabledSlots) {
        enabledSlots.map { it.uppercase() }.distinct().ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
    }
    val customLabel = customMealName.ifBlank { str("custom_meal_default") }
    val pendingMealOff = remember(mealOffRequests) {
        mealOffRequests.filter { it.status == "PENDING" }
    }
    var rejectTargetRequestId by remember { mutableStateOf<String?>(null) }
    var rejectReasonInput by remember { mutableStateOf("") }
    var showConfirmAllOffDialog by remember { mutableStateOf(false) }

    // Operational mess clock rolls over cleanly at 5:00 AM every day
    var messNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val currentMessTodayIso = remember(messNowMillis) { MessDateHelper.currentMessDateIso(messNowMillis) }
    var selectedDate by remember { mutableStateOf(currentMessTodayIso) }
    var expandedGuestUid by remember { mutableStateOf<String?>(null) }
    var showMonthlySheet by remember { mutableStateOf(false) }
    val resolvedInitialSubTab = if (initialShowMyHistory) MemberMealSubTab.HISTORY else initialMemberSubTab
    var memberSubTab by remember(resolvedInitialSubTab) {
        mutableStateOf(if (isAdmin) MemberMealSubTab.DAILY else resolvedInitialSubTab)
    }

    LaunchedEffect(Unit) {
        while (true) {
            val prevToday = MessDateHelper.currentMessDateIso(messNowMillis)
            val waitMs = MessDateHelper.millisUntilNextFiveAm(messNowMillis)
            delay(waitMs)
            val nextNow = System.currentTimeMillis()
            val nextToday = MessDateHelper.currentMessDateIso(nextNow)
            messNowMillis = nextNow
            if (selectedDate == prevToday) {
                selectedDate = nextToday
            }
        }
    }

    val weekDays = remember(messNowMillis, bn) {
        MessDateHelper.lastSevenMessDays(nowMillis = messNowMillis, isBengali = bn)
    }

    val mealsForSelectedDate = remember(meals, selectedDate) {
        meals.filter { it.date == selectedDate }
    }
    val activeMembers = remember(members, mealsForSelectedDate, selectedDate) {
        MessDateHelper.resolveMembersForDate(
            members = members,
            dateMeals = mealsForSelectedDate,
            dateIso = selectedDate
        )
    }
    val availableCycles = remember(mess, meals, messNowMillis, bn) {
        MessDateHelper.availableLedgerCycles(
            mess = mess,
            meals = meals,
            expenses = emptyList(),
            deposits = emptyList(),
            nowMillis = messNowMillis,
            isBengali = bn
        )
    }

    val selectedDayTotal = remember(mealsForSelectedDate, activeSlots) {
        mealsForSelectedDate.sumOf { it.sumForActiveSlots(activeSlots) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("daily_meal_logging_screen"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Clean Action Bar: Member gets [Daily | My History | Ledger] (no calendar button, no count badge); Admin keeps Date + Monthly Log + Day Total
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isAdmin) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Slate850,
                    border = BorderStroke(1.dp, Slate700),
                    modifier = Modifier.weight(1.9f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Button(
                            onClick = { memberSubTab = MemberMealSubTab.DAILY },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (memberSubTab == MemberMealSubTab.DAILY) CyanGlow else Color.Transparent,
                                contentColor = if (memberSubTab == MemberMealSubTab.DAILY) Color.Black else TextSecondary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("member_meals_mode_daily")
                        ) {
                            Text(
                                text = str("meal_mode_daily"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { memberSubTab = MemberMealSubTab.HISTORY },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (memberSubTab == MemberMealSubTab.HISTORY) CyanGlow else Color.Transparent,
                                contentColor = if (memberSubTab == MemberMealSubTab.HISTORY) Color.Black else TextSecondary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("member_meals_mode_history")
                        ) {
                            Text(
                                text = str("meal_mode_history"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (isMealSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = AmberGlow
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }

                val isLedgerActive = memberSubTab == MemberMealSubTab.LEDGER
                FilledTonalButton(
                    onClick = { memberSubTab = MemberMealSubTab.LEDGER },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isLedgerActive) EmeraldGlow else EmeraldGlow.copy(alpha = 0.16f),
                        contentColor = if (isLedgerActive) Color.Black else EmeraldGlowLight
                    ),
                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = if (isLedgerActive) 0.9f else 0.45f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("member_meals_mode_ledger")
                ) {
                    Icon(
                        imageVector = Icons.Default.Assessment,
                        contentDescription = str("meal_mode_ledger"),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = str("meal_mode_ledger"),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = MessDateHelper.formatReadableDate(selectedDate, isBengali = bn),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = CyanGlowLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isMealSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = AmberGlow
                        )
                    }

                    FilledTonalButton(
                        onClick = { showMonthlySheet = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PurpleGlow.copy(alpha = 0.2f),
                            contentColor = PurpleGlowLight
                        ),
                        border = BorderStroke(1.dp, PurpleGlowLight.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("meals_monthly_register_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = str("monthly_meal_register"),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = str("monthly_meal_register"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CyanGlow.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${str("selected_day_meals")}: ${formatMealQty(selectedDayTotal)}",
                            color = CyanGlowLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (!isAdmin && memberSubTab == MemberMealSubTab.LEDGER) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("member_meals_ledger_container")
            ) {
                ledgerContent?.invoke()
            }
        } else if (!isAdmin && memberSubTab == MemberMealSubTab.HISTORY) {
            val effectiveCycle = remember(activeCycle, messNowMillis, bn) {
                activeCycle ?: MessDateHelper.activeCycleRange(null, messNowMillis, bn)
            }
            MemberMealHistoryTimeline(
                meals = meals,
                memberUid = currentUid,
                activeCycle = effectiveCycle,
                enabledSlots = activeSlots,
                customMealName = customLabel,
                nowMillis = messNowMillis,
                availableCycles = availableCycles,
                modifier = Modifier.weight(1f)
            )
        } else {
            // 2. 7-Day Week Calendar Strip (automatically advances every morning at 5:00 AM)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meal_week_calendar_strip"),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                weekDays.forEach { day ->
                    WeekDayChip(
                        day = day,
                        selected = selectedDate == day.isoDate,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedDate = day.isoDate }
                    )
                }
            }

            // 2.1 Scrollable Meal Cards & Members List
            val slotTotals = remember(mealsForSelectedDate) {
                mapOf(
                    "BREAKFAST" to mealsForSelectedDate.sumOf { it.breakfast },
                    "LUNCH" to mealsForSelectedDate.sumOf { it.lunch },
                    "DINNER" to mealsForSelectedDate.sumOf { it.dinner },
                    "CUSTOM" to mealsForSelectedDate.sumOf { it.snacks }
                )
            }
            val copiedMsg = str("copied_to_clipboard")
            val messNameForShare = mess?.name?.ifBlank { "SB-MessMate" } ?: "SB-MessMate"
            val allTurnedOnMsg = str("all_meals_turned_on")
            val alreadyOnMsg = str("all_meals_already_on")
            val activeEditableMembers = remember(activeMembers) {
                activeMembers.filter { it.status == "ACTIVE" }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("meals_member_list"),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (!isAdmin && !allowMemberSelfMeal) {
                    item(key = "self_meal_locked_banner") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AmberGlow.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("member_self_meal_locked_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = str("member_self_meal_locked_banner"),
                                    tint = AmberGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = str("member_self_meal_locked_banner"),
                                    color = AmberGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (!isAdmin && mess?.mealCutoffEnabled == true) {
                    item(key = "cutoff_schedule_banner") {
                        val brkShort = str("breakfast_short")
                        val lunShort = str("lunch_short")
                        val dinShort = str("dinner_short")
                        val cutoffSummary = activeSlots.joinToString(" • ") { s ->
                            val lbl = when (s) {
                                "BREAKFAST" -> brkShort
                                "LUNCH" -> lunShort
                                "DINNER" -> dinShort
                                else -> customLabel.take(5)
                            }
                            "$lbl ${MessDateHelper.formatCutoffHourLabel(MessDateHelper.cutoffHourForSlot(mess, s), bn)}"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CyanGlow.copy(alpha = 0.1f),
                            border = BorderStroke(0.8.dp, CyanGlow.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("member_cutoff_schedule_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = str("meal_cutoff_title"),
                                    tint = CyanGlowLight,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${str("meal_cutoff_title")}: $cutoffSummary",
                                    color = CyanGlowLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item(key = "cook_headcount_card") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Slate850,
                        border = BorderStroke(0.75.dp, CyanGlow.copy(alpha = 0.32f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cook_headcount_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                activeSlots.forEach { slotKey ->
                                    val (sLbl, sTint) = when (slotKey) {
                                        "BREAKFAST" -> str("breakfast_short") to EmeraldGlowLight
                                        "LUNCH" -> str("lunch_short") to AmberGlow
                                        "DINNER" -> str("dinner_short") to CyanGlowLight
                                        else -> customLabel.take(4) to PurpleGlowLight
                                    }
                                    val qty = slotTotals[slotKey] ?: 0.0
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Slate900,
                                        border = BorderStroke(0.7.dp, Slate700)
                                    ) {
                                        Text(
                                            text = "$sLbl ${formatMealQty(qty)}",
                                            color = sTint,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EmeraldGlow.copy(alpha = 0.16f),
                                    border = BorderStroke(0.7.dp, EmeraldGlow.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "${str("total_label")} ${formatMealQty(selectedDayTotal)}",
                                        color = EmeraldGlowLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    val shareBody = MessDateHelper.formatCookHeadcountShareText(
                                        messName = messNameForShare,
                                        dateIso = selectedDate,
                                        enabledSlots = activeSlots,
                                        customMealName = customLabel,
                                        slotCounts = slotTotals,
                                        totalMeals = selectedDayTotal,
                                        isBengali = bn
                                    )
                                    ShareTextHelper.shareText(context, messNameForShare, shareBody)
                                    topNotification.showSuccess(copiedMsg)
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = CyanGlow.copy(alpha = 0.16f),
                                    contentColor = CyanGlowLight
                                ),
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("meals_share_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = str("share_text"),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (isAdmin && activeEditableMembers.isNotEmpty()) {
                    item(key = "meals_bulk_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("meals_bulk_actions_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    if (onSetAllMembersMeals != null) {
                                        onSetAllMembersMeals(
                                            selectedDate,
                                            activeSlots,
                                            true,
                                            { changedCount ->
                                                val msg = if (changedCount > 0) allTurnedOnMsg else alreadyOnMsg
                                                topNotification.showSuccess(msg)
                                            },
                                            { err ->
                                                topNotification.showError(err)
                                            }
                                        )
                                    } else {
                                        activeEditableMembers.forEach { member ->
                                            val entry = mealsForSelectedDate.firstOrNull { it.memberUid == member.uid }
                                            fun targetSlot(slotKey: String, cur: Double): Double {
                                                if (slotKey !in activeSlots) return cur
                                                val off = MessDateHelper.isSlotApprovedOff(mealOffRequests, member.uid, selectedDate, slotKey)
                                                return if (off) 0.0 else if (cur >= 1.0) cur else 1.0
                                            }
                                            onAddMeal(
                                                member.uid,
                                                member.name,
                                                selectedDate,
                                                targetSlot("BREAKFAST", entry?.breakfast ?: 0.0),
                                                targetSlot("LUNCH", entry?.lunch ?: 0.0),
                                                targetSlot("DINNER", entry?.dinner ?: 0.0),
                                                targetSlot("CUSTOM", entry?.snacks ?: 0.0),
                                                null,
                                                {},
                                                { err -> topNotification.showError(err) }
                                            )
                                        }
                                        topNotification.showSuccess(allTurnedOnMsg)
                                    }
                                },
                                enabled = !isMealSyncing,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldGlow,
                                    contentColor = Color.Black
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("meals_turn_all_on_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = str("turn_all_on"),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = str("turn_all_on"),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { showConfirmAllOffDialog = true },
                                enabled = !isMealSyncing && selectedDayTotal > 0.0,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedDayTotal > 0.0) RoseGlow.copy(alpha = 0.65f) else Slate700
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = RoseGlow,
                                    disabledContentColor = TextMuted
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("meals_turn_all_off_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ClearAll,
                                    contentDescription = str("turn_all_off"),
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = str("turn_all_off"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else if (!isAdmin && allowMemberSelfMeal && currentUid.isNotBlank()) {
                    item(key = "member_self_all_on") {
                        val eligibleSlots = activeSlots.filter { slot ->
                            !MessDateHelper.isSlotApprovedOff(mealOffRequests, currentUid, selectedDate, slot) &&
                                !MessDateHelper.isSlotPastCutoff(mess, slot, selectedDate)
                        }
                        val myEntry = mealsForSelectedDate.firstOrNull { it.memberUid == currentUid }
                        val allMyEligibleAlreadyOn = eligibleSlots.isNotEmpty() && eligibleSlots.all { slot ->
                            when (slot) {
                                "BREAKFAST" -> (myEntry?.breakfast ?: 0.0) > 0.0
                                "LUNCH" -> (myEntry?.lunch ?: 0.0) > 0.0
                                "DINNER" -> (myEntry?.dinner ?: 0.0) > 0.0
                                else -> (myEntry?.snacks ?: 0.0) > 0.0
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                if (onSetSelfAllMealsOn != null) {
                                    onSetSelfAllMealsOn(
                                        selectedDate,
                                        activeSlots,
                                        {
                                            topNotification.showSuccess(allTurnedOnMsg)
                                        },
                                        { err ->
                                            topNotification.showError(err)
                                        }
                                    )
                                } else {
                                    eligibleSlots.forEach { slot ->
                                        val slotEnum = when (slot) {
                                            "BREAKFAST" -> MealSlot.BREAKFAST
                                            "LUNCH" -> MealSlot.LUNCH
                                            "DINNER" -> MealSlot.DINNER
                                            else -> MealSlot.CUSTOM
                                        }
                                        onToggleDailyMeal(slotEnum, true, selectedDate)
                                    }
                                    topNotification.showSuccess(allTurnedOnMsg)
                                }
                            },
                            enabled = !isMealSyncing && eligibleSlots.isNotEmpty() && !allMyEligibleAlreadyOn,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = EmeraldGlow.copy(alpha = 0.2f),
                                contentColor = EmeraldGlowLight,
                                disabledContainerColor = Slate850,
                                disabledContentColor = TextMuted
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (!allMyEligibleAlreadyOn && eligibleSlots.isNotEmpty()) EmeraldGlow.copy(alpha = 0.55f) else Slate700
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("member_self_all_on_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = str("turn_all_on"),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (allMyEligibleAlreadyOn) alreadyOnMsg else str("turn_all_on"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isAdmin && pendingMealOff.isNotEmpty() && onReviewMealOffRequest != null) {
                    item(key = "pending_meal_off_card") {
                        GlassCard(
                            borderColor = AmberGlow.copy(alpha = 0.6f),
                            backgroundColor = Slate850,
                            contentPadding = PaddingValues(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_meal_off_requests_card")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.EventBusy, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${str("meal_off_requests")} (${pendingMealOff.size})",
                                            color = AmberGlow,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                val breakfastLabel = str("breakfast")
                                val lunchLabel = str("lunch")
                                val dinnerLabel = str("dinner")
                                pendingMealOff.take(4).forEach { req ->
                                    val dateRange = if (req.startDate == req.endDate) req.startDate else "${req.startDate} → ${req.endDate}"
                                    val slotsText = if (req.allSlots) str("all_meals") else req.slots.joinToString(", ") {
                                        when (it.uppercase()) {
                                            "BREAKFAST" -> breakfastLabel
                                            "LUNCH" -> lunchLabel
                                            "DINNER" -> dinnerLabel
                                            else -> customLabel
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Slate900,
                                        border = BorderStroke(1.dp, Slate700),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_meal_off_item_${req.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = req.memberName.ifBlank { "Member" },
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = dateRange,
                                                    color = CyanGlowLight,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Text(
                                                text = if (req.reason.isNullOrBlank()) slotsText else "$slotsText • ${req.reason}",
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                val updatedNotice = str("member_updated")
                                                Button(
                                                    onClick = {
                                                        onReviewMealOffRequest(
                                                            req.id,
                                                            true,
                                                            null,
                                                            { topNotification.showSuccess(updatedNotice) },
                                                            { err -> topNotification.showError(err) }
                                                        )
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black),
                                                    shape = RoundedCornerShape(9.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("approve_meal_off_${req.id}")
                                                ) {
                                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(str("approve"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        rejectReasonInput = ""
                                                        rejectTargetRequestId = req.id
                                                    },
                                                    border = BorderStroke(1.dp, RoseGlow),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow),
                                                    shape = RoundedCornerShape(9.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("reject_meal_off_${req.id}")
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(str("reject"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeMembers.isEmpty()) {
                    item(key = "empty_active_members") {
                        EmptyGlassState(
                            message = str("no_active_members"),
                            icon = Icons.Default.RestaurantMenu
                        )
                    }
                } else {
                items(activeMembers, key = { it.uid }) { member ->
                    val entry = mealsForSelectedDate.firstOrNull { it.memberUid == member.uid }
                    val memberDayTotal = entry?.sumForActiveSlots(activeSlots) ?: 0.0
                    val isFormerMember = member.status != "ACTIVE"
                    val canEditRow = (member.status == "ACTIVE" || isAdmin) &&
                        (isAdmin || (allowMemberSelfMeal && member.uid == currentUid))
                    val anySlotApprovedOff = activeSlots.any {
                        MessDateHelper.isSlotApprovedOff(mealOffRequests, member.uid, selectedDate, it)
                    }
                    val isGuestExpanded = isAdmin && expandedGuestUid == member.uid

                    fun updateMemberSlot(slotKey: String, newValue: Double) {
                        val safeVal = newValue.coerceIn(0.0, 50.0)
                        if (!isAdmin && member.uid == currentUid) {
                            val slotEnum = when (slotKey) {
                                "BREAKFAST" -> MealSlot.BREAKFAST
                                "LUNCH" -> MealSlot.LUNCH
                                "DINNER" -> MealSlot.DINNER
                                else -> MealSlot.CUSTOM
                            }
                            onToggleDailyMeal(slotEnum, safeVal > 0.0, selectedDate)
                        } else if (isAdmin) {
                            onAddMeal(
                                member.uid,
                                member.name,
                                selectedDate,
                                if (slotKey == "BREAKFAST") safeVal else (entry?.breakfast ?: 0.0),
                                if (slotKey == "LUNCH") safeVal else (entry?.lunch ?: 0.0),
                                if (slotKey == "DINNER") safeVal else (entry?.dinner ?: 0.0),
                                if (slotKey == "CUSTOM") safeVal else (entry?.snacks ?: 0.0),
                                null,
                                {},
                                { err -> topNotification.showError(err) }
                            )
                        }
                    }

                    GlassCard(
                        borderColor = if (memberDayTotal > 0.0) CyanGlow.copy(alpha = 0.42f) else Slate700,
                        backgroundColor = Slate850,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meal_member_row_${member.uid}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Compact Single-Line Header Row: Small Avatar + Name + Day Total + Optional Tune Button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MemberPhotoAvatar(
                                    name = member.name,
                                    photoUrl = member.photoUrl,
                                    sizeDp = 30
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isFormerMember) {
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = AmberGlow.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = langState.translateStatus(member.status),
                                                color = AmberGlow,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (anySlotApprovedOff) {
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = RoseGlow.copy(alpha = 0.16f),
                                            modifier = Modifier.testTag("meal_off_approved_badge_${member.uid}")
                                        ) {
                                            Text(
                                                text = str("meal_off_approved_badge"),
                                                color = RoseGlow,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (memberDayTotal > 0.0) EmeraldGlow.copy(alpha = 0.16f) else Slate800,
                                    border = BorderStroke(
                                        0.8.dp,
                                        if (memberDayTotal > 0.0) EmeraldGlow.copy(alpha = 0.5f) else Slate700
                                    )
                                ) {
                                    Text(
                                        text = "${formatMealQty(memberDayTotal)} ${str("nav_meal")}",
                                        color = if (memberDayTotal > 0.0) EmeraldGlowLight else TextMuted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }

                                if (isAdmin) {
                                    IconButton(
                                        onClick = {
                                            expandedGuestUid = if (isGuestExpanded) null else member.uid
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("meal_expand_guest_${member.uid}")
                                    ) {
                                        Icon(
                                            imageVector = if (isGuestExpanded) Icons.Default.ExpandLess else Icons.Default.Tune,
                                            contentDescription = str("add_meals"),
                                            tint = if (isGuestExpanded) CyanGlowLight else TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Inline Meal Toggle Pills (2, 3, or 4 meals directly in row)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                activeSlots.forEach { slotKey ->
                                    val (shortLabel, fullTitle, accent, count) = when (slotKey) {
                                        "BREAKFAST" -> Quad(str("breakfast_short"), str("breakfast"), EmeraldGlowLight, entry?.breakfast ?: 0.0)
                                        "LUNCH" -> Quad(str("lunch_short"), str("lunch"), AmberGlow, entry?.lunch ?: 0.0)
                                        "DINNER" -> Quad(str("dinner_short"), str("dinner"), CyanGlowLight, entry?.dinner ?: 0.0)
                                        else -> Quad(
                                            customLabel.trim().take(5),
                                            customLabel,
                                            PurpleGlowLight,
                                            entry?.snacks ?: 0.0
                                        )
                                    }

                                    val isSlotApprovedOff = MessDateHelper.isSlotApprovedOff(
                                        mealOffRequests,
                                        member.uid,
                                        selectedDate,
                                        slotKey
                                    )
                                    val isSlotCutoffLocked = !isAdmin &&
                                        MessDateHelper.isSlotPastCutoff(mess, slotKey, selectedDate)
                                    val pillEnabled = canEditRow &&
                                        !isMealSyncing &&
                                        (isAdmin || (!isSlotApprovedOff && !isSlotCutoffLocked))

                                    InlineMealSlotPill(
                                        label = shortLabel,
                                        contentDesc = "${member.name} $fullTitle",
                                        count = count,
                                        accentColor = accent,
                                        enabled = pillEnabled,
                                        isApprovedOff = isSlotApprovedOff,
                                        isCutoffLocked = isSlotCutoffLocked,
                                        testTag = "meal_pill_${slotKey}_${member.uid}",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val toggled = if (count > 0.0) 0.0 else 1.0
                                            updateMemberSlot(slotKey, toggled)
                                        }
                                    )
                                }
                            }

                            // Expandable Multi-Meal / Guest Stepper Controls (Admin Only)
                            AnimatedVisibility(visible = isGuestExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    HorizontalDivider(color = Slate700.copy(alpha = 0.6f))
                                    activeSlots.forEach { slotKey ->
                                        val (title, accent, count) = when (slotKey) {
                                            "BREAKFAST" -> Triple(str("breakfast"), EmeraldGlowLight, entry?.breakfast ?: 0.0)
                                            "LUNCH" -> Triple(str("lunch"), AmberGlow, entry?.lunch ?: 0.0)
                                            "DINNER" -> Triple(str("dinner"), CyanGlowLight, entry?.dinner ?: 0.0)
                                            else -> Triple(customLabel, PurpleGlowLight, entry?.snacks ?: 0.0)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = title,
                                                color = TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                FilledIconButton(
                                                    onClick = { updateMemberSlot(slotKey, (count - 1.0).coerceAtLeast(0.0)) },
                                                    enabled = count > 0.0,
                                                    colors = IconButtonDefaults.filledIconButtonColors(
                                                        containerColor = Slate800,
                                                        contentColor = TextPrimary
                                                    ),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("meal_dec_${slotKey}_${member.uid}")
                                                ) {
                                                    Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(16.dp))
                                                }
                                                Text(
                                                    text = formatMealQty(count),
                                                    color = accent,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 13.sp,
                                                    modifier = Modifier.widthIn(min = 22.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                FilledIconButton(
                                                    onClick = { updateMemberSlot(slotKey, count + 1.0) },
                                                    colors = IconButtonDefaults.filledIconButtonColors(
                                                        containerColor = accent.copy(alpha = 0.2f),
                                                        contentColor = accent
                                                    ),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("meal_inc_${slotKey}_${member.uid}")
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = "+", modifier = Modifier.size(16.dp))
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
            }
        }
    }

    if (showMonthlySheet) {
        var selectedMonthlyCycleStart by remember(availableCycles.firstOrNull()?.startDate) {
            mutableStateOf(activeCycle?.startDate ?: availableCycles.firstOrNull()?.startDate ?: "")
        }
        val effectiveCycle = remember(availableCycles, selectedMonthlyCycleStart, activeCycle, messNowMillis, bn) {
            availableCycles.firstOrNull { it.startDate == selectedMonthlyCycleStart }
                ?: activeCycle
                ?: MessDateHelper.activeCycleRange(null, messNowMillis, bn)
        }
        val monthDays = remember(effectiveCycle, messNowMillis, bn) {
            MessDateHelper.cycleDatesUpToToday(effectiveCycle, nowMillis = messNowMillis, isBengali = bn)
        }
        val cycleMealsForSheet = remember(meals, monthDays) {
            val validDates = monthDays.map { it.isoDate }.toSet()
            meals.filter { it.date in validDates }
        }
        val monthlyMembers = remember(members, effectiveCycle, cycleMealsForSheet) {
            MessDateHelper.resolveMembersForCycle(
                members = members,
                cycle = effectiveCycle,
                cycleMeals = cycleMealsForSheet,
                cycleDeposits = emptyList()
            )
        }
        val dayCellMap = remember(cycleMealsForSheet, activeSlots) {
            val map = HashMap<Pair<String, String>, Double>()
            cycleMealsForSheet.forEach { entry ->
                val key = entry.memberUid to entry.date
                map[key] = (map[key] ?: 0.0) + entry.sumForActiveSlots(activeSlots)
            }
            map
        }
        val memberMonthlyTotals = remember(monthlyMembers, monthDays, dayCellMap) {
            monthlyMembers.associate { m ->
                m.uid to monthDays.sumOf { d -> dayCellMap[m.uid to d.isoDate] ?: 0.0 }
            }
        }
        val dayMessTotals = remember(monthlyMembers, monthDays, dayCellMap) {
            monthDays.associate { d ->
                d.isoDate to monthlyMembers.sumOf { m -> dayCellMap[m.uid to d.isoDate] ?: 0.0 }
            }
        }
        val grandMonthlyTotal = remember(memberMonthlyTotals) {
            memberMonthlyTotals.values.sum()
        }

        val horizontalScrollState = rememberScrollState()
        LaunchedEffect(showMonthlySheet, monthDays.size, effectiveCycle.startDate) {
            horizontalScrollState.scrollTo(horizontalScrollState.maxValue)
        }

        val monthlySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMonthlySheet = false },
            sheetState = monthlySheetState,
            containerColor = Slate900,
            modifier = Modifier.testTag("monthly_meal_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = str("monthly_meal_sheet_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "${effectiveCycle.label} • ${monthDays.size} ${str("days_label")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanGlowLight
                        )
                    }
                    IconButton(
                        onClick = { showMonthlySheet = false },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("monthly_meal_sheet_close")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                    }
                }

                if (availableCycles.size > 1) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("monthly_cycle_chip_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(availableCycles, key = { it.startDate }) { cycle ->
                            val isSelected = cycle.startDate == effectiveCycle.startDate
                            Surface(
                                onClick = { selectedMonthlyCycleStart = cycle.startDate },
                                shape = RoundedCornerShape(9.dp),
                                color = if (isSelected) CyanGlow.copy(alpha = 0.2f) else Slate850,
                                border = BorderStroke(1.dp, if (isSelected) CyanGlowLight else Slate700),
                                modifier = Modifier.testTag("monthly_cycle_chip_${cycle.startDate}")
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

                if (monthlyMembers.isEmpty()) {
                    EmptyGlassState(
                        message = str("no_active_members"),
                        icon = Icons.Default.RestaurantMenu
                    )
                } else if (monthDays.isEmpty()) {
                    EmptyGlassState(
                        message = str("cycle_not_started_yet"),
                        icon = Icons.Default.Event
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Slate850,
                        border = BorderStroke(1.dp, Slate700),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            // Sticky Left Columns: Member Name + Monthly Sum
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .background(Slate900.copy(alpha = 0.72f))
                            ) {
                                // Header row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = str("member_label"),
                                        color = TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = str("total_label"),
                                        color = EmeraldGlowLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(38.dp)
                                    )
                                }
                                HorizontalDivider(color = Slate700)

                                monthlyMembers.forEach { member ->
                                    val mSum = memberMonthlyTotals[member.uid] ?: 0.0
                                    val isFormer = member.status != "ACTIVE"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp)
                                            .padding(horizontal = 8.dp)
                                            .testTag("monthly_member_row_${member.uid}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = member.name,
                                                color = if (isFormer) TextSecondary else TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (isFormer) {
                                                Text(
                                                    text = langState.translateStatus(member.status),
                                                    color = AmberGlow,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Text(
                                            text = formatMealQty(mSum),
                                            color = if (mSum > 0.0) EmeraldGlowLight else TextMuted,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(38.dp)
                                        )
                                    }
                                    HorizontalDivider(color = Slate700.copy(alpha = 0.45f))
                                }

                                // Grand Total footer
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .background(CyanGlow.copy(alpha = 0.08f))
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = str("total_label"),
                                        color = CyanGlowLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatMealQty(grandMonthlyTotal),
                                        color = CyanGlowLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(42.dp)
                                    )
                                }
                            }

                            // Divider between sticky member pane and scrollable date columns
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(Slate700)
                            )

                            // Scrollable Day-by-Day Columns (01 .. Mess Today)
                            Column(
                                modifier = Modifier.horizontalScroll(horizontalScrollState)
                            ) {
                                // Date Header Row
                                Row(modifier = Modifier.height(44.dp)) {
                                    monthDays.forEach { day ->
                                        Column(
                                            modifier = Modifier
                                                .width(48.dp)
                                                .fillMaxHeight()
                                                .background(if (day.isToday) CyanGlow.copy(alpha = 0.14f) else Color.Transparent),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = if (day.monthShort.isNotBlank()) "${day.dayOfWeekShort} ${day.monthShort}" else day.dayOfWeekShort,
                                                color = if (day.isToday) CyanGlowLight else TextMuted,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = day.dayOfMonth,
                                                color = if (day.isToday) CyanGlowLight else TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = Slate700)

                                // Member x Date matrix
                                monthlyMembers.forEach { member ->
                                    Row(modifier = Modifier.height(38.dp)) {
                                        monthDays.forEach { day ->
                                            val qty = dayCellMap[member.uid to day.isoDate] ?: 0.0
                                            Box(
                                                modifier = Modifier
                                                    .width(48.dp)
                                                    .fillMaxHeight()
                                                    .background(if (day.isToday) CyanGlow.copy(alpha = 0.06f) else Color.Transparent),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (qty > 0.0) formatMealQty(qty) else "·",
                                                    color = if (qty > 0.0) TextPrimary else TextMuted,
                                                    fontWeight = if (qty > 0.0) FontWeight.Bold else FontWeight.Normal,
                                                    fontSize = 12.sp,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = Slate700.copy(alpha = 0.45f))
                                }

                                // Daily Totals Row
                                Row(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .background(CyanGlow.copy(alpha = 0.08f))
                                ) {
                                    monthDays.forEach { day ->
                                        val daySum = dayMessTotals[day.isoDate] ?: 0.0
                                        Box(
                                            modifier = Modifier
                                                .width(48.dp)
                                                .fillMaxHeight(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (daySum > 0.0) formatMealQty(daySum) else "0",
                                                color = if (daySum > 0.0) CyanGlowLight else TextMuted,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.sp,
                                                textAlign = TextAlign.Center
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

    rejectTargetRequestId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { rejectTargetRequestId = null },
            containerColor = Slate900,
            title = {
                Text(
                    text = str("reject"),
                    color = RoseGlow,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = rejectReasonInput,
                    onValueChange = { rejectReasonInput = it.take(300) },
                    label = { Text(str("reject_reason_hint")) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RoseGlow,
                        unfocusedBorderColor = Slate700,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reject_meal_off_reason_input")
                )
            },
            confirmButton = {
                val updatedNotice = str("member_updated")
                Button(
                    onClick = {
                        val reason = rejectReasonInput.trim().ifBlank { null }
                        rejectTargetRequestId = null
                        onReviewMealOffRequest?.invoke(
                            targetId,
                            false,
                            reason,
                            { topNotification.showSuccess(updatedNotice) },
                            { err -> topNotification.showError(err) }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_reject_meal_off_button")
                ) {
                    Text(str("reject"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTargetRequestId = null }) {
                    Text(str("cancel"), color = TextSecondary)
                }
            }
        )
    }

    if (showConfirmAllOffDialog) {
        val allTurnedOffMsg = str("all_meals_turned_off")
        AlertDialog(
            onDismissRequest = { showConfirmAllOffDialog = false },
            containerColor = Slate900,
            title = {
                Text(
                    text = str("confirm_all_meals_off_title"),
                    color = RoseGlow,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = str("confirm_all_meals_off_desc"),
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmAllOffDialog = false
                        if (onSetAllMembersMeals != null) {
                            onSetAllMembersMeals(
                                selectedDate,
                                activeSlots,
                                false,
                                {
                                    topNotification.showSuccess(allTurnedOffMsg)
                                },
                                { err ->
                                    topNotification.showError(err)
                                }
                            )
                        } else {
                            activeMembers.filter { it.status == "ACTIVE" }.forEach { member ->
                                onAddMeal(
                                    member.uid,
                                    member.name,
                                    selectedDate,
                                    0.0,
                                    0.0,
                                    0.0,
                                    0.0,
                                    null,
                                    {},
                                    { err -> topNotification.showError(err) }
                                )
                            }
                            topNotification.showSuccess(allTurnedOffMsg)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_turn_all_off_button")
                ) {
                    Text(str("turn_all_off"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAllOffDialog = false }) {
                    Text(str("cancel"), color = TextSecondary)
                }
            }
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun WeekDayChip(
    day: MessDayItem,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) CyanGlow.copy(alpha = 0.22f) else Slate850,
        label = "weekDayBg"
    )
    val border by animateColorAsState(
        targetValue = when {
            selected -> CyanGlowLight
            day.isToday -> CyanGlow.copy(alpha = 0.45f)
            else -> Slate700.copy(alpha = 0.7f)
        },
        label = "weekDayBorder"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
        modifier = modifier
            .heightIn(min = 54.dp)
            .testTag("meal_week_day_${day.isoDate}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = day.dayOfWeekShort,
                color = if (selected) CyanGlowLight else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = day.dayOfMonth,
                color = if (selected) Color.White else TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InlineMealSlotPill(
    label: String,
    contentDesc: String,
    count: Double,
    accentColor: Color,
    enabled: Boolean,
    isApprovedOff: Boolean = false,
    isCutoffLocked: Boolean = false,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val active = count > 0.0
    val bg by animateColorAsState(
        targetValue = when {
            isApprovedOff && !active -> RoseGlow.copy(alpha = 0.14f)
            isCutoffLocked -> Slate900.copy(alpha = 0.85f)
            active -> accentColor.copy(alpha = 0.18f)
            else -> Slate900
        },
        label = "inlinePillBg"
    )
    val border by animateColorAsState(
        targetValue = when {
            isApprovedOff && !active -> RoseGlow.copy(alpha = 0.65f)
            isCutoffLocked -> AmberGlow.copy(alpha = 0.45f)
            active -> accentColor
            else -> Slate700
        },
        label = "inlinePillBorder"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(9.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isCutoffLocked) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = str("cutoff_locked_badge"),
                    tint = AmberGlow,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = if (isApprovedOff && !active) "$label:OFF" else "$label:${formatMealQty(count)}",
                color = when {
                    isApprovedOff && !active -> RoseGlow
                    isCutoffLocked -> TextSecondary
                    active -> accentColor
                    else -> TextSecondary
                },
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
