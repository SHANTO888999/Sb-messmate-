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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.TrendingUp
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.*
import com.example.ui.components.BazarDutyOverviewCard
import com.example.ui.components.BazarManageSheet
import com.example.ui.components.DarkNeonLensBottomBar
import com.example.ui.components.DashboardBottomNavItem
import com.example.ui.components.DashboardSideMenuSheet
import com.example.ui.components.DashboardTopBar
import com.example.ui.components.GlassCard
import com.example.ui.components.HomeQuickActionItem
import com.example.ui.components.HomeQuickActionsBar
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.StatCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardTab
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.MessBillingCycle
import com.example.util.MessDateHelper
import com.example.util.NoticeNotificationHelper
import com.example.util.isBengali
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
    onUpdateProfileDetails: (
        fullName: String,
        phone: String,
        messName: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, onSuccess, _ -> onSuccess() },
    onUpdateMealSystem: (
        mealCountPerDay: Int,
        enabledMealSlots: List<String>,
        customMealName: String,
        cycleStartDate: String,
        cycleEndDate: String,
        allowMemberSelfMeal: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, _, _, _, onSuccess, _ -> onSuccess() },
    onAssignMemberRole: (
        targetUid: String,
        newRole: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    onTransferOwnership: (
        targetUid: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, onSuccess, _ -> onSuccess() },
    onAddMeal: (memberUid: String, memberName: String, date: String, b: Double, l: Double, d: Double, s: Double, reason: String?, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _, _, _, _, _, onSuccess, _ -> onSuccess() },
    onDeleteMeal: (mealId: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    onAddExpense: (amount: Double, category: String, desc: String, date: String, reason: String?, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _, _, onSuccess, _ -> onSuccess() },
    onDeleteExpense: (expenseId: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    onAddDeposit: (memberUid: String, memberName: String, amount: Double, date: String, desc: String, ref: String?, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _, _, _, onSuccess, _ -> onSuccess() },
    onSoftDeleteDeposit: (depositId: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, onSuccess, _ -> onSuccess() },
    onPublishNotice: (title: String, content: String, isPinned: Boolean, notifyAdmin: Boolean, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, _, _, onSuccess, _ -> onSuccess() },
    onApproveMember: (memberUid: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, onSuccess, _ -> onSuccess() },
    onRejectMember: (memberUid: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    onSuspendMember: (memberUid: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    onReactivateMember: (memberUid: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, onSuccess, _ -> onSuccess() },
    onRemoveMember: (memberUid: String, reason: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, _, onSuccess, _ -> onSuccess() },
    onRegenerateKey: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { onSuccess, _ -> onSuccess() },
    onToggleKey: (Boolean, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit = { _, onSuccess, _ -> onSuccess() },
    onCreateBackup: ((BackupRecord) -> Unit) -> Unit = {},
    isMealSyncing: Boolean = false,
    onToggleTodayMeal: (isLunch: Boolean, optedIn: Boolean) -> Unit = { _, _ -> },
    onToggleDailyMeal: ((slot: MealSlot, optedIn: Boolean, date: String) -> Unit)? = null,
    onSetAllMembersMeals: ((
        date: String,
        activeSlots: List<String>,
        turnOn: Boolean,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onSetSelfAllMealsOn: ((
        date: String,
        activeSlots: List<String>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    openNoticesSignal: Int = 0,
    mealOffRequests: List<MealOffRequest> = emptyList(),
    onReviewMealOffRequest: (
        requestId: String,
        approved: Boolean,
        rejectionReason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, onSuccess, _ -> onSuccess() },
    leaveRequests: List<LeaveRequest> = emptyList(),
    onReviewLeaveRequest: (
        requestId: String,
        approved: Boolean,
        rejectionReason: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, onSuccess, _ -> onSuccess() },
    openMealsSignal: Int = 0,
    bazarRoster: List<BazarDuty> = emptyList(),
    cycleAdjustments: List<CycleAdjustment> = emptyList(),
    onUpdateExtendedSettings: ((
        mealCountPerDay: Int,
        enabledMealSlots: List<String>,
        customMealName: String,
        cycleStartDate: String,
        cycleEndDate: String,
        allowMemberSelfMeal: Boolean,
        lowFundAlertEnabled: Boolean,
        lowFundThreshold: Double,
        mealCutoffEnabled: Boolean,
        breakfastCutoffHour: Int,
        lunchCutoffHour: Int,
        dinnerCutoffHour: Int,
        customCutoffHour: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onAddManualMember: ((
        name: String,
        phone: String,
        address: String,
        idDocType: String,
        idDocNumber: String,
        photoUrl: String?,
        openingDeposit: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onUpdateManualMember: ((
        memberUid: String,
        name: String,
        phone: String,
        address: String,
        idDocType: String,
        idDocNumber: String,
        photoUrl: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onSaveBazarDuty: ((
        date: String,
        memberUid: String,
        note: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onAutoAssignBazar: ((
        startDate: String,
        days: Int,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onToggleBazarDone: ((
        dutyId: String,
        completed: Boolean,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onDeleteBazarDuty: ((
        dutyId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onCloseCycle: ((
        nextStartDate: String,
        nextEndDate: String,
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onSignOut: () -> Unit
) {
    // Default landing tab is HOME (Overview) centered in the 5-item Dark Neon Lens bar
    var currentTab by rememberSaveable { mutableStateOf(DashboardTab.OVERVIEW) }
    var membersInitialSection by remember { mutableStateOf(MembersSection.ACTIVE) }
    var requestsInitialTab by remember { mutableStateOf(AdminRequestTab.MEMBER) }
    var showBazarManageSheet by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val topNotification = LocalTopNotification.current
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
            currentTab = DashboardTab.NOTICES
        }
    }

    LaunchedEffect(openMealsSignal) {
        if (openMealsSignal > 0) {
            currentTab = DashboardTab.MEALS
        }
    }

    val selectedBottomNav = when (currentTab) {
        DashboardTab.DEPOSITS -> DashboardBottomNavItem.DEPOSIT
        DashboardTab.EXPENSES -> DashboardBottomNavItem.EXPENSE
        DashboardTab.OVERVIEW -> DashboardBottomNavItem.HOME
        DashboardTab.MEALS -> DashboardBottomNavItem.MEAL
        DashboardTab.NOTICES -> DashboardBottomNavItem.NOTICE
        else -> null
    }

    // Hierarchical Back navigation: Drawer -> Any non-Home Tab -> Double-back-to-exit
    BackHandler {
        when {
            drawerState.isOpen -> {
                coroutineScope.launch { drawerState.close() }
            }
            currentTab != DashboardTab.OVERVIEW -> {
                currentTab = DashboardTab.OVERVIEW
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

    val adminUid = currentProfile?.uid?.takeIf { it.isNotBlank() } ?: mess?.ownerUid ?: ""
    val adminMember = members.firstOrNull { it.uid == adminUid }
        ?: members.firstOrNull { it.role == "ADMIN" && (mess?.ownerUid.isNullOrBlank() || it.uid == mess?.ownerUid) }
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

    val baseSlots = mess?.enabledMealSlots?.ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
        ?: listOf("BREAKFAST", "LUNCH", "DINNER")
    val enabledSlots = if (mess?.mealCountPerDay == 4 && "CUSTOM" !in baseSlots) {
        baseSlots + "CUSTOM"
    } else {
        baseSlots
    }
    val customMealName = mess?.customMealName.orEmpty()
    val bn = isBengali()
    val activeCycle = remember(mess, bn) {
        MessDateHelper.activeCycleRange(mess = mess, isBengali = bn)
    }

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

    val pendingMealReqCount = mealOffRequests.count { it.status == "PENDING" }
    val pendingLeaveReqCount = leaveRequests.count { it.status == "PENDING" }
    val pendingTotalRequests = summary.pendingJoinRequests + pendingMealReqCount + pendingLeaveReqCount

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DashboardSideMenuSheet(
                messName = mess?.name ?: "SB-MessMate",
                userName = resolvedName,
                userRoleLabel = "ADMIN",
                userEmail = resolvedEmail,
                userPhone = resolvedPhone,
                photoUrl = resolvedPhoto,
                isAdmin = true,
                uid = adminUid,
                pendingJoinRequests = summary.pendingJoinRequests,
                onUpdateProfilePhoto = onUpdateProfilePhoto,
                onOpenProfile = { currentTab = DashboardTab.PROFILE },
                onOpenMembers = {
                    membersInitialSection = if (summary.pendingJoinRequests > 0) MembersSection.REQUESTS else MembersSection.ACTIVE
                    currentTab = DashboardTab.MEMBERS
                },
                onOpenLedger = { currentTab = DashboardTab.LEDGER },
                onOpenMealSystem = { currentTab = DashboardTab.MEAL_SYSTEM },
                onOpenRequests = {
                    requestsInitialTab = when {
                        summary.pendingJoinRequests > 0 -> AdminRequestTab.MEMBER
                        pendingMealReqCount > 0 -> AdminRequestTab.MEAL
                        pendingLeaveReqCount > 0 -> AdminRequestTab.LEAVE
                        else -> AdminRequestTab.MEMBER
                    }
                    currentTab = DashboardTab.REQUESTS
                },
                pendingTotalRequests = pendingTotalRequests,
                onOpenSettings = { currentTab = DashboardTab.SETTINGS },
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
                    // Hide profile top bar on sidebar sub-pages cleanly
                    if (selectedBottomNav != null) {
                        DashboardTopBar(
                            messName = mess?.name ?: "SB-MessMate",
                            userName = resolvedName,
                            userRoleLabel = "ADMIN",
                            photoUrl = resolvedPhoto,
                            isAdmin = true,
                            pendingRequestsCount = pendingTotalRequests,
                            onProfileClick = {
                                coroutineScope.launch { drawerState.open() }
                            }
                        )
                    }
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
                                DashboardBottomNavItem.LEDGER -> DashboardTab.LEDGER
                                DashboardBottomNavItem.MEMBERS -> DashboardTab.MEMBERS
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
                    // Sub-page contextual back bar (Home button only, no page title)
                    if (selectedBottomNav == null) {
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
                                        onClick = { currentTab = DashboardTab.OVERVIEW },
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

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            DashboardTab.OVERVIEW -> OverviewTabContent(
                                summary = summary,
                                mess = mess,
                                activeCycle = activeCycle,
                                currentUid = adminUid,
                                bazarRoster = bazarRoster,
                                pendingMealOffRequests = pendingMealReqCount,
                                pendingLeaveRequests = pendingLeaveReqCount,
                                onToggleBazarDone = { dutyId, completed ->
                                    onToggleBazarDone?.invoke(dutyId, completed) { err ->
                                        topNotification.showError(err)
                                    }
                                },
                                onOpenBazarManage = { showBazarManageSheet = true },
                                onNavigateToMembers = {
                                    membersInitialSection = MembersSection.ACTIVE
                                    currentTab = DashboardTab.MEMBERS
                                },
                                onNavigateToRequests = { tab ->
                                    requestsInitialTab = tab
                                    currentTab = DashboardTab.REQUESTS
                                },
                                onNavigateToMeals = { currentTab = DashboardTab.MEALS },
                                onNavigateToExpenses = { currentTab = DashboardTab.EXPENSES },
                                onNavigateToDeposits = { currentTab = DashboardTab.DEPOSITS },
                                onNavigateToNotices = { currentTab = DashboardTab.NOTICES },
                                onNavigateToLedger = { currentTab = DashboardTab.LEDGER },
                                onNavigateToMessManagement = { currentTab = DashboardTab.MEAL_SYSTEM },
                                auditLogs = auditLogs
                            )
                            DashboardTab.MEALS -> MealsTab(
                                members = members,
                                meals = meals,
                                onAddMeal = onAddMeal,
                                onDeleteMeal = onDeleteMeal,
                                isAdmin = true,
                                currentUid = adminUid,
                                isMealSyncing = isMealSyncing,
                                enabledSlots = enabledSlots,
                                customMealName = customMealName,
                                activeCycle = activeCycle,
                                mess = mess,
                                onToggleDailyMeal = unifiedDailyToggle,
                                mealOffRequests = mealOffRequests,
                                onReviewMealOffRequest = onReviewMealOffRequest,
                                onSetAllMembersMeals = onSetAllMembersMeals,
                                onSetSelfAllMealsOn = onSetSelfAllMealsOn
                            )
                            DashboardTab.EXPENSES -> ExpensesTab(
                                expenses = expenses,
                                onAddExpense = onAddExpense,
                                onDeleteExpense = onDeleteExpense,
                                isAdmin = true,
                                activeCycle = activeCycle,
                                mess = mess
                            )
                            DashboardTab.DEPOSITS -> DepositsTab(
                                deposits = deposits,
                                members = members,
                                onAddDeposit = onAddDeposit,
                                onSoftDeleteDeposit = onSoftDeleteDeposit,
                                isAdmin = true,
                                activeCycle = activeCycle
                            )
                            DashboardTab.LEDGER -> LedgerTab(
                                members = members,
                                meals = meals,
                                expenses = expenses,
                                deposits = deposits,
                                openingFund = mess?.openingFundBalance ?: 0.0,
                                currentUserId = adminUid,
                                currentUserName = resolvedName,
                                messName = mess?.name ?: "SB-MessMate",
                                isAdmin = true,
                                mess = mess,
                                cycleAdjustments = cycleAdjustments
                            )
                            DashboardTab.MEAL_SYSTEM -> MealSystemScreen(
                                mess = mess,
                                onSaveMealSystem = onUpdateMealSystem,
                                onSaveExtendedSettings = onUpdateExtendedSettings,
                                summary = summary,
                                members = members,
                                meals = meals,
                                deposits = deposits,
                                cycleAdjustments = cycleAdjustments,
                                onCloseCycle = onCloseCycle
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
                                initialSection = membersInitialSection,
                                onAddManualMember = onAddManualMember,
                                onUpdateManualMember = onUpdateManualMember
                            )
                            DashboardTab.NOTICES -> NoticesTab(
                                notices = notices,
                                onPublishNotice = onPublishNotice,
                                isAdmin = true
                            )
                            DashboardTab.PROFILE -> AdminProfileScreen(
                                mess = mess,
                                currentProfile = currentProfile,
                                adminName = resolvedName,
                                adminEmail = resolvedEmail,
                                adminPhone = resolvedPhone,
                                photoUrl = resolvedPhoto,
                                onUpdateProfilePhoto = onUpdateProfilePhoto,
                                onSaveProfileDetails = onUpdateProfileDetails
                            )
                            DashboardTab.REQUESTS, DashboardTab.APPROVALS -> AdminRequestsScreen(
                                members = members,
                                mealRequests = mealOffRequests,
                                leaveRequests = leaveRequests,
                                enabledSlots = enabledSlots,
                                customMealName = customMealName,
                                initialTab = requestsInitialTab,
                                onApproveMember = onApproveMember,
                                onRejectMember = onRejectMember,
                                onReviewMealRequest = onReviewMealOffRequest,
                                onReviewLeaveRequest = onReviewLeaveRequest
                            )
                            DashboardTab.ROLES, DashboardTab.SETTINGS -> SettingsAndBackupTab(
                                mess = mess,
                                members = members,
                                currentUid = adminUid,
                                onRegenerateKey = onRegenerateKey,
                                onToggleKey = onToggleKey,
                                onAssignMemberRole = onAssignMemberRole,
                                onTransferOwnership = onTransferOwnership,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBazarManageSheet) {
        BazarManageSheet(
            members = members,
            bazarRoster = bazarRoster,
            onDismiss = { showBazarManageSheet = false },
            onSaveDuty = { date, memberUid, note, onSuccess, onError ->
                onSaveBazarDuty?.invoke(date, memberUid, note, onSuccess, onError) ?: onSuccess()
            },
            onAutoAssign7Days = { startDate, days, onSuccess, onError ->
                onAutoAssignBazar?.invoke(startDate, days, onSuccess, onError) ?: onSuccess(0)
            },
            onDeleteDuty = { dutyId, onSuccess, onError ->
                onDeleteBazarDuty?.invoke(dutyId, onSuccess, onError) ?: onSuccess()
            }
        )
    }
}

@Composable
private fun OverviewTabContent(
    summary: FinancialSummary,
    mess: Mess?,
    activeCycle: MessBillingCycle,
    currentUid: String = "",
    bazarRoster: List<BazarDuty> = emptyList(),
    pendingMealOffRequests: Int = 0,
    pendingLeaveRequests: Int = 0,
    onToggleBazarDone: (dutyId: String, completed: Boolean) -> Unit = { _, _ -> },
    onOpenBazarManage: () -> Unit = {},
    onNavigateToMembers: () -> Unit,
    onNavigateToRequests: (AdminRequestTab) -> Unit,
    onNavigateToMeals: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToDeposits: () -> Unit,
    onNavigateToNotices: () -> Unit,
    onNavigateToLedger: () -> Unit,
    onNavigateToMessManagement: () -> Unit,
    auditLogs: List<AuditLog>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Mess Cycle indicator chip (tap to open Mess Management)
        item {
            Surface(
                onClick = onNavigateToMessManagement,
                shape = RoundedCornerShape(12.dp),
                color = Slate850,
                border = BorderStroke(0.65.dp, Slate700.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = str("cycle_active_period"),
                            tint = CyanGlowLight,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${str("cycle_active_period")}: ${activeCycle.label}",
                            color = CyanGlowLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = str("meal_system_title"),
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Top 4 Quick Actions for everyday mess operations
        item {
            HomeQuickActionsBar(
                containerTestTag = "admin_home_quick_actions_row",
                items = listOf(
                    HomeQuickActionItem(
                        label = str("nav_deposit"),
                        icon = Icons.Default.Savings,
                        accentColor = EmeraldGlowLight,
                        testTag = "admin_quick_action_deposit",
                        onClick = onNavigateToDeposits
                    ),
                    HomeQuickActionItem(
                        label = str("nav_expense"),
                        icon = Icons.Default.ShoppingBag,
                        accentColor = AmberGlow,
                        testTag = "admin_quick_action_expense",
                        onClick = onNavigateToExpenses
                    ),
                    HomeQuickActionItem(
                        label = str("quick_todays_meal"),
                        icon = Icons.Default.Restaurant,
                        accentColor = CyanGlowLight,
                        testTag = "admin_quick_action_meal",
                        onClick = onNavigateToMeals
                    ),
                    HomeQuickActionItem(
                        label = str("nav_notice"),
                        icon = Icons.Default.Notifications,
                        accentColor = PurpleGlowLight,
                        testTag = "admin_quick_action_notice",
                        onClick = onNavigateToNotices
                    )
                )
            )
        }

        // Pending Join Request Alert Banner (if any)
        if (summary.pendingJoinRequests > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberGlow.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, AmberGlow.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToRequests(AdminRequestTab.MEMBER) }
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
                            Text(
                                text = "${summary.pendingJoinRequests} ${str("join_requests_banner")}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = AmberGlow)
                    }
                }
            }
        }

        // Pending Meal Request Alert Banner (if any)
        if (pendingMealOffRequests > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CyanGlow.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, CyanGlow.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToRequests(AdminRequestTab.MEAL) }
                        .testTag("admin_pending_meal_off_banner")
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
                            Icon(Icons.Default.EditCalendar, contentDescription = null, tint = CyanGlowLight)
                            Text(
                                text = "$pendingMealOffRequests ${str("pending_meal_off_banner")}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = CyanGlowLight)
                    }
                }
            }
        }

        // Pending Leave Request Alert Banner (if any)
        if (pendingLeaveRequests > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoseGlow.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, RoseGlow.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToRequests(AdminRequestTab.LEAVE) }
                        .testTag("admin_pending_leave_banner")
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
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = RoseGlow)
                            Text(
                                text = "$pendingLeaveRequests ${str("pending_leave_banner")}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = RoseGlow)
                    }
                }
            }
        }

        // Low Fund Alert Banner (if enabled & below threshold)
        if (mess?.lowFundAlertEnabled == true && summary.fundBalance < mess.lowFundThreshold) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoseGlow.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, RoseGlow.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToLedger() }
                        .testTag("admin_low_fund_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = str("low_fund_warning_banner"), tint = RoseGlow)
                            Text(
                                text = "${str("low_fund_warning_banner")} • ৳${"%.0f".format(summary.fundBalance)}",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = RoseGlow)
                    }
                }
            }
        }

        // Bazar Duty Roster (Today & Tomorrow)
        item {
            BazarDutyOverviewCard(
                bazarRoster = bazarRoster,
                isAdmin = true,
                currentUid = currentUid,
                onToggleDone = onToggleBazarDone,
                onOpenManage = onOpenBazarManage
            )
        }

        // 8 Overview Cards Grid (no top Overview title)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = str("total_active_members"),
                        value = "${summary.totalActiveMembers}/${mess?.memberLimit ?: 20}",
                        icon = Icons.Default.People,
                        accentColor = CyanGlow,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToMembers
                    )
                    StatCard(
                        title = str("current_meal_rate"),
                        value = "৳${"%.2f".format(summary.mealRate)}",
                        icon = Icons.Default.Calculate,
                        accentColor = CyanGlowLight,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToLedger
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = str("todays_meals"),
                        value = "${summary.totalMeals}",
                        icon = Icons.Default.Restaurant,
                        accentColor = EmeraldGlow,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToMeals
                    )
                    StatCard(
                        title = str("todays_expenses"),
                        value = "৳${"%.2f".format(summary.totalExpenses)}",
                        icon = Icons.Default.ShoppingBag,
                        accentColor = AmberGlow,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToExpenses
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = str("total_deposits"),
                        value = "৳${"%.2f".format(summary.totalDeposits)}",
                        icon = Icons.Default.Savings,
                        accentColor = EmeraldGlowLight,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToDeposits
                    )
                    StatCard(
                        title = str("fund_balance"),
                        value = "৳${"%.2f".format(summary.fundBalance)}",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = if (summary.fundBalance >= 0) EmeraldGlow else RoseGlow,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToLedger
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = str("advance"),
                        value = "৳${"%.2f".format(summary.totalAdvance)}",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = EmeraldGlow,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToLedger
                    )
                    StatCard(
                        title = str("outstanding_balances"),
                        value = "৳${"%.2f".format(summary.totalOutstanding)}",
                        icon = Icons.Default.PriorityHigh,
                        accentColor = RoseGlow,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = onNavigateToLedger
                    )
                }
            }
        }

        // Dedicated Chicken & Egg Split
        item {
            GlassCard(
                borderColor = Slate700.copy(alpha = 0.45f),
                backgroundColor = Slate850,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = str("protein_breakdown"),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGlow,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(str("chicken"), color = TextSecondary, fontSize = 13.sp)
                        Text("৳${"%.2f".format(summary.chickenExpenses)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(str("eggs"), color = TextSecondary, fontSize = 13.sp)
                        Text("৳${"%.2f".format(summary.eggExpenses)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Recent Activity Section
        item {
            Text(
                text = str("recent_activity"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        items(auditLogs.take(5), key = { it.id }) { log ->
            val bn = isBengali()
            val formattedTitle = remember(log.action, bn) {
                formatActivityActionTitle(log.action, bn)
            }
            val formattedDetail = remember(log.newValues) {
                formatActivityDetail(log.newValues)
            }
            GlassCard(
                borderColor = Slate700.copy(alpha = 0.6f),
                backgroundColor = Slate850,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = formattedTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CyanGlowLight
                        )
                        if (!formattedDetail.isNullOrBlank()) {
                            Text(
                                text = formattedDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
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

private fun formatActivityActionTitle(action: String, isBn: Boolean): String {
    return when (action.uppercase()) {
        "ADD_MEAL", "UPDATE_MEAL", "TOGGLE_DAILY_MEAL" -> if (isBn) "মিল আপডেট" else "Meal Updated"
        "DELETE_MEAL" -> if (isBn) "মিল মুছে ফেলা হয়েছে" else "Meal Removed"
        "ADD_EXPENSE", "UPDATE_EXPENSE" -> if (isBn) "বাজার খরচ যুক্ত" else "Expense Recorded"
        "DELETE_EXPENSE" -> if (isBn) "খরচ মুছে ফেলা হয়েছে" else "Expense Removed"
        "ADD_DEPOSIT", "UPDATE_DEPOSIT" -> if (isBn) "জমা যুক্ত হয়েছে" else "Deposit Recorded"
        "SOFT_DELETE_DEPOSIT" -> if (isBn) "জমা বাতিল" else "Deposit Removed"
        "PUBLISH_NOTICE" -> if (isBn) "নোটিশ প্রকাশিত" else "Notice Published"
        "JOIN_REQUEST" -> if (isBn) "যোগদানের অনুরোধ" else "Join Request"
        "MEMBER_ACTIVE" -> if (isBn) "সদস্য অনুমোদিত" else "Member Approved"
        "MEMBER_SUSPENDED" -> if (isBn) "সদস্য স্থগিত" else "Member Suspended"
        "MEMBER_REJECTED" -> if (isBn) "অনুরোধ বাতিল" else "Request Declined"
        "MEMBER_LEFT", "MEMBER_REMOVED" -> if (isBn) "সদস্য বিদায়" else "Member Removed"
        "ASSIGN_ROLE" -> if (isBn) "পদবি পরিবর্তন" else "Role Updated"
        "TRANSFER_ADMIN_OWNERSHIP" -> if (isBn) "অ্যাডমিন হস্তান্তর" else "Admin Transferred"
        "UPDATE_MESS_MANAGEMENT" -> if (isBn) "মেস সেটিংস আপডেট" else "Settings Updated"
        "SUBMIT_MEAL_OFF_REQUEST" -> if (isBn) "মিল অনুরোধ" else "Meal Request"
        "APPROVE_MEAL_OFF" -> if (isBn) "মিল অনুরোধ অনুমোদিত" else "Meal Request Approved"
        "REJECT_MEAL_OFF" -> if (isBn) "মিল অনুরোধ বাতিল" else "Meal Request Declined"
        "SUBMIT_LEAVE_REQUEST" -> if (isBn) "বিদায় অনুরোধ" else "Leave Request"
        "APPROVE_LEAVE_REQUEST" -> if (isBn) "বিদায় অনুমোদিত" else "Leave Approved"
        "REJECT_LEAVE_REQUEST" -> if (isBn) "বিদায় অনুরোধ বাতিল" else "Leave Declined"
        "REGENERATE_SECRET_KEY", "ENABLE_SECRET_KEY", "DISABLE_SECRET_KEY" -> if (isBn) "মেস কি আপডেট" else "Mess Key Updated"
        "CREATE_MESS" -> if (isBn) "মেস তৈরি" else "Mess Created"
        "ADD_MANUAL_MEMBER" -> if (isBn) "অফলাইন সদস্য যোগ" else "Member Added"
        "UPDATE_MANUAL_MEMBER" -> if (isBn) "সদস্যের তথ্য আপডেট" else "Member Updated"
        "ASSIGN_BAZAR" -> if (isBn) "বাজারের পালা নির্ধারণ" else "Bazar Duty Assigned"
        "AUTO_ASSIGN_BAZAR" -> if (isBn) "৭ দিনের বাজার পালা" else "7-Day Bazar Roster"
        "CLOSE_CYCLE" -> if (isBn) "মাস ক্লোজ ও ব্যালেন্স ট্রান্সফার" else "Month Closed"
        else -> action.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
    }
}

private fun formatActivityDetail(raw: String?): String? {
    val clean = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (clean.contains("SecretKey:", ignoreCase = true) || clean.startsWith("New Key:")) {
        return null
    }
    return clean
        .removePrefix("Name: ")
        .removePrefix("Member: ")
        .removePrefix("Title: ")
}
