package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionCache
import com.example.data.model.*
import com.example.data.repository.MessRepository
import com.example.util.MessDateHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppScreen {
    SESSION_RESTORE,
    LANDING,
    ONBOARDING,
    JOIN_MESS,
    LOGIN_EXISTING,
    ADMIN_DASHBOARD,
    MEMBER_DASHBOARD,
    PENDING_STATUS,
    REJECTED_STATUS,
    SUSPENDED_STATUS
}

enum class DashboardTab {
    OVERVIEW,
    MEALS,
    EXPENSES,
    DEPOSITS,
    LEDGER,
    MEAL_SYSTEM,
    MEMBERS,
    NOTICES,
    ROLES,
    APPROVALS,
    REQUESTS,
    SETTINGS,
    PROFILE
}

data class FinancialSummary(
    val totalActiveMembers: Int = 0,
    val pendingJoinRequests: Int = 0,
    val totalMeals: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val chickenExpenses: Double = 0.0,
    val eggExpenses: Double = 0.0,
    val totalDeposits: Double = 0.0,
    val mealRate: Double = 0.0,
    val fundBalance: Double = 0.0,
    val totalOutstanding: Double = 0.0,
    val totalAdvance: Double = 0.0
)

class MessViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionCache = SessionCache(application.applicationContext)
    val repository = MessRepository(application.applicationContext)

    val currentMess = repository.currentMess
    val currentUserProfile = repository.currentUserProfile
    val members = repository.members
    val meals = repository.meals
    val expenses = repository.expenses
    val deposits = repository.deposits
    val notices = repository.notices
    val auditLogs = repository.auditLogs
    val roles = repository.roles
    val approvals = repository.approvals
    val backups = repository.backups
    val mealOffRequests = repository.mealOffRequests
    val leaveRequests = repository.leaveRequests
    val bazarRoster = repository.bazarRoster
    val cycleAdjustments = repository.cycleAdjustments
    val isOffline = repository.isOffline

    private val _isSyncingSession = MutableStateFlow(false)
    val isSyncingSession: StateFlow<Boolean> = _isSyncingSession.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val _isTogglingTodayMeal = MutableStateFlow(false)
    val isTogglingTodayMeal: StateFlow<Boolean> = _isTogglingTodayMeal.asStateFlow()

    private val _currentScreen = MutableStateFlow(determineInitialScreen())
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val backStack = ArrayDeque<AppScreen>()
    private val _canPopBack = MutableStateFlow(false)
    val canPopBack: StateFlow<Boolean> = _canPopBack.asStateFlow()

    private fun determineInitialScreen(): AppScreen {
        val authUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        } ?: return AppScreen.LANDING

        val cached = sessionCache.loadForUid(authUser.uid)
        if (cached != null) {
            repository.hydrateFromCache(cached)
            return resolveScreenFor(cached.role, cached.status)
        }
        return AppScreen.SESSION_RESTORE
    }

    fun resolveScreenFor(role: String?, status: String?): AppScreen {
        return when (status) {
            "PENDING" -> AppScreen.PENDING_STATUS
            "REJECTED" -> AppScreen.REJECTED_STATUS
            "SUSPENDED" -> AppScreen.SUSPENDED_STATUS
            else -> if (role == "ADMIN") AppScreen.ADMIN_DASHBOARD else AppScreen.MEMBER_DASHBOARD
        }
    }

    fun navigateTo(screen: AppScreen) {
        val current = _currentScreen.value
        if (current != screen) {
            if (current != AppScreen.SESSION_RESTORE) {
                backStack.addLast(current)
            }
            _currentScreen.value = screen
            _canPopBack.value = backStack.isNotEmpty()
        }
    }

    fun resetToScreen(screen: AppScreen) {
        backStack.clear()
        _currentScreen.value = screen
        _canPopBack.value = false
    }

    fun navigateBack(fallback: AppScreen = AppScreen.LANDING): Boolean {
        val popped = if (backStack.isNotEmpty()) {
            _currentScreen.value = backStack.removeLast()
            true
        } else if (_currentScreen.value != fallback &&
            _currentScreen.value != AppScreen.ADMIN_DASHBOARD &&
            _currentScreen.value != AppScreen.MEMBER_DASHBOARD
        ) {
            _currentScreen.value = fallback
            true
        } else {
            false
        }
        _canPopBack.value = backStack.isNotEmpty()
        return popped
    }

    // Computed financial summary updated dynamically for the active Mess billing cycle
    val financialSummary: StateFlow<FinancialSummary> = combine(
        combine(currentMess, members, meals) { mess, memberList, mealList -> Triple(mess, memberList, mealList) },
        combine(expenses, deposits, cycleAdjustments) { expenseList, depositList, adjustmentList -> Triple(expenseList, depositList, adjustmentList) }
    ) { (mess, memberList, mealList), (expenseList, depositList, adjustmentList) ->
        val activeCycle = MessDateHelper.activeCycleRange(mess)
        val cycleMeals = mealList.filter { MessDateHelper.isDateInCycle(it.date, activeCycle) }
        val cycleExpenses = expenseList.filter { MessDateHelper.isDateInCycle(it.date, activeCycle) }
        val activeDeposits = depositList.filter { !it.deleted && MessDateHelper.isDateInCycle(it.date, activeCycle) }
        val activeAdjustments = adjustmentList.filter { it.cycleStartDate == activeCycle.startDate }

        val activeCount = memberList.count { it.status == "ACTIVE" }
        val pendingCount = memberList.count { it.status == "PENDING" }
        val totalM = cycleMeals.sumOf { it.totalMeals }
        val totalE = cycleExpenses.sumOf { it.amount }
        val chickenE = cycleExpenses.filter { it.category == "CHICKEN" }.sumOf { it.amount }
        val eggE = cycleExpenses.filter { it.category == "EGG" }.sumOf { it.amount }
        val totalD = activeDeposits.sumOf { it.amount }
        val rate = if (totalM > 0.0) totalE / totalM else 0.0
        val opening = mess?.openingFundBalance ?: 0.0
        val fund = opening + totalD - totalE

        var outstanding = 0.0
        var advance = 0.0
        val cycleParticipantUids = (
            memberList.filter { it.status == "ACTIVE" }.map { it.uid } +
                cycleMeals.filter { it.totalMeals > 0.0 }.map { it.memberUid } +
                activeDeposits.map { it.memberUid } +
                activeAdjustments.filter { it.amount != 0.0 }.map { it.memberUid }
            ).filter { it.isNotBlank() }.distinct()
        cycleParticipantUids.forEach { uid ->
            val mCarry = activeAdjustments.filter { it.memberUid == uid }.sumOf { it.amount }
            val mMeals = cycleMeals.filter { it.memberUid == uid }.sumOf { it.totalMeals }
            val mDeposits = activeDeposits.filter { it.memberUid == uid }.sumOf { it.amount }
            val mCost = mMeals * rate
            val net = mCarry + mDeposits - mCost
            if (net < 0) outstanding += (-net) else advance += net
        }

        FinancialSummary(
            totalActiveMembers = activeCount,
            pendingJoinRequests = pendingCount,
            totalMeals = totalM,
            totalExpenses = totalE,
            chickenExpenses = chickenE,
            eggExpenses = eggE,
            totalDeposits = totalD,
            mealRate = rate,
            fundBalance = fund,
            totalOutstanding = outstanding,
            totalAdvance = advance
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FinancialSummary())

    fun createMess(
        name: String,
        address: String,
        adminName: String,
        adminPhone: String,
        adminEmail: String,
        memberLimit: Int,
        openingFund: Double,
        photoUrl: String? = null,
        onSuccess: (Mess) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.createMess(name, address, adminName, adminPhone, adminEmail, memberLimit, openingFund, photoUrl)
            res.onSuccess { onSuccess(it) }
            res.onFailure { onError(it.localizedMessage ?: "Creation failed") }
        }
    }

    fun submitJoinRequest(
        identifier: String,
        secretKey: String,
        name: String,
        email: String,
        phone: String,
        address: String,
        idType: String,
        idNumber: String,
        photoUrl: String? = null,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.submitJoinRequest(identifier, secretKey, name, email, phone, address, idType, idNumber, photoUrl)
            res.onSuccess { onSuccess(it) }
            res.onFailure { onError(it.localizedMessage ?: "Join request failed") }
        }
    }

    fun syncAuthenticatedUser(uid: String, onSynced: (UserProfile?) -> Unit = {}, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isSyncingSession.value = true
            _lastSyncError.value = null
            val res = repository.syncAuthenticatedUser(uid)
            _isSyncingSession.value = false
            res.onSuccess { onSynced(it) }
            res.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to sync mess session"
                _lastSyncError.value = msg
                onError(msg)
            }
        }
    }

    fun clearSession() {
        repository.clearSession()
        _lastSyncError.value = null
        _isSyncingSession.value = false
    }

    override fun onCleared() {
        repository.stopMessListeners()
        super.onCleared()
    }

    fun updateProfilePhoto(photoUrl: String) {
        viewModelScope.launch {
            repository.updateProfilePhoto(photoUrl)
        }
    }

    fun updateProfileDetails(
        fullName: String,
        phone: String,
        messName: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateProfileDetails(fullName, phone, messName)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    private fun resolveActorName(fallback: String = "Admin"): String {
        return currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() }
            ?: try {
                Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
            ?: fallback
    }

    fun approveMember(
        memberUid: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateMemberStatus(memberUid, "ACTIVE")
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to approve member") }
        }
    }

    fun rejectMember(
        memberUid: String,
        reason: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateMemberStatus(memberUid, "REJECTED", reason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to reject member") }
        }
    }

    fun suspendMember(
        memberUid: String,
        reason: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateMemberStatus(memberUid, "SUSPENDED", reason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to suspend member") }
        }
    }

    fun reactivateMember(
        memberUid: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateMemberStatus(memberUid, "ACTIVE")
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to reactivate member") }
        }
    }

    fun removeMember(
        memberUid: String,
        reason: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.removeMember(memberUid, reason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to remove member") }
        }
    }

    fun addManualMember(
        name: String,
        phone: String = "",
        address: String = "",
        idDocType: String = "National ID",
        idDocNumber: String = "",
        photoUrl: String? = null,
        openingDeposit: Double = 0.0,
        onSuccess: (MessMember) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.addManualMember(
                name = name,
                phone = phone,
                address = address,
                idDocType = idDocType,
                idDocNumber = idDocNumber,
                photoUrl = photoUrl,
                openingDeposit = openingDeposit
            )
            res.onSuccess { onSuccess(it) }
            res.onFailure { onError(it.localizedMessage ?: "Failed to add member") }
        }
    }

    fun updateManualMember(
        memberUid: String,
        name: String,
        phone: String = "",
        address: String = "",
        idDocType: String = "National ID",
        idDocNumber: String = "",
        photoUrl: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateManualMember(
                memberUid = memberUid,
                name = name,
                phone = phone,
                address = address,
                idDocType = idDocType,
                idDocNumber = idDocNumber,
                photoUrl = photoUrl
            )
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to update member") }
        }
    }

    fun updateMealSystem(
        mealCountPerDay: Int,
        enabledMealSlots: List<String>,
        customMealName: String,
        cycleStartDate: String = "",
        cycleEndDate: String = "",
        allowMemberSelfMeal: Boolean = currentMess.value?.allowMemberSelfMeal ?: true,
        lowFundAlertEnabled: Boolean = currentMess.value?.lowFundAlertEnabled ?: true,
        lowFundThreshold: Double = currentMess.value?.lowFundThreshold ?: 1000.0,
        mealCutoffEnabled: Boolean = currentMess.value?.mealCutoffEnabled ?: false,
        breakfastCutoffHour: Int = currentMess.value?.breakfastCutoffHour ?: 7,
        lunchCutoffHour: Int = currentMess.value?.lunchCutoffHour ?: 11,
        dinnerCutoffHour: Int = currentMess.value?.dinnerCutoffHour ?: 17,
        customCutoffHour: Int = currentMess.value?.customCutoffHour ?: 15,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.updateMealSystem(
                mealCountPerDay = mealCountPerDay,
                enabledMealSlots = enabledMealSlots,
                customMealName = customMealName,
                cycleStartDate = cycleStartDate,
                cycleEndDate = cycleEndDate,
                allowMemberSelfMeal = allowMemberSelfMeal,
                lowFundAlertEnabled = lowFundAlertEnabled,
                lowFundThreshold = lowFundThreshold,
                mealCutoffEnabled = mealCutoffEnabled,
                breakfastCutoffHour = breakfastCutoffHour,
                lunchCutoffHour = lunchCutoffHour,
                dinnerCutoffHour = dinnerCutoffHour,
                customCutoffHour = customCutoffHour
            )
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to update mess settings") }
        }
    }

    fun saveBazarDuty(
        date: String,
        memberUid: String,
        note: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveBazarDuty(date, memberUid, note)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to save bazar duty") }
        }
    }

    fun autoAssignBazarRoster(
        startDate: String,
        days: Int = 7,
        onSuccess: (Int) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.autoAssignBazarRoster(startDate, days)
            res.onSuccess { onSuccess(it) }
            res.onFailure { onError(it.localizedMessage ?: "Failed to auto-assign bazar duties") }
        }
    }

    fun toggleBazarCompleted(
        dutyId: String,
        completed: Boolean,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.toggleBazarCompleted(dutyId, completed)
            res.onFailure { onError(it.localizedMessage ?: "Failed to update bazar status") }
        }
    }

    fun deleteBazarDuty(
        dutyId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.deleteBazarDuty(dutyId)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to remove bazar duty") }
        }
    }

    fun closeCycleAndCarryForward(
        nextStartDate: String,
        nextEndDate: String,
        onSuccess: (Int) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.closeCycleAndCarryForward(nextStartDate, nextEndDate)
            res.onSuccess { onSuccess(it) }
            res.onFailure { onError(it.localizedMessage ?: "Failed to close cycle") }
        }
    }

    fun assignMemberRole(
        targetUid: String,
        newRole: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.assignMemberRole(targetUid, newRole)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to update role") }
        }
    }

    fun transferAdminOwnership(
        targetUid: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.transferAdminOwnership(targetUid)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to transfer admin ownership") }
        }
    }

    fun regenerateSecretKey(
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.regenerateSecretKey()
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to rotate secret key") }
        }
    }

    fun toggleSecretKey(
        enabled: Boolean,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.toggleSecretKeyEnabled(enabled)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to update join setting") }
        }
    }

    fun addDailyMeals(
        memberUid: String,
        memberName: String,
        date: String,
        breakfast: Double,
        lunch: Double,
        dinner: Double,
        snacks: Double,
        editReason: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val messId = currentMess.value?.id?.takeIf { it.isNotBlank() } ?: ""
            val entry = MealEntry(
                messId = messId,
                date = date,
                memberUid = memberUid,
                memberName = memberName,
                breakfast = breakfast,
                lunch = lunch,
                dinner = dinner,
                snacks = snacks,
                updatedBy = resolveActorName("Admin"),
                editReason = editReason
            )
            val res = repository.addMealEntry(entry)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to save meal") }
        }
    }

    fun toggleDailyMeal(
        slot: MealSlot,
        optedIn: Boolean,
        dateOverride: String? = null,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isTogglingTodayMeal.value = true
            val res = repository.toggleDailyMeal(slot = slot, optedIn = optedIn, dateOverride = dateOverride)
            _isTogglingTodayMeal.value = false
            res.onFailure { err ->
                onError(err.localizedMessage ?: "Failed to update meal status")
            }
        }
    }

    fun toggleTodayMeal(
        isLunch: Boolean,
        optedIn: Boolean,
        onError: (String) -> Unit = {}
    ) {
        toggleDailyMeal(
            slot = if (isLunch) MealSlot.LUNCH else MealSlot.DINNER,
            optedIn = optedIn,
            onError = onError
        )
    }

    fun setAllMembersRegularMealsForDate(
        date: String,
        activeSlots: List<String>,
        turnOn: Boolean = true,
        onSuccess: (Int) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isTogglingTodayMeal.value = true
            val res = repository.setAllMembersRegularMealsForDate(
                date = date,
                activeSlots = activeSlots,
                turnOn = turnOn
            )
            _isTogglingTodayMeal.value = false
            res.onSuccess { updatedCount -> onSuccess(updatedCount) }
            res.onFailure { err ->
                onError(err.localizedMessage ?: "Failed to update all meals")
            }
        }
    }

    fun setSelfAllMealsOnForDate(
        date: String,
        activeSlots: List<String>,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isTogglingTodayMeal.value = true
            val res = repository.setSelfAllMealsOnForDate(
                date = date,
                activeSlots = activeSlots
            )
            _isTogglingTodayMeal.value = false
            res.onSuccess { onSuccess() }
            res.onFailure { err ->
                onError(err.localizedMessage ?: "Failed to turn all meals on")
            }
        }
    }

    fun deleteMeal(
        mealId: String,
        reason: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.deleteMealEntry(mealId, reason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to delete meal") }
        }
    }

    fun submitMealOffRequest(
        startDate: String,
        endDate: String,
        slots: List<String>,
        allSlots: Boolean,
        reason: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.submitMealOffRequest(startDate, endDate, slots, allSlots, reason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to submit meal off request") }
        }
    }

    fun submitMealRequest(
        dayPlans: List<MealDayPlan>,
        reason: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.submitMealRequest(dayPlans, reason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to submit meal request") }
        }
    }

    fun reviewMealOffRequest(
        requestId: String,
        approved: Boolean,
        rejectionReason: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.reviewMealOffRequest(requestId, approved, rejectionReason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to review meal request") }
        }
    }

    fun submitLeaveRequest(
        reason: String? = null,
        netBalance: Double = 0.0,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.submitLeaveRequest(reason, netBalance)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to submit leave request") }
        }
    }

    fun reviewLeaveRequest(
        requestId: String,
        approved: Boolean,
        rejectionReason: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.reviewLeaveRequest(requestId, approved, rejectionReason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to review leave request") }
        }
    }

    fun addExpense(
        amount: Double,
        category: String,
        description: String,
        date: String,
        editReason: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val messId = currentMess.value?.id?.takeIf { it.isNotBlank() } ?: ""
            val expense = MarketExpense(
                messId = messId,
                amount = amount,
                category = category,
                description = description,
                date = date,
                recordedBy = resolveActorName("Admin"),
                editReason = editReason
            )
            val res = repository.addExpense(expense)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to save expense") }
        }
    }

    fun deleteExpense(
        expenseId: String,
        reason: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.deleteExpense(expenseId, reason)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to delete expense") }
        }
    }

    fun addDeposit(
        memberUid: String,
        memberName: String,
        amount: Double,
        date: String,
        description: String,
        reference: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val messId = currentMess.value?.id?.takeIf { it.isNotBlank() } ?: ""
            val deposit = Deposit(
                messId = messId,
                memberUid = memberUid,
                memberName = memberName,
                amount = amount,
                date = date,
                description = description,
                reference = reference,
                recordedBy = resolveActorName("Admin")
            )
            val res = repository.addDeposit(deposit)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to save deposit") }
        }
    }

    fun softDeleteDeposit(
        depositId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.softDeleteDeposit(depositId)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to delete deposit") }
        }
    }

    fun publishNotice(
        title: String,
        content: String,
        isPinned: Boolean,
        notifyAdmin: Boolean = false,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val messId = currentMess.value?.id?.takeIf { it.isNotBlank() } ?: ""
            val today = MessDateHelper.currentMessDateIso()
            val notice = Notice(
                messId = messId,
                title = title,
                content = content,
                isPinned = isPinned,
                notifyAdmin = notifyAdmin,
                authorName = resolveActorName("Manager"),
                authorUid = repository.getCurrentUid().orEmpty(),
                date = today
            )
            val res = repository.addNotice(notice)
            res.onSuccess { onSuccess() }
            res.onFailure { onError(it.localizedMessage ?: "Failed to publish notice") }
        }
    }

    fun createBackup(onResult: (BackupRecord) -> Unit) {
        viewModelScope.launch {
            val actor = resolveActorName("Admin")
            val record = repository.createBackup(actor)
            onResult(record)
        }
    }
}
