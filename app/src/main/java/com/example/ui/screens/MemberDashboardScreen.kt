package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.LanguageToggle
import com.example.ui.components.StatCard
import com.example.ui.theme.*

@Composable
fun MemberDashboardScreen(
    currentMember: MessMember?,
    mess: Mess?,
    meals: List<MealEntry>,
    expenses: List<MarketExpense>,
    deposits: List<Deposit>,
    notices: List<Notice>,
    allMembers: List<MessMember>,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("PERSONAL") } // "PERSONAL", "MESS", "NOTICES", "DIRECTORY"
    var showLeaveDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val totalMeals = meals.sumOf { it.totalMeals }
    val totalExpenses = expenses.sumOf { it.amount }
    val mealRate = if (totalMeals > 0.0) totalExpenses / totalMeals else 0.0

    val myUid = currentMember?.uid ?: ""
    val myMeals = meals.filter { it.memberUid == myUid }.sumOf { it.totalMeals }
    val myDeposits = deposits.filter { it.memberUid == myUid }.sumOf { it.amount }
    val myCost = myMeals * mealRate
    val myNet = myDeposits - myCost

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Slate950, Slate900, Slate950)))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // App Bar
            Surface(
                color = Slate900.copy(alpha = 0.95f),
                border = BorderStroke(0.5.dp, GlassBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(CyanGlow))
                                Text(
                                    text = mess?.name ?: "sb-messmate",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = "Member: ${currentMember?.name ?: "Resident"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanGlowLight
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LanguageToggle()
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("member_sign_out_button")
                            ) {
                                Icon(Icons.Default.Logout, contentDescription = "Sign Out", tint = RoseGlow, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val tabs = listOf(
                        "PERSONAL" to "My Ledger",
                        "MESS" to "Mess Public Stats",
                        "NOTICES" to "Notices",
                        "DIRECTORY" to "Residents"
                    )

                    ScrollableTabRow(
                        selectedTabIndex = tabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0),
                        edgePadding = 0.dp,
                        containerColor = Color.Transparent,
                        divider = {}
                    ) {
                        tabs.forEach { (tabKey, label) ->
                            val isSelected = selectedTab == tabKey
                            Tab(
                                selected = isSelected,
                                onClick = { selectedTab = tabKey },
                                text = {
                                    Text(
                                        text = label,
                                        color = if (isSelected) CyanGlow else TextSecondary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Tab Content
            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    "PERSONAL" -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Personal Balance Overview
                        item {
                            GlassCard(
                                borderColor = if (myNet >= 0) EmeraldGlow.copy(alpha = 0.6f) else RoseGlow.copy(alpha = 0.6f),
                                backgroundColor = Slate850,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "MY CURRENT ACCOUNT STATUS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (myNet >= 0) EmeraldGlowLight else RoseGlow,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (myNet >= 0) "Available Advance Fund" else "Pending Due Amount",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "৳${"%.2f".format(if (myNet >= 0) myNet else -myNet)}",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (myNet >= 0) EmeraldGlowLight else RoseGlow
                                        )
                                    }
                                    Divider(color = Slate700)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Total Meals Consumed:", color = TextSecondary, fontSize = 13.sp)
                                        Text("$myMeals Meals", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Current Meal Rate:", color = TextSecondary, fontSize = 13.sp)
                                        Text("৳${"%.2f".format(mealRate)}", color = CyanGlowLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Calculated Meal Cost:", color = TextSecondary, fontSize = 13.sp)
                                        Text("৳${"%.2f".format(myCost)}", color = RoseGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Total Deposits Paid:", color = TextSecondary, fontSize = 13.sp)
                                        Text("৳${"%.2f".format(myDeposits)}", color = EmeraldGlowLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        // My Deposits History
                        item {
                            Text("My Deposit History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }

                        val myDepList = deposits.filter { it.memberUid == myUid }
                        if (myDepList.isEmpty()) {
                            item {
                                EmptyGlassState(message = "No deposits recorded under your profile yet.", icon = Icons.Default.Receipt)
                            }
                        } else {
                            items(myDepList.sortedByDescending { it.date }, key = { it.id }) { dep ->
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
                                            Text("${dep.date} • ${dep.reference ?: "Cash"}", color = TextSecondary, fontSize = 11.sp)
                                        }
                                        Text("+৳${"%.2f".format(dep.amount)}", color = EmeraldGlowLight, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Leave Mess Request (Section 10)
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedButton(
                                onClick = { showLeaveDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("submit_leave_request_button"),
                                border = BorderStroke(1.dp, RoseGlow.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow)
                            ) {
                                Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Submit Mess Leave Request")
                            }
                        }
                    }

                    "MESS" -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StatCard(
                                    title = "Current Meal Rate",
                                    value = "৳${"%.2f".format(mealRate)}",
                                    icon = Icons.Default.Calculate,
                                    accentColor = CyanGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    title = "Total Mess Meals",
                                    value = "$totalMeals",
                                    icon = Icons.Default.Restaurant,
                                    accentColor = EmeraldGlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            StatCard(
                                title = "Total Mess Market Expenses",
                                value = "৳${"%.2f".format(totalExpenses)}",
                                icon = Icons.Default.ShoppingCart,
                                accentColor = AmberGlow,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        item {
                            Text("All Members' Meal Counts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }

                        items(allMembers.filter { it.status == "ACTIVE" }, key = { it.uid }) { m ->
                            val memberM = meals.filter { it.memberUid == m.uid }.sumOf { it.totalMeals }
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
                                    Text(m.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                                    Text("$memberM Meals", color = CyanGlowLight, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    "NOTICES" -> NoticesTab(
                        notices = notices,
                        onPublishNotice = { _, _, _ -> },
                        isAdmin = false
                    )

                    "DIRECTORY" -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text("Mess Community Directory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("Public resident roster (private NID & IDs are protected)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }

                        items(allMembers.filter { it.status == "ACTIVE" }, key = { it.uid }) { m ->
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
                                        Text(m.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                                        Text(m.role, color = CyanGlowLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = EmeraldGlow.copy(alpha = 0.2f)
                                    ) {
                                        Text("Active Resident", color = EmeraldGlowLight, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Request to Leave Mess", color = RoseGlow, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Per mess bylaws, your current net balance (৳${"%.2f".format(myNet)}) must be settled before full departure. Submit this notification to your Admin?",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDialog = false
                        Toast.makeText(context, "Leave request submitted to Admin for balance settlement.", Toast.LENGTH_LONG).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White)
                ) {
                    Text("Submit Request", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = Slate900
        )
    }
}
