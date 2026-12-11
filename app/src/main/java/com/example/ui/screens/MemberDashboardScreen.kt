package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.*
import com.example.ui.components.BazarDutyOverviewCard
import com.example.ui.components.DarkNeonLensBottomBar
import com.example.ui.components.DashboardBottomNavItem
import com.example.ui.components.DashboardSideMenuSheet
import com.example.ui.components.DashboardTopBar
import com.example.ui.components.GlassCard
import com.example.ui.components.HomeQuickActionItem
import com.example.ui.components.HomeQuickActionsBar
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.MEMBER_BOTTOM_NAV_ITEMS
import com.example.ui.components.MemberMealRequestScreen
import com.example.ui.components.StatCard
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.MessDateHelper
import com.example.util.NoticeNotificationHelper
import com.example.util.isBengali
import com.example.util.str
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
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
    isMealSyncing: Boolean = false,
    onToggleTodayMeal: (isLunch: Boolean, optedIn: Boolean) -> Unit = { _, _ -> },
    onToggleDailyMeal: ((slot: MealSlot, optedIn: Boolean, date: String) -> Unit)? = null,
    onSetSelfAllMealsOn: ((
        date: String,
        activeSlots: List<String>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onUpdateProfilePhoto: (String) -> Unit = {},
    onUpdateProfileDetails: (
        fullName: String,
        phone: String,
        messName: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, onSuccess, _ -> onSuccess() },
    openNoticesSignal: Int = 0,
    mealOffRequests: List<MealOffRequest> = emptyList(),
    onSubmitMealOffRequest: (
        startDate: String,
        endDate: String,
        slots: List<String>,
        allSlots: Boolean,
        reason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, _, _, onSuccess, _ -> onSuccess() },
    onSubmitMealRequest: ((
        dayPlans: List<MealDayPlan>,
        reason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    leaveRequests: List<LeaveRequest> = emptyList(),
    onSubmitLeaveRequest: (
        reason: String?,
        netBalance: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    openMealsSignal: Int = 0,
    bazarRoster: List<BazarDuty> = emptyList(),
    cycleAdjustments: List<CycleAdjustment> = emptyList(),
    onToggleBazarDone: ((dutyId: String, completed: Boolean, onError: (String) -> Unit) -> Unit)? = null,
    onSignOut: () -> Unit
) {
    // Default landing tab is HOME centered in Member Bar (Meal, Expense, Home, Members, Notice)
    var currentNav by rememberSaveable { mutableStateOf(DashboardBottomNavItem.HOME) }
    var showProfileView by rememberSaveable { mutableStateOf(false) }
    var showSettingsView by rememberSaveable { mutableStateOf(false) }
    var showMealRequestView by rememberSaveable { mutableStateOf(false) }
    var requestedMealSubTab by rememberSaveable { mutableStateOf(MemberMealSubTab.DAILY) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var leaveReasonInput by remember { mutableStateOf("") }
    var directoryDetailTarget by remember { mutableStateOf<MessMember?>(null) }

    val context = LocalContext.current
    val topNotification = LocalTopNotification.current
    val langState = LocalLanguage.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    val pressBackMsg = str("press_back_again_exit")

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        NoticeNotificationHelper.createNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(openNoticesSignal) {
        if (openNoticesSignal > 0) {
            showMealRequestView = false
            showProfileView = false
            showSettingsView = false
            requestedMealSubTab = MemberMealSubTab.DAILY
            currentNav = DashboardBottomNavItem.NOTICE
        }
    }

    LaunchedEffect(openMealsSignal) {
        if (openMealsSignal > 0) {
            showMealRequestView = false
            showProfileView = false
            showSettingsView = false
            requestedMealSubTab = MemberMealSubTab.DAILY
            currentNav = DashboardBottomNavItem.MEAL
        }
    }

    BackHandler {
        when {
            drawerState.isOpen -> {
                coroutineScope.launch { drawerState.close() }
            }
            showMealRequestView -> {
                showMealRequestView = false
            }
            showProfileView -> {
                showProfileView = false
            }
            showSettingsView -> {
                showSettingsView = false
            }
            currentNav != DashboardBottomNavItem.HOME -> {
                requestedMealSubTab = MemberMealSubTab.DAILY
                currentNav = DashboardBottomNavItem.HOME
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressTime = now
                    topNotification.showInfo(pressBackMsg)
                }
            }
        }
    }

    val bn = isBengali()
    val activeCycle = remember(mess, bn) {
        MessDateHelper.activeCycleRange(mess = mess, isBengali = bn)
    }
    val cycleMeals = remember(meals, activeCycle) {
        meals.filter { MessDateHelper.isDateInCycle(it.date, activeCycle) }
    }
    val cycleExpenses = remember(expenses, activeCycle) {
        expenses.filter { MessDateHelper.isDateInCycle(it.date, activeCycle) }
    }
    val cycleDeposits = remember(deposits, activeCycle) {
        deposits.filter { MessDateHelper.isDateInCycle(it.date, activeCycle) }
    }

    val totalMeals = cycleMeals.sumOf { it.totalMeals }
    val totalExpenses = cycleExpenses.sumOf { it.amount }
    val mealRate = if (totalMeals > 0.0) totalExpenses / totalMeals else 0.0

    val myUid = currentMember?.uid?.takeIf { it.isNotBlank() } ?: currentProfile?.uid ?: ""
    val myMeals = cycleMeals.filter { it.memberUid == myUid }.sumOf { it.totalMeals }
    val myDeposits = cycleDeposits.filter { !it.deleted && it.memberUid == myUid }.sumOf { it.amount }
    val myCarryForward = remember(cycleAdjustments, activeCycle, myUid) {
        cycleAdjustments
            .filter { it.cycleStartDate == activeCycle.startDate && it.memberUid == myUid }
            .sumOf { it.amount }
    }
    val myCost = myMeals * mealRate
    val myNet = myCarryForward + myDeposits - myCost

    val baseSlots = mess?.enabledMealSlots?.ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
        ?: listOf("BREAKFAST", "LUNCH", "DINNER")
    val enabledSlots = if (mess?.mealCountPerDay == 4 && "CUSTOM" !in baseSlots) {
        baseSlots + "CUSTOM"
    } else {
        baseSlots
    }
    val customMealName = mess?.customMealName.orEmpty()

    val unifiedDailyToggle: (MealSlot, Boolean, String) -> Unit = { slot, optedIn, date ->
        if (onToggleDailyMeal != null) {
            onToggleDailyMeal(slot, optedIn, date)
        } else {
            when (slot) {
                MealSlot.LUNCH -> onToggleTodayMeal(true, optedIn)
                MealSlot.DINNER -> onToggleTodayMeal(false, optedIn)
                MealSlot.BREAKFAST, MealSlot.CUSTOM -> Unit
            }
        }
    }

    val resolvedName = currentProfile?.fullName?.takeIf { it.isNotBlank() }
        ?: currentMember?.name?.takeIf { it.isNotBlank() }
        ?: langState.translateRole("MEMBER")
    val resolvedPhoto = currentProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: currentMember?.photoUrl
    val resolvedEmail = currentProfile?.email?.takeIf { it.isNotBlank() }
        ?: currentMember?.email
        ?: ""
    val resolvedPhone = currentProfile?.phone?.takeIf { it.isNotBlank() }
        ?: currentMember?.phone
        ?: ""
    val resolvedRole = currentMember?.role ?: currentProfile?.role ?: "MEMBER"
    val isSidebarSubPage = showProfileView || showSettingsView || showMealRequestView

    val myMealOffRequests = remember(mealOffRequests, myUid) {
        mealOffRequests.filter { it.memberUid == myUid }
    }
    val myPendingMealOffCount = remember(myMealOffRequests) {
        myMealOffRequests.count { it.status == "PENDING" }
    }
    val hasPendingLeaveRequest = remember(leaveRequests, myUid) {
        leaveRequests.any { it.memberUid == myUid && it.status == "PENDING" }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DashboardSideMenuSheet(
                messName = mess?.name ?: "SB-MessMate",
                userName = resolvedName,
                userRoleLabel = resolvedRole,
                userEmail = resolvedEmail,
                userPhone = resolvedPhone,
                photoUrl = resolvedPhoto,
                isAdmin = false,
                uid = myUid,
                onUpdateProfilePhoto = onUpdateProfilePhoto,
                onOpenProfile = {
                    showMealRequestView = false
                    showSettingsView = false
                    showProfileView = true
                },
                onOpenMembers = null,
                onOpenLedger = null,
                onOpenSettings = {
                    showMealRequestView = false
                    showProfileView = false
                    showSettingsView = true
                },
                onCloseDrawer = { coroutineScope.launch { drawerState.close() } },
                onOpenMealOffRequest = {
                    showProfileView = false
                    showSettingsView = false
                    showMealRequestView = true
                },
                pendingMealOffCount = myPendingMealOffCount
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
                    if (!isSidebarSubPage) {
                        DashboardTopBar(
                            messName = mess?.name ?: "SB-MessMate",
                            userName = resolvedName,
                            userRoleLabel = resolvedRole,
                            photoUrl = resolvedPhoto,
                            isAdmin = false,
                            onProfileClick = {
                                coroutineScope.launch { drawerState.open() }
                            }
                        )
                    }
                },
                bottomBar = {
                    DarkNeonLensBottomBar(
                        selectedItem = if (isSidebarSubPage) null else currentNav,
                        noticeCount = notices.size,
                        items = MEMBER_BOTTOM_NAV_ITEMS,
                        onSelectItem = { item ->
                            showMealRequestView = false
                            showProfileView = false
                            showSettingsView = false
                            requestedMealSubTab = MemberMealSubTab.DAILY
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
                    if (showMealRequestView) {
                        MemberSubPageHeader(
                            onBack = { showMealRequestView = false }
                        )

                        MemberMealRequestScreen(
                            enabledSlots = enabledSlots,
                            customMealName = customMealName,
                            myRequests = myMealOffRequests,
                            onSubmitMealRequest = { dayPlans, reason, onSuccess, onError ->
                                if (onSubmitMealRequest != null) {
                                    onSubmitMealRequest(dayPlans, reason, onSuccess, onError)
                                } else {
                                    val dates = dayPlans.map { it.date }.sorted()
                                    val start = dates.firstOrNull() ?: MessDateHelper.currentMessDateIso()
                                    val end = dates.lastOrNull() ?: start
                                    val slotsList = dayPlans.flatMap { p ->
                                        p.slots.entries.filter { it.value != 1 }.map { it.key }
                                    }.distinct().ifEmpty { enabledSlots }
                                    val isAll = slotsList.toSet() == enabledSlots.map { it.uppercase() }.toSet()
                                    onSubmitMealOffRequest(start, end, slotsList, isAll, reason, onSuccess, onError)
                                }
                            }
                        )
                    } else if (showProfileView) {
                        MemberSubPageHeader(
                            onBack = { showProfileView = false }
                        )

                        ProfileEditScreen(
                            mess = mess,
                            currentProfile = currentProfile,
                            userName = resolvedName,
                            userEmail = resolvedEmail,
                            userPhone = resolvedPhone,
                            photoUrl = resolvedPhoto,
                            isAdmin = false,
                            roleLabel = langState.translateRole(resolvedRole),
                            onUpdateProfilePhoto = onUpdateProfilePhoto,
                            onSaveProfileDetails = onUpdateProfileDetails,
                            onOpenMealOffRequest = {
                                showProfileView = false
                                showMealRequestView = true
                            },
                            mealOffRequestCount = myPendingMealOffCount
                        )
                    } else if (showSettingsView) {
                        MemberSubPageHeader(
                            onBack = { showSettingsView = false }
                        )

                        MemberSettingsTab(
                            mess = mess,
                            hasPendingLeaveRequest = hasPendingLeaveRequest,
                            onLeaveMess = {
                                leaveReasonInput = ""
                                showLeaveDialog = true
                            },
                            onSignOut = onSignOut
                        )
                    } else {
                        when (currentNav) {
                            DashboardBottomNavItem.MEAL -> MealsTab(
                                members = allMembers,
                                meals = meals,
                                onAddMeal = { _, _, _, _, _, _, _, _, onSuccess, _ -> onSuccess() },
                                onDeleteMeal = { _, _, onSuccess, _ -> onSuccess() },
                                isAdmin = false,
                                currentUid = myUid,
                                isMealSyncing = isMealSyncing,
                                enabledSlots = enabledSlots,
                                customMealName = customMealName,
                                activeCycle = activeCycle,
                                mess = mess,
                                initialMemberSubTab = requestedMealSubTab,
                                allowMemberSelfMeal = mess?.allowMemberSelfMeal ?: true,
                                ledgerContent = {
                                    LedgerTab(
                                        members = allMembers,
                                        meals = meals,
                                        expenses = expenses,
                                        deposits = deposits,
                                        openingFund = mess?.openingFundBalance ?: 0.0,
                                        currentUserId = myUid,
                                        currentUserName = resolvedName,
                                        messName = mess?.name ?: "SB-MessMate",
                                        isAdmin = false,
                                        mess = mess,
                                        cycleAdjustments = cycleAdjustments
                                    )
                                },
                                onToggleDailyMeal = unifiedDailyToggle,
                                mealOffRequests = mealOffRequests,
                                onSetSelfAllMealsOn = onSetSelfAllMealsOn
                            )

                            DashboardBottomNavItem.EXPENSE -> ExpensesTab(
                                expenses = expenses,
                                onAddExpense = { _, _, _, _, _, onSuccess, _ -> onSuccess() },
                                onDeleteExpense = { _, _, onSuccess, _ -> onSuccess() },
                                isAdmin = false,
                                activeCycle = activeCycle,
                                mess = mess
                            )

                            DashboardBottomNavItem.HOME -> LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("member_home_list"),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Top 4 Quick Actions for everyday member flows
                                item {
                                    HomeQuickActionsBar(
                                        containerTestTag = "member_home_quick_actions_row",
                                        items = listOf(
                                            HomeQuickActionItem(
                                                label = str("quick_todays_meal"),
                                                icon = Icons.Default.Restaurant,
                                                accentColor = EmeraldGlowLight,
                                                testTag = "member_quick_action_meal",
                                                onClick = {
                                                    requestedMealSubTab = MemberMealSubTab.DAILY
                                                    currentNav = DashboardBottomNavItem.MEAL
                                                }
                                            ),
                                            HomeQuickActionItem(
                                                label = str("meal_off_request"),
                                                icon = Icons.Default.EditCalendar,
                                                accentColor = AmberGlow,
                                                testTag = "member_quick_action_meal_request",
                                                onClick = { showMealRequestView = true }
                                            ),
                                            HomeQuickActionItem(
                                                label = str("nav_ledger"),
                                                icon = Icons.Default.Assessment,
                                                accentColor = CyanGlowLight,
                                                testTag = "member_quick_action_ledger",
                                                onClick = {
                                                    requestedMealSubTab = MemberMealSubTab.LEDGER
                                                    currentNav = DashboardBottomNavItem.MEAL
                                                }
                                            ),
                                            HomeQuickActionItem(
                                                label = str("nav_notice"),
                                                icon = Icons.Default.Notifications,
                                                accentColor = PurpleGlowLight,
                                                testTag = "member_quick_action_notice",
                                                onClick = { currentNav = DashboardBottomNavItem.NOTICE }
                                            )
                                        )
                                    )
                                }

                                // Personal Balance Overview
                                item {
                                    GlassCard(
                                        borderColor = if (myNet >= 0) EmeraldGlow.copy(alpha = 0.6f) else RoseGlow.copy(alpha = 0.6f),
                                        backgroundColor = Slate850,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = str("balance"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (myNet >= 0) EmeraldGlowLight else RoseGlow,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = activeCycle.label,
                                                    color = CyanGlowLight,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (myNet >= 0) str("advance") else str("due"),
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
                                                Text(str("my_meals"), color = TextSecondary, fontSize = 13.sp)
                                                Text("$myMeals", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(str("current_meal_rate"), color = TextSecondary, fontSize = 13.sp)
                                                Text("৳${"%.2f".format(mealRate)}", color = CyanGlowLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(str("meal_cost"), color = TextSecondary, fontSize = 13.sp)
                                                Text("৳${"%.2f".format(myCost)}", color = RoseGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(str("deposits_title"), color = TextSecondary, fontSize = 13.sp)
                                                Text("৳${"%.2f".format(myDeposits)}", color = EmeraldGlowLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            }
                                            if (myCarryForward != 0.0) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(str("carried_forward"), color = TextSecondary, fontSize = 13.sp)
                                                    val sign = if (myCarryForward >= 0) "+" else "-"
                                                    Text(
                                                        "$sign৳${"%.2f".format(kotlin.math.abs(myCarryForward))}",
                                                        color = if (myCarryForward >= 0) EmeraldGlowLight else RoseGlow,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = Slate700.copy(alpha = 0.7f))
                                            val toReceiveAmount = if (myNet > 0.005) myNet else 0.0
                                            val dueAmount = if (myNet < -0.005) -myNet else 0.0
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(IntrinsicSize.Max),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (toReceiveAmount > 0.0) EmeraldGlow.copy(alpha = 0.12f) else Slate900.copy(alpha = 0.7f),
                                                    border = BorderStroke(
                                                        0.8.dp,
                                                        if (toReceiveAmount > 0.0) EmeraldGlow.copy(alpha = 0.45f) else Slate700.copy(alpha = 0.6f)
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .testTag("member_balance_to_receive_card")
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = str("to_receive"),
                                                            color = if (toReceiveAmount > 0.0) EmeraldGlowLight else TextSecondary,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "৳${"%.2f".format(toReceiveAmount)}",
                                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                                            color = if (toReceiveAmount > 0.0) EmeraldGlowLight else TextSecondary,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.testTag("member_balance_to_receive_amount")
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (dueAmount > 0.0) RoseGlow.copy(alpha = 0.12f) else Slate900.copy(alpha = 0.7f),
                                                    border = BorderStroke(
                                                        0.8.dp,
                                                        if (dueAmount > 0.0) RoseGlow.copy(alpha = 0.45f) else Slate700.copy(alpha = 0.6f)
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .testTag("member_balance_due_card")
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = str("due"),
                                                            color = if (dueAmount > 0.0) RoseGlow else TextSecondary,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "৳${"%.2f".format(dueAmount)}",
                                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                                            color = if (dueAmount > 0.0) RoseGlow else TextSecondary,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.testTag("member_balance_due_amount")
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Bazar Duty Roster (Today & Tomorrow)
                                item {
                                    BazarDutyOverviewCard(
                                        bazarRoster = bazarRoster,
                                        isAdmin = false,
                                        currentUid = myUid,
                                        onToggleDone = if (onToggleBazarDone != null) {
                                            { dutyId, completed ->
                                                onToggleBazarDone(dutyId, completed) { err ->
                                                    topNotification.showError(err)
                                                }
                                            }
                                        } else null
                                    )
                                }

                                // Quick Jump Card to Member's Monthly Meal History
                                item {
                                    GlassCard(
                                        borderColor = Slate700.copy(alpha = 0.65f),
                                        backgroundColor = Slate850,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                requestedMealSubTab = MemberMealSubTab.HISTORY
                                                currentNav = DashboardBottomNavItem.MEAL
                                            }
                                            .testTag("member_home_meal_history_card")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = CyanGlow.copy(alpha = 0.14f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Timeline,
                                                        contentDescription = str("my_meal_history_title"),
                                                        tint = CyanGlowLight,
                                                        modifier = Modifier
                                                            .padding(9.dp)
                                                            .size(20.dp)
                                                    )
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = str("my_meal_history_title"),
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${activeCycle.label} • $myMeals ${str("nav_meal")}",
                                                        color = TextSecondary,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = TextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                // Mess Summary
                                item {
                                    Text(
                                        text = str("mess_summary"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                }

                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        StatCard(
                                            title = str("current_meal_rate"),
                                            value = "৳${"%.2f".format(mealRate)}",
                                            icon = Icons.Default.Calculate,
                                            accentColor = CyanGlow,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            onClick = {
                                                requestedMealSubTab = MemberMealSubTab.LEDGER
                                                currentNav = DashboardBottomNavItem.MEAL
                                            }
                                        )
                                        StatCard(
                                            title = str("total_meals"),
                                            value = "$totalMeals",
                                            icon = Icons.Default.Restaurant,
                                            accentColor = EmeraldGlow,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            onClick = {
                                                requestedMealSubTab = MemberMealSubTab.DAILY
                                                currentNav = DashboardBottomNavItem.MEAL
                                            }
                                        )
                                    }
                                }

                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        StatCard(
                                            title = str("expenses_title"),
                                            value = "৳${"%.2f".format(totalExpenses)}",
                                            icon = Icons.Default.ShoppingCart,
                                            accentColor = AmberGlow,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            onClick = { currentNav = DashboardBottomNavItem.EXPENSE }
                                        )
                                        StatCard(
                                            title = str("tab_members"),
                                            value = "${allMembers.count { it.status == "ACTIVE" }}",
                                            icon = Icons.Default.People,
                                            accentColor = PurpleGlow,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            onClick = { currentNav = DashboardBottomNavItem.MEMBERS }
                                        )
                                    }
                                }
                            }

                            DashboardBottomNavItem.MEMBERS -> LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("member_directory_list"),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(allMembers.filter { it.status == "ACTIVE" }, key = { it.uid }) { m ->
                                    GlassCard(
                                        borderColor = Slate700,
                                        backgroundColor = Slate850,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { directoryDetailTarget = m }
                                            .testTag("member_directory_card_${m.uid}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                MemberPhotoAvatar(
                                                    name = m.name,
                                                    photoUrl = m.photoUrl,
                                                    sizeDp = 38
                                                )
                                                Column {
                                                    Text(
                                                        text = m.name,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val subLine = buildString {
                                                        append(langState.translateRole(m.role))
                                                        if (m.phone.isNotBlank()) {
                                                            append(" • ")
                                                            append(m.phone)
                                                        }
                                                    }
                                                    Text(
                                                        text = subLine,
                                                        color = CyanGlowLight,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = EmeraldGlow.copy(alpha = 0.2f)
                                                ) {
                                                    Text(
                                                        langState.translateStatus("ACTIVE"),
                                                        color = EmeraldGlowLight,
                                                        fontSize = 11.sp,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = str("view_profile_photo"),
                                                    tint = CyanGlowLight,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            DashboardBottomNavItem.NOTICE -> NoticesTab(
                                notices = notices,
                                onPublishNotice = { _, _, _, _, onSuccess, _ -> onSuccess() },
                                isAdmin = false
                            )

                            DashboardBottomNavItem.DEPOSIT,
                            DashboardBottomNavItem.LEDGER -> Unit
                        }
                    }
                }
            }
        }
    }

    directoryDetailTarget?.let { member ->
        MemberDetailDialog(
            member = member,
            onDismiss = { directoryDetailTarget = null }
        )
    }

    if (showLeaveDialog) {
        val sentMsg = str("leave_request_sent")
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLeaveDialog = false },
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
                Text(
                    text = str("leave_mess"),
                    style = MaterialTheme.typography.titleMedium,
                    color = RoseGlow,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${str("leave_request_confirm")} ৳${"%.2f".format(myNet)}",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = leaveReasonInput,
                    onValueChange = { leaveReasonInput = it.take(300) },
                    label = { Text(str("reason_optional")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leave_request_reason_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    TextButton(onClick = { showLeaveDialog = false }) {
                        Text(str("cancel"), color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            onSubmitLeaveRequest(
                                leaveReasonInput.trim().ifBlank { null },
                                myNet,
                                {
                                    showLeaveDialog = false
                                    leaveReasonInput = ""
                                    topNotification.showSuccess(sentMsg)
                                },
                                { err ->
                                    showLeaveDialog = false
                                    topNotification.showError(err)
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoseGlow, contentColor = Color.White),
                        modifier = Modifier.testTag("confirm_leave_request_button")
                    ) {
                        Text(str("send_request"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberSubPageHeader(
    onBack: () -> Unit
) {
    Surface(
        color = Slate900,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(10.dp),
                    color = Slate850,
                    border = BorderStroke(0.65.dp, Slate700.copy(alpha = 0.6f)),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = str("home"),
                            tint = CyanGlowLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = str("home"),
                            color = CyanGlowLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            HorizontalDivider(color = Slate700.copy(alpha = 0.35f), thickness = 0.6.dp)
        }
    }
}
