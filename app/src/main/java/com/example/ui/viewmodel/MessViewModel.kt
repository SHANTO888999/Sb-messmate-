package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.MessRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppScreen {
    LANDING,
    ONBOARDING,
    JOIN_MESS,
    LOGIN_EXISTING,
    ADMIN_DASHBOARD,
    MEMBER_DASHBOARD,
    PENDING_STATUS,
    REJECTED_STATUS,
    SUSPENDED_STATUS,
    OWNER_PANEL
}

enum class DashboardTab {
    OVERVIEW,
    MEALS,
    EXPENSES,
    DEPOSITS,
    LEDGER,
    MEMBERS,
    NOTICES,
    ROLES,
    APPROVALS,
    SETTINGS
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
    val isOffline = repository.isOffline

    // Computed financial summary updated dynamically
    val financialSummary: StateFlow<FinancialSummary> = combine(
        members, meals, expenses, deposits
    ) { memberList, mealList, expenseList, depositList ->
        val activeCount = memberList.count { it.status == "ACTIVE" }
        val pendingCount = memberList.count { it.status == "PENDING" }
        val totalM = mealList.sumOf { it.totalMeals }
        val totalE = expenseList.sumOf { it.amount }
        val chickenE = expenseList.filter { it.category == "CHICKEN" }.sumOf { it.amount }
        val eggE = expenseList.filter { it.category == "EGG" }.sumOf { it.amount }
        val totalD = depositList.sumOf { it.amount }
        val rate = if (totalM > 0.0) totalE / totalM else 0.0
        val opening = currentMess.value?.openingFundBalance ?: 0.0
        val fund = opening + totalD - totalE

        var outstanding = 0.0
        var advance = 0.0
        memberList.filter { it.status == "ACTIVE" }.forEach { m ->
            val mMeals = mealList.filter { it.memberUid == m.uid }.sumOf { it.totalMeals }
            val mDeposits = depositList.filter { it.memberUid == m.uid }.sumOf { it.amount }
            val mCost = mMeals * rate
            val net = mDeposits - mCost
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

    fun updateProfilePhoto(photoUrl: String) {
        viewModelScope.launch {
            repository.updateProfilePhoto(photoUrl)
        }
    }

    fun approveMember(memberUid: String) {
        viewModelScope.launch {
            repository.updateMemberStatus(memberUid, "ACTIVE")
        }
    }

    fun rejectMember(memberUid: String, reason: String) {
        viewModelScope.launch {
            repository.updateMemberStatus(memberUid, "REJECTED", reason)
        }
    }

    fun suspendMember(memberUid: String, reason: String) {
        viewModelScope.launch {
            repository.updateMemberStatus(memberUid, "SUSPENDED", reason)
        }
    }

    fun reactivateMember(memberUid: String) {
        viewModelScope.launch {
            repository.updateMemberStatus(memberUid, "ACTIVE")
        }
    }

    fun removeMember(memberUid: String, reason: String) {
        viewModelScope.launch {
            repository.removeMember(memberUid, reason)
        }
    }

    fun regenerateSecretKey() {
        viewModelScope.launch {
            repository.regenerateSecretKey()
        }
    }

    fun toggleSecretKey(enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleSecretKeyEnabled(enabled)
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
        editReason: String? = null
    ) {
        viewModelScope.launch {
            val messId = currentMess.value?.id ?: "DEFAULT"
            val entry = MealEntry(
                messId = messId,
                date = date,
                memberUid = memberUid,
                memberName = memberName,
                breakfast = breakfast,
                lunch = lunch,
                dinner = dinner,
                snacks = snacks,
                updatedBy = currentUserProfile.value?.fullName ?: "Admin",
                editReason = editReason
            )
            repository.addMealEntry(entry)
        }
    }

    fun deleteMeal(mealId: String, reason: String) {
        viewModelScope.launch {
            repository.deleteMealEntry(mealId, reason)
        }
    }

    fun addExpense(
        amount: Double,
        category: String,
        description: String,
        date: String,
        editReason: String? = null
    ) {
        viewModelScope.launch {
            val messId = currentMess.value?.id ?: "DEFAULT"
            val expense = MarketExpense(
                messId = messId,
                amount = amount,
                category = category,
                description = description,
                date = date,
                recordedBy = currentUserProfile.value?.fullName ?: "Admin",
                editReason = editReason
            )
            repository.addExpense(expense)
        }
    }

    fun deleteExpense(expenseId: String, reason: String) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId, reason)
        }
    }

    fun addDeposit(
        memberUid: String,
        memberName: String,
        amount: Double,
        date: String,
        description: String,
        reference: String? = null
    ) {
        viewModelScope.launch {
            val messId = currentMess.value?.id ?: "DEFAULT"
            val deposit = Deposit(
                messId = messId,
                memberUid = memberUid,
                memberName = memberName,
                amount = amount,
                date = date,
                description = description,
                reference = reference,
                recordedBy = currentUserProfile.value?.fullName ?: "Admin"
            )
            repository.addDeposit(deposit)
        }
    }

    fun publishNotice(title: String, content: String, isPinned: Boolean) {
        viewModelScope.launch {
            val messId = currentMess.value?.id ?: "DEFAULT"
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val notice = Notice(
                messId = messId,
                title = title,
                content = content,
                isPinned = isPinned,
                authorName = currentUserProfile.value?.fullName ?: "Manager",
                date = today
            )
            repository.addNotice(notice)
        }
    }

    fun createBackup(onResult: (BackupRecord) -> Unit) {
        viewModelScope.launch {
            val actor = currentUserProfile.value?.fullName ?: "Admin"
            val record = repository.createBackup(actor)
            onResult(record)
        }
    }
}
