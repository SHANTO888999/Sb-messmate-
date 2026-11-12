package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import com.example.data.model.Deposit
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepositsTab(
    deposits: List<Deposit>,
    members: List<MessMember>,
    onAddDeposit: (memberUid: String, memberName: String, amount: Double, date: String, desc: String, ref: String?) -> Unit,
    isAdmin: Boolean = true,
    filterMemberUid: String? = null
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    val displayedDeposits = if (filterMemberUid != null) {
        deposits.filter { it.memberUid == filterMemberUid }
    } else {
        deposits
    }

    val totalDeposits = displayedDeposits.sumOf { it.amount }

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
                    text = "Deposit Register",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Total Funds Collected: ৳${"%.2f".format(totalDeposits)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldGlowLight
                )
            }

            if (isAdmin) {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("open_add_deposit_dialog_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Deposit", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (displayedDeposits.isEmpty()) {
            EmptyGlassState(
                message = "No member deposits recorded yet.",
                icon = Icons.Default.Savings
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayedDeposits.sortedByDescending { it.date }, key = { it.id }) { item ->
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
                                    Text(
                                        text = item.memberName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = EmeraldGlow.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = item.date,
                                            color = EmeraldGlowLight,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                if (!item.reference.isNullOrBlank()) {
                                    Text(
                                        text = "Ref: ${item.reference}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyanGlowLight,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldGlow.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "+৳${"%.2f".format(item.amount)}",
                                    color = EmeraldGlowLight,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Deposit Dialog
    if (showAddDialog) {
        var selectedMember by remember { mutableStateOf(members.firstOrNull { it.status == "ACTIVE" }) }
        var amountText by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf(todayDate) }
        var descText by remember { mutableStateOf("Monthly Advance Deposit") }
        var refText by remember { mutableStateOf("") }
        var dropdownOpen by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Record Member Deposit", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownOpen,
                        onExpandedChange = { dropdownOpen = !dropdownOpen }
                    ) {
                        OutlinedTextField(
                            value = selectedMember?.name ?: "Select Member",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Member") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownOpen) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownOpen,
                            onDismissRequest = { dropdownOpen = false }
                        ) {
                            members.filter { it.status == "ACTIVE" }.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.name) },
                                    onClick = {
                                        selectedMember = m
                                        dropdownOpen = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Deposit Amount (৳)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_deposit_amount")
                    )

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = descText,
                        onValueChange = { descText = it },
                        label = { Text("Description / Note") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = refText,
                        onValueChange = { refText = it },
                        label = { Text("Trx ID / Bank Reference (Optional)") },
                        placeholder = { Text("e.g. bKash TrxID #8X7Z92K") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = selectedMember
                        val amt = amountText.toDoubleOrNull()
                        if (m != null && amt != null && amt > 0.0) {
                            onAddDeposit(m.uid, m.name, amt, dateText, descText, refText.ifBlank { null })
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_deposit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black)
                ) {
                    Text("Save Deposit", fontWeight = FontWeight.Bold)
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
}
