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
import com.example.data.model.Deposit
import com.example.data.model.MarketExpense
import com.example.data.model.MealEntry
import com.example.data.model.MessMember
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

@Composable
fun LedgerTab(
    members: List<MessMember>,
    meals: List<MealEntry>,
    expenses: List<MarketExpense>,
    deposits: List<Deposit>,
    openingFund: Double = 0.0,
    currentUserId: String? = null,
    isAdmin: Boolean = true
) {
    var selectedView by remember { mutableStateOf(if (isAdmin) "MESS" else "PERSONAL") }

    val totalMeals = meals.sumOf { it.totalMeals }
    val totalExpenses = expenses.sumOf { it.amount }
    val mealRate = if (totalMeals > 0.0) totalExpenses / totalMeals else 0.0
    val totalDeposits = deposits.sumOf { it.amount }
    val fundBalance = openingFund + totalDeposits - totalExpenses

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Toggle between Personal & Mess Ledger
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Financial Ledgers",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Verified calculations & member settlements",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Mess Ledger", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { selectedView = "PERSONAL" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedView == "PERSONAL") CyanGlow else Color.Transparent,
                            contentColor = if (selectedView == "PERSONAL") Color.Black else TextSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Personal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (selectedView == "MESS") {
            // Mess Ledger Summary
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassCard(
                        borderColor = CyanGlow.copy(alpha = 0.5f),
                        backgroundColor = Slate900.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "MESS FINANCIAL STATEMENT",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanGlowLight,
                                fontWeight = FontWeight.Bold
                            )
                            Divider(color = Slate700)

                            LedgerLine("Total Recorded Meals", "$totalMeals Meals", TextPrimary)
                            LedgerLine("Total Market Expenses", "৳${"%.2f".format(totalExpenses)}", RoseGlow)
                            LedgerLine("Calculated Meal Rate (Expenses ÷ Meals)", "৳${"%.2f".format(mealRate)} / meal", CyanGlowLight, isBold = true)
                            LedgerLine("Total Member Deposits Received", "৳${"%.2f".format(totalDeposits)}", EmeraldGlowLight)
                            LedgerLine("Opening Fund Balance", "৳${"%.2f".format(openingFund)}", TextSecondary)
                            Divider(color = Slate700)
                            LedgerLine("Current Available Fund Balance", "৳${"%.2f".format(fundBalance)}", if (fundBalance >= 0) EmeraldGlowLight else RoseGlow, isBold = true)
                        }
                    }
                }

                item {
                    Text(
                        text = "Member Balances Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                items(members.filter { it.status == "ACTIVE" }, key = { it.uid }) { m ->
                    val mMeals = meals.filter { it.memberUid == m.uid }.sumOf { it.totalMeals }
                    val mDeposits = deposits.filter { it.memberUid == m.uid }.sumOf { it.amount }
                    val mCost = mMeals * mealRate
                    val net = mDeposits - mCost

                    GlassCard(
                        borderColor = if (net >= 0) EmeraldGlow.copy(alpha = 0.3f) else RoseGlow.copy(alpha = 0.3f),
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
                                    text = m.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$mMeals Meals • Deposited: ৳${"%.2f".format(mDeposits)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "Meal Cost: ৳${"%.2f".format(mCost)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (net >= 0) "+৳${"%.2f".format(net)}" else "-৳${"%.2f".format(-net)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (net >= 0) EmeraldGlowLight else RoseGlow
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = (if (net >= 0) EmeraldGlow else RoseGlow).copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = if (net >= 0) "Advance" else "Due",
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
            }
        } else {
            // Personal Ledger for active user or selected member
            val targetUid = currentUserId ?: members.firstOrNull()?.uid ?: ""
            val member = members.firstOrNull { it.uid == targetUid } ?: members.firstOrNull()

            val mMeals = meals.filter { it.memberUid == member?.uid }.sumOf { it.totalMeals }
            val mDeposits = deposits.filter { it.memberUid == member?.uid }.sumOf { it.amount }
            val mCost = mMeals * mealRate
            val net = mDeposits - mCost

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassCard(
                        borderColor = EmeraldGlow.copy(alpha = 0.5f),
                        backgroundColor = Slate900.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PERSONAL LEDGER",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldGlowLight,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = member?.name ?: "Member",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Divider(color = Slate700)

                            LedgerLine("My Total Meals Count", "$mMeals Meals", TextPrimary)
                            LedgerLine("Current Mess Meal Rate", "৳${"%.2f".format(mealRate)}", CyanGlowLight)
                            LedgerLine("My Total Meal Expense (Meals × Rate)", "৳${"%.2f".format(mCost)}", RoseGlow, isBold = true)
                            LedgerLine("Total Deposits Handed to Manager", "৳${"%.2f".format(mDeposits)}", EmeraldGlowLight, isBold = true)
                            Divider(color = Slate700)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (net >= 0) "Net Advance Balance" else "Outstanding Due Amount",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "৳${"%.2f".format(if (net >= 0) net else -net)}",
                                    color = if (net >= 0) EmeraldGlowLight else RoseGlow,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Recent Transactions for ${member?.name ?: "You"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                val myDeposits = deposits.filter { it.memberUid == member?.uid }
                if (myDeposits.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Slate850,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No personal deposits recorded for this member.",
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
                                Column {
                                    Text(dep.description, color = TextPrimary, fontWeight = FontWeight.Bold)
                                    Text(dep.date, color = TextSecondary, fontSize = 11.sp)
                                }
                                Text("+৳${"%.2f".format(dep.amount)}", color = EmeraldGlowLight, fontWeight = FontWeight.Bold)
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
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
