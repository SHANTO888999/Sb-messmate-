package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.components.DarkNeonLensBottomBar
import com.example.ui.components.DashboardBottomNavItem
import com.example.ui.components.DashboardSideMenuSheet
import com.example.ui.components.DashboardTopBar
import com.example.ui.components.GlassCard
import com.example.ui.components.StatCard
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun MemberDashboardScreen(
    currentMember: MessMember?,
    currentProfile: UserProfile? = null,
    mess: Mess?,
    meals: List<MealEntry>,
    expenses: List<MarketExpense>,
    deposits: List<Deposit>,
    notices: List<Notice>,
    allMembers: List<MessMember>,
    onUpdateProfilePhoto: (String) -> Unit = {},
    onSignOut: () -> Unit
) {
    // Default landing tab is HOME centered in DarkNeonLensBottomBar
    var currentNav by remember { mutableStateOf(DashboardBottomNavItem.HOME) }
    var showDirectoryView by remember { mutableStateOf(false) }
    var showOnlyMyDeposits by remember { mutableStateOf(true) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }

    if (!drawerState.isOpen && showDirectoryView) {
        BackHandler { showDirectoryView = false }
    }

    val totalMeals = meals.sumOf { it.totalMeals }
    val totalExpenses = expenses.sumOf { it.amount }
    val mealRate = if (totalMeals > 0.0) totalExpenses / totalMeals else 0.0

    val myUid = currentMember?.uid?.takeIf { it.isNotBlank() } ?: currentProfile?.uid ?: ""
    val myMeals = meals.filter { it.memberUid == myUid }.sumOf { it.totalMeals }
    val myDeposits = deposits.filter { it.memberUid == myUid }.sumOf { it.amount }
    val myCost = myMeals * mealRate
    val myNet = myDeposits - myCost

    val resolvedName = currentProfile?.fullName?.takeIf { it.isNotBlank() }
        ?: currentMember?.name?.takeIf { it.isNotBlank() }
        ?: "Resident"
    val resolvedPhoto = currentProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: currentMember?.photoUrl
    val resolvedEmail = currentProfile?.email?.takeIf { it.isNotBlank() }
        ?: currentMember?.email
        ?: ""
    val resolvedPhone = currentProfile?.phone?.takeIf { it.isNotBlank() }
        ?: currentMember?.phone
        ?: ""

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DashboardSideMenuSheet(
                messName = mess?.name ?: "SB-MessMate",
                userName = resolvedName,
                userRoleLabel = currentMember?.role ?: "Resident",
                userEmail = resolvedEmail,
                userPhone = resolvedPhone,
                photoUrl = resolvedPhoto,
                isAdmin = false,
                onUpdateProfilePhoto = onUpdateProfilePhoto,
                onOpenMembers = { showDirectoryView = true },
                onSignOut = onSignOut,
                onCloseDrawer = { coroutineScope.launch { drawerState.close() } }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Slate950, Slate900, Slate950)))
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    DashboardTopBar(
                        messName = mess?.name ?: "SB-MessMate",
                        userName = resolvedName,
                        userRoleLabel = currentMember?.role ?: "Resident",
                        photoUrl = resolvedPhoto,
                        isAdmin = false,
                        onProfileClick = {
                            coroutineScope.launch { drawerState.open() }
                        }
                    )
                },
                bottomBar = {
                    DarkNeonLensBottomBar(
                        selectedItem = if (showDirectoryView) null else currentNav,
                        noticeCount = notices.size,
                        onSelectItem = { item ->
                            showDirectoryView = false
                            currentNav = item
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showDirectoryView) {
                        Surface(
                            color = Slate900.copy(alpha = 0.85f),
                            border = BorderStroke(0.5.dp, CyanGlow.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { showDirectoryView = false },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Slate800,
                                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back to Home",
                                            tint = CyanGlowLight,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Home",
                                            color = CyanGlowLight,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = "Mess Community Directory",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Text(
                                    "Public resident roster (private NID & IDs are protected)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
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
                                            Text(
                                                "Active Resident",
                                                color = EmeraldGlowLight,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        when (currentNav) {
                            DashboardBottomNavItem.DEPOSIT -> Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = showOnlyMyDeposits,
                                        onClick = { showOnlyMyDeposits = true },
                                        label = { Text("My Deposits") }
                                    )
                                    FilterChip(
                                        selected = !showOnlyMyDeposits,
                                        onClick = { showOnlyMyDeposits = false },
                                        label = { Text("All Mess Deposits") }
                                    )
                                }
                                DepositsTab(
                                    deposits = deposits,
                                    members = allMembers,
                                    onAddDeposit = { _, _, _, _, _, _ -> },
                                    isAdmin = false,
                                    filterMemberUid = if (showOnlyMyDeposits && myUid.isNotBlank()) myUid else null
                                )
                            }

                            DashboardBottomNavItem.EXPENSE -> ExpensesTab(
                                expenses = expenses,
                                onAddExpense = { _, _, _, _, _ -> },
                                onDeleteExpense = { _, _ -> },
                                isAdmin = false
                            )

                            DashboardBottomNavItem.HOME -> LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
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
                                            HorizontalDivider(color = Slate700)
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

                                // Mess Public Stats
                                item {
                                    Text(
                                        text = "Mess Public Overview",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                }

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
                                            modifier = Modifier.weight(1f),
                                            onClick = { currentNav = DashboardBottomNavItem.MEAL }
                                        )
                                    }
                                }

                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        StatCard(
                                            title = "Market Expenses",
                                            value = "৳${"%.2f".format(totalExpenses)}",
                                            icon = Icons.Default.ShoppingCart,
                                            accentColor = AmberGlow,
                                            modifier = Modifier.weight(1f),
                                            onClick = { currentNav = DashboardBottomNavItem.EXPENSE }
                                        )
                                        StatCard(
                                            title = "Active Residents",
                                            value = "${allMembers.count { it.status == "ACTIVE" }}",
                                            icon = Icons.Default.People,
                                            accentColor = PurpleGlow,
                                            subtitle = "View directory",
                                            modifier = Modifier.weight(1f),
                                            onClick = { showDirectoryView = true }
                                        )
                                    }
                                }

                                // Leave Mess Request
                                item {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = { showLeaveDialog = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("submit_leave_request_button"),
                                        border = BorderStroke(1.dp, RoseGlow.copy(alpha = 0.5f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseGlow)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Submit Mess Leave Request")
                                    }
                                }
                            }

                            DashboardBottomNavItem.MEAL -> MealsTab(
                                members = allMembers,
                                meals = meals,
                                onAddMeal = { _, _, _, _, _, _, _, _ -> },
                                onDeleteMeal = { _, _ -> },
                                isAdmin = false
                            )

                            DashboardBottomNavItem.NOTICE -> NoticesTab(
                                notices = notices,
                                onPublishNotice = { _, _, _ -> },
                                isAdmin = false
                            )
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
