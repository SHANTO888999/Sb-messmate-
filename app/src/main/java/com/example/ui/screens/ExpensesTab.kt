package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MarketExpense
import com.example.data.model.Mess
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.ModalTopNotificationBanner
import com.example.ui.components.TopNotificationType
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.MessBillingCycle
import com.example.util.MessDateHelper
import com.example.util.isBengali
import com.example.util.str
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesTab(
    expenses: List<MarketExpense>,
    onAddExpense: (
        amount: Double,
        category: String,
        description: String,
        date: String,
        reason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onDeleteExpense: (
        expenseId: String,
        reason: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    isAdmin: Boolean = true,
    activeCycle: MessBillingCycle? = null,
    mess: Mess? = null
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf<MarketExpense?>(null) }
    var deleteReason by remember { mutableStateOf("") }
    var isDeletingExpense by remember { mutableStateOf(false) }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    val langState = LocalLanguage.current
    val topNotification = LocalTopNotification.current
    val bn = isBengali()

    val todayDate = remember { MessDateHelper.currentMessDateIso() }
    val yesterdayDate = remember { MessDateHelper.dateOffsetIso(-1) }

    val availableCycles = remember(mess, expenses, activeCycle, bn) {
        val base = MessDateHelper.availableLedgerCycles(
            mess = mess,
            meals = emptyList(),
            expenses = expenses,
            deposits = emptyList(),
            isBengali = bn
        )
        if (activeCycle != null && base.none { it.startDate == activeCycle.startDate && it.endDate == activeCycle.endDate }) {
            listOf(activeCycle) + base
        } else {
            base
        }
    }
    var selectedCycleStart by remember(activeCycle?.startDate, availableCycles.firstOrNull()?.startDate) {
        mutableStateOf(activeCycle?.startDate ?: availableCycles.firstOrNull()?.startDate.orEmpty())
    }
    val selectedCycle = availableCycles.firstOrNull { it.startDate == selectedCycleStart }
        ?: activeCycle
        ?: availableCycles.first()
    var showCyclePickerSheet by remember { mutableStateOf(false) }

    val cycleExpenses = remember(expenses, selectedCycle) {
        expenses.filter { MessDateHelper.isDateInCycle(it.date, selectedCycle) }
    }

    val totalAmount = cycleExpenses.sumOf { it.amount }
    val chickenTotal = cycleExpenses.filter { it.category == "CHICKEN" }.sumOf { it.amount }
    val eggTotal = cycleExpenses.filter { it.category == "EGG" }.sumOf { it.amount }

    val filteredList = if (selectedCategoryFilter == "ALL") {
        cycleExpenses
    } else {
        cycleExpenses.filter { it.category == selectedCategoryFilter }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("expenses_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("expenses_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "expenses_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${str("total_label")}: ৳${String.format(Locale.US, "%.2f", totalAmount)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = AmberGlow
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            onClick = { showCyclePickerSheet = true },
                            shape = RoundedCornerShape(10.dp),
                            color = Slate850,
                            border = BorderStroke(0.65.dp, Slate700.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("expenses_cycle_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = str("select_month_cycle"),
                                    tint = CyanGlowLight,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = selectedCycle.label,
                                    color = CyanGlowLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = CyanGlowLight,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (isAdmin) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { showAddSheet = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_add_expense_dialog_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = Color.Black)
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(str("add_expense"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item(key = "expenses_highlights") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = Slate850,
                        border = BorderStroke(0.65.dp, Slate700.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.DinnerDining, contentDescription = null, tint = RoseGlow, modifier = Modifier.size(16.dp))
                                Text(str("chicken_expense"), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "৳${String.format(Locale.US, "%.2f", chickenTotal)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = Slate850,
                        border = BorderStroke(0.65.dp, Slate700.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Egg, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(16.dp))
                                Text(str("egg_expense"), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "৳${String.format(Locale.US, "%.2f", eggTotal)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            item(key = "expenses_categories") {
                val categories = listOf("ALL", "GENERAL", "CHICKEN", "EGG", "VEGETABLES", "FISH", "RICE", "GROCERY")
                ScrollableTabRow(
                    selectedTabIndex = categories.indexOf(selectedCategoryFilter).coerceAtLeast(0),
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    divider = {}
                ) {
                    categories.forEach { cat ->
                        val selected = selectedCategoryFilter == cat
                        Tab(
                            selected = selected,
                            onClick = { selectedCategoryFilter = cat },
                            text = {
                                Text(
                                    text = langState.translateCategory(cat),
                                    color = if (selected) AmberGlow else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp
                                )
                            }
                        )
                    }
                }
            }

            if (filteredList.isEmpty()) {
                item(key = "expenses_empty") {
                    EmptyGlassState(
                        message = str("no_expenses_category"),
                        icon = Icons.Default.ReceiptLong
                    )
                }
            } else {
                items(
                    filteredList.sortedWith(
                        compareByDescending<MarketExpense> { it.date }.thenByDescending { it.timestamp }
                    ),
                    key = { it.id }
                ) { item ->
                    GlassCard(
                        borderColor = Slate700.copy(alpha = 0.45f),
                        backgroundColor = Slate850,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = getCategoryColor(item.category).copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = langState.translateCategory(item.category),
                                            color = getCategoryColor(item.category),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(text = item.date, color = TextSecondary, fontSize = 11.sp)
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${str("by_label")} ${item.recordedBy}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "৳${String.format(Locale.US, "%.2f", item.amount)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary
                                )
                                if (isAdmin) {
                                    IconButton(
                                        onClick = {
                                            deleteReason = ""
                                            showDeleteDialog = item
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = str("delete"),
                                            tint = RoseGlow,
                                            modifier = Modifier.size(18.dp)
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

    // Bottom Sheet: Add Market Expense
    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var amountText by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("GENERAL") }
        var descText by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf(todayDate) }
        var noteReason by remember { mutableStateOf("") }
        var categoryDropdownOpen by remember { mutableStateOf(false) }
        var isSaving by remember { mutableStateOf(false) }
        var modalError by remember { mutableStateOf<String?>(null) }
        var showDatePicker by remember { mutableStateOf(false) }

        val allCategories = listOf("GENERAL", "CHICKEN", "EGG", "VEGETABLES", "FISH", "RICE", "GROCERY", "OTHER")
        val expenseSavedMsg = str("expense_saved")
        val invalidAmountMsg = str("error_invalid_amount")
        val enterDescMsg = str("error_enter_description")
        val invalidDateMsg = str("error_invalid_date")

        val normalizedDate = MessDateHelper.normalizeIsoDate(dateText)
        val parsedAmount = MessDateHelper.parseLocalizedDouble(amountText)
        val outsideCycle = normalizedDate != null && !MessDateHelper.isDateInCycle(normalizedDate, selectedCycle)

        ModalBottomSheet(
            onDismissRequest = { if (!isSaving) showAddSheet = false },
            sheetState = sheetState,
            containerColor = Slate900,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModalTopNotificationBanner(
                    message = modalError,
                    type = TopNotificationType.ERROR,
                    onDismiss = { modalError = null }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = str("add_market_expense"),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { if (!isSaving) showAddSheet = false },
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
                    listOf("200", "500", "1000", "2000").forEach { preset ->
                        val selected = MessDateHelper.normalizeDigits(amountText.trim()) == preset
                        Surface(
                            onClick = {
                                if (!isSaving) {
                                    amountText = preset
                                    modalError = null
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) AmberGlow.copy(alpha = 0.2f) else Slate850,
                            border = BorderStroke(0.75.dp, if (selected) AmberGlow else Slate700.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = "৳$preset",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (selected) AmberGlow else TextSecondary,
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
                    label = { Text(str("amount_bdt")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_expense_amount"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberGlow,
                        unfocusedBorderColor = Slate600
                    )
                )

                ExposedDropdownMenuBox(
                    expanded = categoryDropdownOpen,
                    onExpandedChange = { if (!isSaving) categoryDropdownOpen = !categoryDropdownOpen }
                ) {
                    OutlinedTextField(
                        value = langState.translateCategory(category),
                        onValueChange = {},
                        readOnly = true,
                        enabled = !isSaving,
                        label = { Text(str("category")) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownOpen) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryDropdownOpen,
                        onDismissRequest = { categoryDropdownOpen = false }
                    ) {
                        allCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(langState.translateCategory(cat)) },
                                onClick = {
                                    category = cat
                                    categoryDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = descText,
                    onValueChange = {
                        descText = it
                        modalError = null
                    },
                    enabled = !isSaving,
                    label = { Text(str("items_description")) },
                    placeholder = { Text("2kg Chicken, 1 dozen Eggs") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_expense_desc")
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
                        modifier = Modifier.fillMaxWidth()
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
                            message = "${str("date_outside_cycle_warning")} (${selectedCycle.label})",
                            type = TopNotificationType.WARNING
                        )
                    }
                }

                OutlinedTextField(
                    value = noteReason,
                    onValueChange = { noteReason = it },
                    enabled = !isSaving,
                    label = { Text(str("reason_optional")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAddSheet = false },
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
                            val amt = parsedAmount
                            val validDate = normalizedDate
                            when {
                                amt == null || amt <= 0.0 -> {
                                    modalError = invalidAmountMsg
                                    topNotification.showError(invalidAmountMsg)
                                }
                                descText.isBlank() -> {
                                    modalError = enterDescMsg
                                    topNotification.showError(enterDescMsg)
                                }
                                validDate == null -> {
                                    modalError = invalidDateMsg
                                    topNotification.showError(invalidDateMsg)
                                }
                                else -> {
                                    isSaving = true
                                    modalError = null
                                    onAddExpense(
                                        amt,
                                        category,
                                        descText.trim(),
                                        validDate,
                                        noteReason.trim().ifBlank { null },
                                        {
                                            isSaving = false
                                            showAddSheet = false
                                            topNotification.showSuccess(expenseSavedMsg)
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
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("save_expense_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = Color.Black)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(str("saving_dots"), fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(str("save_expense"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showDatePicker) {
            val initialMillis = remember(normalizedDate) {
                expenseIsoToUtcMillis(normalizedDate ?: todayDate)
            }
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateText = expenseUtcMillisToIso(millis)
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

    // Delete Dialog with mandatory reason
    showDeleteDialog?.let { target ->
        val deletedMsg = str("expense_deleted")
        AlertDialog(
            onDismissRequest = { if (!isDeletingExpense) showDeleteDialog = null },
            title = { Text(str("delete_expense_title"), color = RoseGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "৳${String.format(Locale.US, "%.2f", target.amount)} — ${target.description}",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = deleteReason,
                        onValueChange = { deleteReason = it },
                        enabled = !isDeletingExpense,
                        label = { Text(str("deletion_reason")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (deleteReason.isNotBlank()) {
                            isDeletingExpense = true
                            onDeleteExpense(
                                target.id,
                                deleteReason.trim(),
                                {
                                    isDeletingExpense = false
                                    showDeleteDialog = null
                                    deleteReason = ""
                                    topNotification.showSuccess(deletedMsg)
                                },
                                { err ->
                                    isDeletingExpense = false
                                    topNotification.showError(err)
                                }
                            )
                        }
                    },
                    enabled = deleteReason.isNotBlank() && !isDeletingExpense,
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White)
                ) {
                    Text(if (isDeletingExpense) str("saving_dots") else str("delete"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingExpense,
                    onClick = { showDeleteDialog = null }
                ) {
                    Text(str("cancel"), color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }

    if (showCyclePickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCyclePickerSheet = false },
            containerColor = Slate900
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = str("select_month_cycle"),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = { showCyclePickerSheet = false }) {
                        Icon(Icons.Default.Close, contentDescription = str("close"), tint = TextSecondary)
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableCycles, key = { it.startDate }) { cycle ->
                        val isSelected = cycle.startDate == selectedCycle.startDate
                        Surface(
                            onClick = {
                                selectedCycleStart = cycle.startDate
                                showCyclePickerSheet = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) CyanGlow.copy(alpha = 0.16f) else Slate850,
                            border = BorderStroke(0.75.dp, if (isSelected) CyanGlow else Slate700.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expenses_cycle_option_${cycle.startDate}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = cycle.label,
                                        color = if (isSelected) CyanGlowLight else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "${cycle.startDate} → ${cycle.endDate}",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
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
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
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
            }
        }
    }
}

private fun expenseIsoToUtcMillis(isoDate: String): Long {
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

private fun expenseUtcMillisToIso(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}

private fun getCategoryColor(cat: String): Color {
    return when (cat) {
        "CHICKEN" -> RoseGlow
        "EGG" -> AmberGlow
        "FISH" -> CyanGlowLight
        "VEGETABLES" -> EmeraldGlow
        "RICE" -> Slate400
        else -> CyanGlow
    }
}
