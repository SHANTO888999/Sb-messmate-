package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CycleAdjustment
import com.example.data.model.Deposit
import com.example.data.model.MarketExpense
import com.example.data.model.MealEntry
import com.example.data.model.Mess
import com.example.data.model.MessMember
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.MessDateHelper
import com.example.util.PdfExportHelper
import com.example.util.ShareTextHelper
import com.example.util.isBengali
import com.example.util.str
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerTab(
    members: List<MessMember>,
    meals: List<MealEntry>,
    expenses: List<MarketExpense>,
    deposits: List<Deposit>,
    openingFund: Double = 0.0,
    currentUserId: String? = null,
    currentUserName: String = "",
    messName: String = "SB-MessMate",
    isAdmin: Boolean = true,
    mess: Mess? = null,
    cycleAdjustments: List<CycleAdjustment> = emptyList()
) {
    val context = LocalContext.current
    val topNotification = LocalTopNotification.current
    val coroutineScope = rememberCoroutineScope()
    val bn = isBengali()

    val availableCycles = remember(mess, meals, expenses, deposits, bn) {
        MessDateHelper.availableLedgerCycles(
            mess = mess,
            meals = meals,
            expenses = expenses,
            deposits = deposits,
            isBengali = bn
        )
    }
    var selectedCycleStart by remember(availableCycles.firstOrNull()?.startDate) {
        mutableStateOf(availableCycles.firstOrNull()?.startDate ?: "")
    }
    val selectedCycle = availableCycles.firstOrNull { it.startDate == selectedCycleStart }
        ?: availableCycles.first()

    var showCyclePickerSheet by remember { mutableStateOf(false) }
    var selectedView by remember { mutableStateOf(if (isAdmin) "MESS" else "PERSONAL") }
    var isExportingMessPdf by remember { mutableStateOf(false) }
    var isExportingPersonalPdf by remember { mutableStateOf(false) }

    val cycleMeals = remember(meals, selectedCycle) {
        meals.filter { MessDateHelper.isDateInCycle(it.date, selectedCycle) }
    }
    val cycleExpenses = remember(expenses, selectedCycle) {
        expenses.filter { MessDateHelper.isDateInCycle(it.date, selectedCycle) }
    }
    val cycleDeposits = remember(deposits, selectedCycle) {
        deposits.filter { MessDateHelper.isDateInCycle(it.date, selectedCycle) }
    }

    val cycleAdjustmentsForSelected = remember(cycleAdjustments, selectedCycle) {
        cycleAdjustments.filter { it.cycleStartDate == selectedCycle.startDate }
    }
    val carryMap = remember(cycleAdjustmentsForSelected) {
        cycleAdjustmentsForSelected.groupBy { it.memberUid }.mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    val effectiveOpeningFund = if (selectedCycle.isCurrent) openingFund else 0.0
    val totalMeals = cycleMeals.sumOf { it.totalMeals }
    val totalExpenses = cycleExpenses.sumOf { it.amount }
    val mealRate = if (totalMeals > 0.0) totalExpenses / totalMeals else 0.0
    val activeDeposits = remember(cycleDeposits) { cycleDeposits.filter { !it.deleted } }
    val totalDeposits = activeDeposits.sumOf { it.amount }
    val fundBalance = effectiveOpeningFund + totalDeposits - totalExpenses
    val langState = LocalLanguage.current
    val cycleMembers = remember(members, selectedCycle, cycleMeals, activeDeposits, cycleAdjustmentsForSelected) {
        MessDateHelper.resolveMembersForCycle(
            members = members,
            cycle = selectedCycle,
            cycleMeals = cycleMeals,
            cycleDeposits = activeDeposits,
            cycleAdjustments = cycleAdjustmentsForSelected
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Row: Left Month/Cycle Selector + Right Mess / Personal Segmented Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { showCyclePickerSheet = true },
                shape = RoundedCornerShape(12.dp),
                color = Slate800,
                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = 8.dp)
                    .heightIn(min = 48.dp)
                    .testTag("ledger_cycle_selector")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = str("select_month_cycle"),
                        tint = CyanGlowLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = selectedCycle.label,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = CyanGlowLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Slate800,
                border = BorderStroke(1.dp, Slate700)
            ) {
                Row(modifier = Modifier.padding(2.dp)) {
                    Button(
                        onClick = { selectedView = "MESS" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedView == "MESS") CyanGlow else Color.Transparent,
                            contentColor = if (selectedView == "MESS") Color.Black else TextSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ledger_tab_mess_button")
                    ) {
                        Text(str("ledger_mess"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { selectedView = "PERSONAL" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedView == "PERSONAL") CyanGlow else Color.Transparent,
                            contentColor = if (selectedView == "PERSONAL") Color.Black else TextSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ledger_tab_personal_button")
                    ) {
                        Text(str("ledger_personal"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (selectedView == "MESS") {
            val pdfSavedMsg = str("pdf_saved")
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("ledger_mess_list"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassCard(
                        borderColor = CyanGlow.copy(alpha = 0.5f),
                        backgroundColor = Slate900.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = str("summary"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanGlowLight,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = selectedCycle.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            HorizontalDivider(color = Slate700)

                            LedgerLine(str("total_meals"), "$totalMeals", TextPrimary)
                            LedgerLine(str("total_expenses"), "৳${String.format(Locale.US, "%.2f", totalExpenses)}", RoseGlow)
                            LedgerLine(str("current_meal_rate"), "৳${String.format(Locale.US, "%.2f", mealRate)}", CyanGlowLight, isBold = true)
                            LedgerLine(str("total_deposits"), "৳${String.format(Locale.US, "%.2f", totalDeposits)}", EmeraldGlowLight)
                            LedgerLine(str("opening_fund"), "৳${String.format(Locale.US, "%.2f", effectiveOpeningFund)}", TextSecondary)
                            HorizontalDivider(color = Slate700)
                            LedgerLine(str("fund_balance"), "৳${String.format(Locale.US, "%.2f", fundBalance)}", if (fundBalance >= 0) EmeraldGlowLight else RoseGlow, isBold = true)
                        }
                    }
                }

                item {
                    val copiedMsg = str("copied_to_clipboard")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!isExportingMessPdf) {
                                    isExportingMessPdf = true
                                    coroutineScope.launch {
                                        val res = PdfExportHelper.exportMessLedgerPdf(
                                            context = context,
                                            messName = messName,
                                            totalMeals = totalMeals,
                                            totalExpenses = totalExpenses,
                                            mealRate = mealRate,
                                            totalDeposits = totalDeposits,
                                            openingFund = effectiveOpeningFund,
                                            fundBalance = fundBalance,
                                            members = cycleMembers,
                                            meals = cycleMeals,
                                            deposits = cycleDeposits,
                                            isBengali = bn,
                                            periodLabel = selectedCycle.label,
                                            carryForwards = carryMap
                                        )
                                        isExportingMessPdf = false
                                        res.onSuccess { exported ->
                                            topNotification.showSuccess("$pdfSavedMsg (${exported.fileName})")
                                            PdfExportHelper.openPdfUri(context, exported.uri)
                                        }.onFailure { err ->
                                            topNotification.showError(err.localizedMessage ?: "PDF export failed")
                                        }
                                    }
                                }
                            },
                            enabled = !isExportingMessPdf,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanGlow,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .weight(1.45f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .testTag("ledger_download_mess_pdf_button")
                        ) {
                            if (isExportingMessPdf) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(str("generating_pdf"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            } else {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(str("download_mess_pdf"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val lines = cycleMembers.map { m ->
                                    val mMeals = cycleMeals.filter { it.memberUid == m.uid }.sumOf { it.totalMeals }
                                    val mDep = activeDeposits.filter { it.memberUid == m.uid }.sumOf { it.amount }
                                    val mCarry = carryMap[m.uid] ?: 0.0
                                    val net = mCarry + mDep - (mMeals * mealRate)
                                    val netTag = if (net >= 0) "+৳${"%.0f".format(Locale.US, net)}" else "-৳${"%.0f".format(Locale.US, -net)}"
                                    "• ${m.name}: $netTag"
                                }
                                val summaryText = MessDateHelper.formatMessSummaryShareText(
                                    messName = messName,
                                    periodLabel = selectedCycle.label,
                                    totalMeals = totalMeals,
                                    totalExpenses = totalExpenses,
                                    mealRate = mealRate,
                                    totalDeposits = totalDeposits,
                                    openingFund = effectiveOpeningFund,
                                    fundBalance = fundBalance,
                                    memberLines = lines,
                                    isBengali = bn
                                )
                                ShareTextHelper.shareText(context, messName, summaryText)
                                topNotification.showSuccess(copiedMsg)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanGlowLight),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .testTag("ledger_share_text_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = str("share_text"), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(str("share_text"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }

                item {
                    Text(
                        text = str("member_balances"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                items(cycleMembers, key = { it.uid }) { m ->
                    val mMeals = cycleMeals.filter { it.memberUid == m.uid }.sumOf { it.totalMeals }
                    val mDeposits = activeDeposits.filter { it.memberUid == m.uid }.sumOf { it.amount }
                    val mCarry = carryMap[m.uid] ?: 0.0
                    val mCost = mMeals * mealRate
                    val net = mCarry + mDeposits - mCost
                    val isFormer = m.status != "ACTIVE"

                    GlassCard(
                        borderColor = if (net >= 0) EmeraldGlow.copy(alpha = 0.3f) else RoseGlow.copy(alpha = 0.3f),
                        backgroundColor = Slate850,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_member_card_${m.uid}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = m.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isFormer) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AmberGlow.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = langState.translateStatus(m.status),
                                                color = AmberGlow,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("ledger_member_status_${m.uid}")
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$mMeals ${str("nav_meal")} • ${str("nav_deposit")}: ৳${String.format(Locale.US, "%.2f", mDeposits)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${str("meal_cost")}: ৳${String.format(Locale.US, "%.2f", mCost)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = TextSecondary
                                )
                                if (mCarry != 0.0) {
                                    val cSign = if (mCarry >= 0) "+" else "-"
                                    Text(
                                        text = "${str("carried_forward")}: ${cSign}৳${String.format(Locale.US, "%.2f", kotlin.math.abs(mCarry))}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (mCarry >= 0) EmeraldGlowLight else RoseGlow
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (net >= 0) "+৳${String.format(Locale.US, "%.2f", net)}" else "-৳${String.format(Locale.US, "%.2f", -net)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (net >= 0) EmeraldGlowLight else RoseGlow
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = (if (net >= 0) EmeraldGlow else RoseGlow).copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = if (net >= 0) str("advance") else str("due"),
                                        color = if (net >= 0) EmeraldGlowLight else RoseGlow,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (cycleExpenses.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${str("market_expenses_list")} (${cycleExpenses.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }

                    items(cycleExpenses.sortedByDescending { it.date }, key = { "ledger_exp_${it.id}" }) { exp ->
                        GlassCard(
                            borderColor = AmberGlow.copy(alpha = 0.25f),
                            backgroundColor = Slate850,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exp.description.ifBlank { exp.category },
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${exp.date} • ${exp.category}",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = "৳${String.format(Locale.US, "%.2f", exp.amount)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = AmberGlow,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Strictly isolated Personal Ledger for the logged-in user (scoped to selected month/cycle)
            val targetUid = currentUserId?.takeIf { it.isNotBlank() } ?: ""
            val member = if (targetUid.isNotBlank()) members.firstOrNull { it.uid == targetUid } else null
            val displayName = member?.name?.takeIf { it.isNotBlank() }
                ?: currentUserName.ifBlank { str("member_label") }

            val mMeals = if (targetUid.isNotBlank()) cycleMeals.filter { it.memberUid == targetUid }.sumOf { it.totalMeals } else 0.0
            val myDeposits = if (targetUid.isNotBlank()) activeDeposits.filter { it.memberUid == targetUid } else emptyList()
            val mDeposits = myDeposits.sumOf { it.amount }
            val mCarry = if (targetUid.isNotBlank()) carryMap[targetUid] ?: 0.0 else 0.0
            val mCost = mMeals * mealRate
            val net = mCarry + mDeposits - mCost
            val pdfSavedMsg = str("pdf_saved")

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("ledger_personal_list"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassCard(
                        borderColor = EmeraldGlow.copy(alpha = 0.5f),
                        backgroundColor = Slate900.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personal_ledger_summary_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = str("my_summary"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldGlowLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = selectedCycle.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            HorizontalDivider(color = Slate700)

                            LedgerLine(str("my_meals"), "$mMeals", TextPrimary)
                            LedgerLine(str("current_meal_rate"), "৳${String.format(Locale.US, "%.2f", mealRate)}", CyanGlowLight)
                            LedgerLine(str("meal_cost"), "৳${String.format(Locale.US, "%.2f", mCost)}", RoseGlow, isBold = true)
                            LedgerLine(str("deposits_title"), "৳${String.format(Locale.US, "%.2f", mDeposits)}", EmeraldGlowLight, isBold = true)
                            if (mCarry != 0.0) {
                                val cSign = if (mCarry >= 0) "+" else "-"
                                LedgerLine(
                                    str("carried_forward"),
                                    "${cSign}৳${String.format(Locale.US, "%.2f", kotlin.math.abs(mCarry))}",
                                    if (mCarry >= 0) EmeraldGlowLight else RoseGlow
                                )
                            }
                            HorizontalDivider(color = Slate700)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (net >= 0) str("advance") else str("due"),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "৳${String.format(Locale.US, "%.2f", if (net >= 0) net else -net)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (net >= 0) EmeraldGlowLight else RoseGlow,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }

                item {
                    val copiedMsg = str("copied_to_clipboard")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!isExportingPersonalPdf) {
                                    isExportingPersonalPdf = true
                                    coroutineScope.launch {
                                        val res = PdfExportHelper.exportPersonalLedgerPdf(
                                            context = context,
                                            messName = messName,
                                            memberName = displayName,
                                            memberMeals = mMeals,
                                            mealRate = mealRate,
                                            mealCost = mCost,
                                            memberDeposits = mDeposits,
                                            netBalance = net,
                                            deposits = myDeposits,
                                            isBengali = bn,
                                            periodLabel = selectedCycle.label,
                                            carryForward = mCarry
                                        )
                                        isExportingPersonalPdf = false
                                        res.onSuccess { exported ->
                                            topNotification.showSuccess("$pdfSavedMsg (${exported.fileName})")
                                            PdfExportHelper.openPdfUri(context, exported.uri)
                                        }.onFailure { err ->
                                            topNotification.showError(err.localizedMessage ?: "PDF export failed")
                                        }
                                    }
                                }
                            },
                            enabled = !isExportingPersonalPdf,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldGlow,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .weight(1.45f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .testTag("ledger_download_personal_pdf_button")
                        ) {
                            if (isExportingPersonalPdf) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(str("generating_pdf"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            } else {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(str("download_personal_pdf"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val text = MessDateHelper.formatPersonalSummaryShareText(
                                    messName = messName,
                                    periodLabel = selectedCycle.label,
                                    memberName = displayName,
                                    memberMeals = mMeals,
                                    mealRate = mealRate,
                                    mealCost = mCost,
                                    memberDeposits = mDeposits,
                                    carryForward = mCarry,
                                    netBalance = net,
                                    isBengali = bn
                                )
                                ShareTextHelper.shareText(context, "$messName - $displayName", text)
                                topNotification.showSuccess(copiedMsg)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldGlowLight),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .testTag("ledger_share_text_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = str("share_text"), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(str("share_text"), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }

                item {
                    Text(
                        text = str("deposits_title"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                if (myDeposits.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Slate850,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = str("no_deposits_yet"),
                                color = TextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(myDeposits.sortedByDescending { it.date }, key = { it.id }) { dep ->
                        GlassCard(
                            borderColor = Slate700,
                            backgroundColor = Slate850,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dep.description.ifBlank { str("deposits_title") },
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(dep.date, color = TextSecondary, fontSize = 11.sp)
                                }
                                Text(
                                    text = "+৳${String.format(Locale.US, "%.2f", dep.amount)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = EmeraldGlowLight,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCyclePickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCyclePickerSheet = false },
            sheetState = sheetState,
            containerColor = Slate900,
            modifier = Modifier.testTag("ledger_cycle_picker_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = str("select_month_cycle"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = { showCyclePickerSheet = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableCycles, key = { it.startDate }) { cycle ->
                        val isSelected = cycle.startDate == selectedCycle.startDate
                        val recordCount = meals.count { MessDateHelper.isDateInCycle(it.date, cycle) } +
                            expenses.count { MessDateHelper.isDateInCycle(it.date, cycle) } +
                            deposits.count { !it.deleted && MessDateHelper.isDateInCycle(it.date, cycle) }

                        Surface(
                            onClick = {
                                selectedCycleStart = cycle.startDate
                                showCyclePickerSheet = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) CyanGlow.copy(alpha = 0.16f) else Slate850,
                            border = BorderStroke(1.dp, if (isSelected) CyanGlowLight else Slate700),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("ledger_cycle_option_${cycle.startDate}")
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
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = cycle.label,
                                            color = if (isSelected) CyanGlowLight else TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        if (cycle.isCurrent) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = EmeraldGlow.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = str("current_cycle_badge"),
                                                    color = EmeraldGlowLight,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${MessDateHelper.formatShortDate(cycle.startDate, bn)} → ${MessDateHelper.formatShortDate(cycle.endDate, bn)} • $recordCount ${str("ledger_records_label")}",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = CyanGlowLight,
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

@Composable
private fun LedgerLine(label: String, value: String, valueColor: Color, isBold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = valueColor,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
