package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.viewmodel.DashboardTab
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.str
import kotlinx.coroutines.launch

@Composable
fun AdminDashboardScreen(
    mess: Mess?,
    currentProfile: UserProfile? = null,
    summary: FinancialSummary,
    members: List<MessMember>,
    meals: List<MealEntry>,
    expenses: List<MarketExpense>,
    deposits: List<Deposit>,
    notices: List<Notice>,
    auditLogs: List<AuditLog>,
    backups: List<BackupRecord>,
    onUpdateProfilePhoto: (String) -> Unit = {},
    onAddMeal: (memberUid: String, memberName: String, date: String, b: Double, l: Double, d: Double, s: Double, reason: String?) -> Unit,
    onDeleteMeal: (mealId: String, reason: String) -> Unit,
    onAddExpense: (amount: Double, category: String, desc: String, date: String, reason: String?) -> Unit,
    onDeleteExpense: (expenseId: String, reason: String) -> Unit,
    onAddDeposit: (memberUid: String, memberName: String, amount: Double, date: String, desc: String, ref: String?) -> Unit,
    onPublishNotice: (title: String, content: String, isPinned: Boolean) -> Unit,
    onApproveMember: (memberUid: String) -> Unit,
    onRejectMember: (memberUid: String, reason: String) -> Unit,
    onSuspendMember: (memberUid: String, reason: String) -> Unit,
    onReactivateMember: (memberUid: String) -> Unit,
    onRemoveMember: (memberUid: String, reason: String) -> Unit,
    onRegenerateKey: () -> Unit,
    onToggleKey: (Boolean) -> Unit,
    onCreateBackup: ((BackupRecord) -> Unit) -> Unit,
    onSignOut: () -> Unit
) {
    // Default landing tab is HOME (Overview) centered in the 5-item Dark Neon Lens bar
    var currentTab by remember { mutableStateOf(DashboardTab.OVERVIEW) }
    var membersInitialSection by remember { mutableStateOf(MembersSection.ACTIVE) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    val selectedBottomNav = when (currentTab) {
        DashboardTab.DEPOSITS -> DashboardBottomNavItem.DEPOSIT
        DashboardTab.EXPENSES -> DashboardBottomNavItem.EXPENSE
        DashboardTab.OVERVIEW -> DashboardBottomNavItem.HOME
        DashboardTab.MEALS -> DashboardBottomNavItem.MEAL
        DashboardTab.NOTICES -> DashboardBottomNavItem.NOTICE
        else -> null
    }

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }

    if (!drawerState.isOpen && (currentTab == DashboardTab.MEMBERS || currentTab == DashboardTab.LEDGER || currentTab == DashboardTab.SETTINGS)) {
        BackHandler {
            currentTab = DashboardTab.OVERVIEW
        }
    }

    val adminMember = members.firstOrNull { it.uid == currentProfile?.uid }
        ?: members.firstOrNull { it.role == "ADMIN" }
    val resolvedName = currentProfile?.fullName?.takeIf { it.isNotBlank() }
        ?: mess?.ownerName?.takeIf { it.isNotBlank() }
        ?: "Admin"
    val resolvedPhoto = currentProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: adminMember?.photoUrl
    val resolvedEmail = currentProfile?.email?.takeIf { it.isNotBlank() }
        ?: mess?.ownerEmail
        ?: ""
    val resolvedPhone = currentProfile?.phone?.takeIf { it.isNotBlank() }
        ?: adminMember?.phone
        ?: ""

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DashboardSideMenuSheet(
                messName = mess?.name ?: "SB-MessMate",
                userName = resolvedName,
                userRoleLabel = "Mess Admin",
                userEmail = resolvedEmail,
                userPhone = resolvedPhone,
                photoUrl = resolvedPhoto,
                secretKey = mess?.secretKey,
                isAdmin = true,
                pendingJoinRequests = summary.pendingJoinRequests,
                onUpdateProfilePhoto = onUpdateProfilePhoto,
                onOpenMembers = {
                    membersInitialSection = if (summary.pendingJoinRequests > 0) MembersSection.REQUESTS else MembersSection.ACTIVE
                    currentTab = DashboardTab.MEMBERS
                },
                onOpenLedger = { currentTab = DashboardTab.LEDGER },
                onOpenSettings = { currentTab = DashboardTab.SETTINGS },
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
                        userRoleLabel = "Mess Admin",
                        photoUrl = resolvedPhoto,
                        isAdmin = true,
                        pendingRequestsCount = summary.pendingJoinRequests,
                        onProfileClick = {
                            coroutineScope.launch { drawerState.open() }
                        }
                    )
                },
                bottomBar = {
                    DarkNeonLensBottomBar(
                        selectedItem = selectedBottomNav,
                        noticeCount = notices.size,
                        onSelectItem = { navItem ->
                            currentTab = when (navItem) {
                                DashboardBottomNavItem.DEPOSIT -> DashboardTab.DEPOSITS
                                DashboardBottomNavItem.EXPENSE -> DashboardTab.EXPENSES
                                DashboardBottomNavItem.HOME -> DashboardTab.OVERVIEW
                                DashboardBottomNavItem.MEAL -> DashboardTab.MEALS
                                DashboardBottomNavItem.NOTICE -> DashboardTab.NOTICES
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Sub-page contextual back bar for Members, Ledger, Settings
                    if (selectedBottomNav == null) {
                        val subTitle = when (currentTab) {
                            DashboardTab.MEMBERS -> "Member Directory & Join Approvals"
                            DashboardTab.LEDGER -> "Mess Financial Ledger"
                            else -> "Settings & Cloud Backup"
                        }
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
                                    onClick = { currentTab = DashboardTab.OVERVIEW },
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
                                    text = subTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            DashboardTab.OVERVIEW -> OverviewTabContent(
                                summary = summary,
                                mess = mess,
                                onNavigateToMembers = {
                                    membersInitialSection = MembersSection.ACTIVE
                                    currentTab = DashboardTab.MEMBERS
                                },
                                onNavigateToRequests = {
                                    membersInitialSection = MembersSection.REQUESTS
                                    currentTab = DashboardTab.MEMBERS
                                },
                                onNavigateToMeals = { currentTab = DashboardTab.MEALS },
                                onNavigateToExpenses = { currentTab = DashboardTab.EXPENSES },
                                onNavigateToDeposits = { currentTab = DashboardTab.DEPOSITS },
                                onNavigateToLedger = { currentTab = DashboardTab.LEDGER },
                                auditLogs = auditLogs
                            )
                            DashboardTab.MEALS -> MealsTab(
                                members = members,
                                meals = meals,
                                onAddMeal = onAddMeal,
                                onDeleteMeal = onDeleteMeal,
                                isAdmin = true
                            )
                            DashboardTab.EXPENSES -> ExpensesTab(
                                expenses = expenses,
                                onAddExpense = onAddExpense,
                                onDeleteExpense = onDeleteExpense,
                                isAdmin = true
                            )
                            DashboardTab.DEPOSITS -> DepositsTab(
                                deposits = deposits,
                                members = members,
                                onAddDeposit = onAddDeposit,
                                isAdmin = true
                            )
                            DashboardTab.LEDGER -> LedgerTab(
                                members = members,
                                meals = meals,
                                expenses = expenses,
                                deposits = deposits,
                                openingFund = mess?.openingFundBalance ?: 0.0,
                                isAdmin = true
                            )
                            DashboardTab.MEMBERS -> MembersTab(
                                members = members,
                                memberLimit = mess?.memberLimit ?: 20,
                                onApprove = onApproveMember,
                                onReject = onRejectMember,
                                onSuspend = onSuspendMember,
                                onReactivate = onReactivateMember,
                                onRemove = onRemoveMember,
                                isAdmin = true,
                                initialSection = membersInitialSection
                            )
                            DashboardTab.NOTICES -> NoticesTab(
                                notices = notices,
                                onPublishNotice = onPublishNotice,
                                isAdmin = true
                            )
                            DashboardTab.ROLES, DashboardTab.APPROVALS, DashboardTab.SETTINGS -> SettingsAndBackupTab(
                                mess = mess,
                                onRegenerateKey = onRegenerateKey,
                                onToggleKey = onToggleKey,
                                onCreateBackup = onCreateBackup,
                                auditLogs = auditLogs,
                                backups = backups
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewTabContent(
    summary: FinancialSummary,
    mess: Mess?,
    onNavigateToMembers: () -> Unit,
    onNavigateToRequests: () -> Unit,
    onNavigateToMeals: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToDeposits: () -> Unit,
    onNavigateToLedger: () -> Unit,
    auditLogs: List<AuditLog>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Pending Join Request Alert Banner (if any)
        if (summary.pendingJoinRequests > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberGlow.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, AmberGlow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToRequests() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.NotificationImportant, contentDescription = null, tint = AmberGlow)
                            Column {
                                Text(
                                    text = "${summary.pendingJoinRequests} Pending Member Join Request(s)",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Tap to review profile & ID documents",
                                    color = AmberGlow,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AmberGlow)
                    }
                }
            }
        }

        // Section: Overview Cards
        item {
            Text(
                text = "Mess Financial & Operations Overview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        // 8 Overview Cards Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = str("total_active_members"),
                        value = "${summary.totalActiveMembers}/${mess?.memberLimit ?: 20}",
                        icon = Icons.Default.People,
                        accentColor = CyanGlow,
                        subtitle = "Slots in use",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToMembers
                    )
                    StatCard(
                        title = str("current_meal_rate"),
                        value = "৳${"%.2f".format(summary.mealRate)}",
                        icon = Icons.Default.Calculate,
                        accentColor = CyanGlowLight,
                        subtitle = "Expenses ÷ Meals",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToLedger
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = str("todays_meals"),
                        value = "${summary.totalMeals}",
                        icon = Icons.Default.Restaurant,
                        accentColor = EmeraldGlow,
                        subtitle = "Total counts",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToMeals
                    )
                    StatCard(
                        title = str("todays_expenses"),
                        value = "৳${"%.2f".format(summary.totalExpenses)}",
                        icon = Icons.Default.ShoppingBag,
                        accentColor = AmberGlow,
                        subtitle = "Market spending",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToExpenses
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = str("total_deposits"),
                        value = "৳${"%.2f".format(summary.totalDeposits)}",
                        icon = Icons.Default.Savings,
                        accentColor = EmeraldGlowLight,
                        subtitle = "Member funds",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToDeposits
                    )
                    StatCard(
                        title = str("fund_balance"),
                        value = "৳${"%.2f".format(summary.fundBalance)}",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = if (summary.fundBalance >= 0) EmeraldGlow else RoseGlow,
                        subtitle = "Available cash",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToLedger
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Advance Deposits",
                        value = "৳${"%.2f".format(summary.totalAdvance)}",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = EmeraldGlow,
                        subtitle = "Surplus balance",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToLedger
                    )
                    StatCard(
                        title = str("outstanding_balances"),
                        value = "৳${"%.2f".format(summary.totalOutstanding)}",
                        icon = Icons.Default.PriorityHigh,
                        accentColor = RoseGlow,
                        subtitle = "Total member dues",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToLedger
                    )
                }
            }
        }

        // Dedicated Chicken & Egg Audit Split
        item {
            GlassCard(
                borderColor = AmberGlow.copy(alpha = 0.35f),
                backgroundColor = Slate850,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PROTEIN & ESSENTIALS AUDIT BREAKDOWN",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGlow,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Chicken Purchases:", color = TextSecondary, fontSize = 13.sp)
                        Text("৳${"%.2f".format(summary.chickenExpenses)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Egg Purchases:", color = TextSecondary, fontSize = 13.sp)
                        Text("৳${"%.2f".format(summary.eggExpenses)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Recent Audit Activity Section
        item {
            Text(
                text = "Recent Operations Log",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        items(auditLogs.take(5), key = { it.id }) { log ->
            GlassCard(
                borderColor = Slate700,
                backgroundColor = Slate900.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "[${log.module}] ${log.action}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CyanGlow
                        )
                        if (!log.newValues.isNullOrBlank()) {
                            Text(text = log.newValues, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                    Text(
                        text = log.actorName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
