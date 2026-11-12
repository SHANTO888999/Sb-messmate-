package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.example.data.model.MealEntry
import com.example.data.model.MessMember
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsTab(
    members: List<MessMember>,
    meals: List<MealEntry>,
    onAddMeal: (memberUid: String, memberName: String, date: String, b: Double, l: Double, d: Double, s: Double, reason: String?) -> Unit,
    onDeleteMeal: (mealId: String, reason: String) -> Unit,
    isAdmin: Boolean = true
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf<MealEntry?>(null) }
    var deleteReason by remember { mutableStateOf("") }

    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Meals Header & Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Daily Meal Manager",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Total Recorded Meals: ${meals.sumOf { it.totalMeals }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyanGlowLight
                )
            }

            if (isAdmin) {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("open_add_meal_dialog_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Meals", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (meals.isEmpty()) {
            EmptyGlassState(
                message = "No meal entries recorded yet. Tap '+ Add Meals' to record daily counts.",
                icon = Icons.Default.RestaurantMenu
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(meals.sortedByDescending { it.date }, key = { it.id }) { meal ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = Slate700,
                        backgroundColor = Slate850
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
                                        text = meal.memberName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CyanGlow.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = meal.date,
                                            color = CyanGlowLight,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MealChip("B", meal.breakfast)
                                    MealChip("L", meal.lunch)
                                    MealChip("D", meal.dinner)
                                    if (meal.snacks > 0) MealChip("S", meal.snacks)
                                }

                                if (!meal.editReason.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Note: ${meal.editReason}",
                                        color = AmberGlow,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldGlow.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "${meal.totalMeals} Meals",
                                        color = EmeraldGlowLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }

                                if (isAdmin) {
                                    IconButton(
                                        onClick = { showDeleteDialog = meal },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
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

    // Add Meal Dialog
    if (showAddDialog) {
        var selectedMember by remember { mutableStateOf(members.firstOrNull { it.status == "ACTIVE" }) }
        var dateText by remember { mutableStateOf(todayDate) }
        var breakfastCount by remember { mutableStateOf("0") }
        var lunchCount by remember { mutableStateOf("1") }
        var dinnerCount by remember { mutableStateOf("1") }
        var snacksCount by remember { mutableStateOf("0") }
        var noteReason by remember { mutableStateOf("") }
        var memberDropdownOpen by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text("Record Daily Meals", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Member Dropdown
                    ExposedDropdownMenuBox(
                        expanded = memberDropdownOpen,
                        onExpandedChange = { memberDropdownOpen = !memberDropdownOpen }
                    ) {
                        OutlinedTextField(
                            value = selectedMember?.name ?: "Select Member",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Member") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberDropdownOpen) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanGlow,
                                unfocusedBorderColor = Slate600
                            )
                        )
                        ExposedDropdownMenu(
                            expanded = memberDropdownOpen,
                            onDismissRequest = { memberDropdownOpen = false }
                        ) {
                            members.filter { it.status == "ACTIVE" }.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.name) },
                                    onClick = {
                                        selectedMember = m
                                        memberDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = breakfastCount,
                            onValueChange = { breakfastCount = it },
                            label = { Text("Breakfast") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lunchCount,
                            onValueChange = { lunchCount = it },
                            label = { Text("Lunch") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dinnerCount,
                            onValueChange = { dinnerCount = it },
                            label = { Text("Dinner") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = snacksCount,
                            onValueChange = { snacksCount = it },
                            label = { Text("Snacks") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = noteReason,
                        onValueChange = { noteReason = it },
                        label = { Text("Correction Note (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = selectedMember
                        if (m != null) {
                            val b = breakfastCount.toDoubleOrNull() ?: 0.0
                            val l = lunchCount.toDoubleOrNull() ?: 0.0
                            val d = dinnerCount.toDoubleOrNull() ?: 0.0
                            val s = snacksCount.toDoubleOrNull() ?: 0.0
                            onAddMeal(m.uid, m.name, dateText, b, l, d, s, noteReason.ifBlank { null })
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_meal_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Text("Save Record", fontWeight = FontWeight.Bold)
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

    // Delete Meal Confirmation Dialog with mandatory reason (Section 13)
    if (showDeleteDialog != null) {
        val target = showDeleteDialog!!
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("Confirm Meal Deletion", color = RoseGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Per financial audit policies, a valid reason is mandatory to delete ${target.memberName}'s meal entry on ${target.date}.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = deleteReason,
                        onValueChange = { deleteReason = it },
                        label = { Text("Mandatory Deletion Reason") },
                        placeholder = { Text("e.g. Member was absent on tour") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_meal_delete_reason"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RoseGlow,
                            unfocusedBorderColor = Slate600
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (deleteReason.isNotBlank()) {
                            onDeleteMeal(target.id, deleteReason)
                            showDeleteDialog = null
                            deleteReason = ""
                        }
                    },
                    enabled = deleteReason.isNotBlank(),
                    modifier = Modifier.testTag("confirm_delete_meal_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White)
                ) {
                    Text("Delete Record", fontWeight = FontWeight.Bold)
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

@Composable
private fun MealChip(label: String, count: Double) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Slate800,
        border = BorderStroke(0.5.dp, Slate700)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(if (count % 1.0 == 0.0) count.toInt().toString() else count.toString(), color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
