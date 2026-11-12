package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MarketExpense
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesTab(
    expenses: List<MarketExpense>,
    onAddExpense: (amount: Double, category: String, description: String, date: String, reason: String?) -> Unit,
    onDeleteExpense: (expenseId: String, reason: String) -> Unit,
    isAdmin: Boolean = true
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf<MarketExpense?>(null) }
    var deleteReason by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }

    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    val totalAmount = expenses.sumOf { it.amount }
    val chickenTotal = expenses.filter { it.category == "CHICKEN" }.sumOf { it.amount }
    val eggTotal = expenses.filter { it.category == "EGG" }.sumOf { it.amount }

    val filteredList = if (selectedCategoryFilter == "ALL") {
        expenses
    } else {
        expenses.filter { it.category == selectedCategoryFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Market Expenses",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Total Expenses: ৳${"%.2f".format(totalAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberGlow
                )
            }

            if (isAdmin) {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("open_add_expense_dialog_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Expense", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Dedicated Chicken & Egg Highlights (Section 14 requirement)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = Slate850,
                border = BorderStroke(1.dp, RoseGlow.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.DinnerDining, contentDescription = null, tint = RoseGlow, modifier = Modifier.size(16.dp))
                        Text("Chicken Expense", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("৳${"%.2f".format(chickenTotal)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
            }

            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = Slate850,
                border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Egg, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(16.dp))
                        Text("Egg Expense", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("৳${"%.2f".format(eggTotal)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
            }
        }

        // Category Filter Chips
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
                            text = cat,
                            color = if (selected) AmberGlow else TextSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        if (filteredList.isEmpty()) {
            EmptyGlassState(
                message = "No expenses recorded in this category.",
                icon = Icons.Default.ReceiptLong
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredList.sortedByDescending { it.date }, key = { it.id }) { item ->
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = getCategoryColor(item.category).copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = item.category,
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
                                    text = "Recorded by: ${item.recordedBy}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "৳${"%.2f".format(item.amount)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary
                                )
                                if (isAdmin) {
                                    IconButton(onClick = { showDeleteDialog = item }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete",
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

    // Add Expense Dialog
    if (showAddDialog) {
        var amountText by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("GENERAL") }
        var descText by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf(todayDate) }
        var noteReason by remember { mutableStateOf("") }
        var categoryDropdownOpen by remember { mutableStateOf(false) }

        val allCategories = listOf("GENERAL", "CHICKEN", "EGG", "VEGETABLES", "FISH", "RICE", "GROCERY", "OTHER")

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Market Expense", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (৳)") },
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
                        onExpandedChange = { categoryDropdownOpen = !categoryDropdownOpen }
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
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
                                    text = { Text(cat) },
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
                        onValueChange = { descText = it },
                        label = { Text("Items Description") },
                        placeholder = { Text("e.g. 2kg broiler chicken, 1 dozen eggs") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_expense_desc")
                    )

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull()
                        if (amt != null && amt > 0.0 && descText.isNotBlank()) {
                            onAddExpense(amt, category, descText, dateText, noteReason.ifBlank { null })
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_expense_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = Color.Black)
                ) {
                    Text("Save Expense", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }

    // Delete Dialog with mandatory reason
    if (showDeleteDialog != null) {
        val target = showDeleteDialog!!
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("Delete Expense Record", color = RoseGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Deleting an expense alters the historical Meal Rate. Provide an audit justification for removing ৳${target.amount} (${target.description}).",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = deleteReason,
                        onValueChange = { deleteReason = it },
                        label = { Text("Mandatory Deletion Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (deleteReason.isNotBlank()) {
                            onDeleteExpense(target.id, deleteReason)
                            showDeleteDialog = null
                            deleteReason = ""
                        }
                    },
                    enabled = deleteReason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White)
                ) {
                    Text("Delete Expense", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }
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
