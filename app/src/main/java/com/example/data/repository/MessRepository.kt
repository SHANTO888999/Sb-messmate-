package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MessRepository(private val context: Context) {

    private val auth = Firebase.auth
    private var firestore: FirebaseFirestore? = null

    init {
        try {
            val dbId = context.getString(R.string.firestore_database_id)
            firestore = if (dbId.isNotBlank() && dbId != "(default)") {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        } catch (e: Exception) {
            Log.w("MessRepository", "Firestore init fallback: ${e.message}")
            try {
                firestore = FirebaseFirestore.getInstance()
            } catch (ignored: Exception) {}
        }
    }

    // Reactive State Holders
    private val _currentMess = MutableStateFlow<Mess?>(null)
    val currentMess: StateFlow<Mess?> = _currentMess.asStateFlow()

    private val _currentUserProfile = MutableStateFlow<UserProfile?>(null)
    val currentUserProfile: StateFlow<UserProfile?> = _currentUserProfile.asStateFlow()

    private val _members = MutableStateFlow<List<MessMember>>(emptyList())
    val members: StateFlow<List<MessMember>> = _members.asStateFlow()

    private val _meals = MutableStateFlow<List<MealEntry>>(emptyList())
    val meals: StateFlow<List<MealEntry>> = _meals.asStateFlow()

    private val _expenses = MutableStateFlow<List<MarketExpense>>(emptyList())
    val expenses: StateFlow<List<MarketExpense>> = _expenses.asStateFlow()

    private val _deposits = MutableStateFlow<List<Deposit>>(emptyList())
    val deposits: StateFlow<List<Deposit>> = _deposits.asStateFlow()

    private val _notices = MutableStateFlow<List<Notice>>(emptyList())
    val notices: StateFlow<List<Notice>> = _notices.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLog>>(emptyList())
    val auditLogs: StateFlow<List<AuditLog>> = _auditLogs.asStateFlow()

    private val _roles = MutableStateFlow<List<CustomRole>>(emptyList())
    val roles: StateFlow<List<CustomRole>> = _roles.asStateFlow()

    private val _approvals = MutableStateFlow<List<ApprovalRequest>>(emptyList())
    val approvals: StateFlow<List<ApprovalRequest>> = _approvals.asStateFlow()

    private val _backups = MutableStateFlow<List<BackupRecord>>(emptyList())
    val backups: StateFlow<List<BackupRecord>> = _backups.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    fun getCurrentUid(): String? = auth.currentUser?.uid

    // --- Onboarding & Mess Creation ---
    suspend fun createMess(
        messName: String,
        messAddress: String,
        adminName: String,
        adminPhone: String,
        adminEmail: String,
        memberLimit: Int = 20,
        openingFund: Double = 0.0,
        photoUrl: String? = null
    ): Result<Mess> {
        return try {
            val uid = getCurrentUid() ?: UUID.randomUUID().toString()
            val messId = "MESS_" + UUID.randomUUID().toString().take(8).uppercase()
            val secretKey = generateSecretKey()
            val resolvedPhotoUrl = photoUrl?.takeIf { it.isNotBlank() } ?: auth.currentUser?.photoUrl?.toString()

            val mess = Mess(
                id = messId,
                name = messName.trim(),
                address = messAddress.trim(),
                ownerUid = uid,
                ownerName = adminName.trim(),
                ownerEmail = adminEmail.trim(),
                secretKey = secretKey,
                memberLimit = memberLimit,
                openingFundBalance = openingFund,
                status = "ACTIVE"
            )

            val adminProfile = UserProfile(
                uid = uid,
                fullName = adminName.trim(),
                email = adminEmail.trim(),
                phone = adminPhone.trim(),
                photoUrl = resolvedPhotoUrl,
                currentMessId = messId,
                role = "ADMIN",
                status = "ACTIVE"
            )

            val adminMember = MessMember(
                uid = uid,
                messId = messId,
                name = adminName.trim(),
                email = adminEmail.trim(),
                phone = adminPhone.trim(),
                photoUrl = resolvedPhotoUrl,
                role = "ADMIN",
                status = "ACTIVE"
            )

            // Update in-memory state immediately
            _currentMess.value = mess
            _currentUserProfile.value = adminProfile
            _members.value = listOf(adminMember)

            // Add default roles
            _roles.value = listOf(
                CustomRole("1", "Main Admin", "Full Mess Management Authority", listOf("*")),
                CustomRole("2", "Meal Manager", "Enter & edit meals", listOf("meals.create", "meals.edit", "meals.view")),
                CustomRole("3", "Market Manager", "Enter & manage expenses", listOf("expenses.create", "expenses.edit", "expenses.view")),
                CustomRole("4", "Accountant", "Manage deposits & accounts", listOf("deposits.create", "deposits.edit", "deposits.view"))
            )

            logAudit(
                messId = messId,
                action = "CREATE_MESS",
                module = "MESS",
                targetId = messId,
                newValues = "Name: $messName, SecretKey: $secretKey",
                reason = "Initial Mess Creation by $adminName"
            )

            // Persist to Firestore if available
            firestore?.let { db ->
                try {
                    db.collection("messes").document(messId).set(mess).await()
                    db.collection("users").document(uid).set(adminProfile, SetOptions.merge()).await()
                    db.collection("messes").document(messId).collection("members").document(uid).set(adminMember).await()
                } catch (e: Exception) {
                    Log.e("MessRepository", "Firestore write error, cached locally: ${e.message}")
                    _isOffline.value = true
                }
            }

            Result.success(mess)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Search & Join Mess ---
    suspend fun submitJoinRequest(
        identifier: String, // Mess Name or Admin Gmail
        secretKey: String,
        name: String,
        email: String,
        phone: String,
        address: String,
        idType: String,
        idNumber: String,
        photoUrl: String? = null
    ): Result<String> {
        return try {
            val uid = getCurrentUid() ?: UUID.randomUUID().toString()
            val cleanKey = secretKey.trim().uppercase()
            val cleanId = identifier.trim()
            val resolvedPhotoUrl = photoUrl?.takeIf { it.isNotBlank() } ?: auth.currentUser?.photoUrl?.toString()

            // Verify with current mess or firestore search
            var targetMess = _currentMess.value
            if (targetMess == null || (targetMess.secretKey != cleanKey && targetMess.name != cleanId && targetMess.ownerEmail != cleanId)) {
                // Try to find matching mess in firestore
                firestore?.let { db ->
                    val query = db.collection("messes")
                        .whereEqualTo("secretKey", cleanKey)
                        .get().await()
                    val match = query.documents.firstOrNull()?.toObject(Mess::class.java)
                    if (match != null) {
                        targetMess = match
                    }
                }
            }

            val mess = targetMess
            if (mess == null || (!mess.secretKey.equals(cleanKey, ignoreCase = true) && !mess.name.equals(cleanId, ignoreCase = true))) {
                return Result.failure(Exception("Invalid Secret Key or Mess not found. Please verify with your Mess Admin."))
            }

            if (!mess.secretKeyEnabled) {
                return Result.failure(Exception("Secret Key has been disabled by Mess Admin."))
            }

            // Check capacity
            val activeMembers = _members.value.count { it.status == "ACTIVE" }
            if (activeMembers >= mess.memberLimit) {
                return Result.failure(Exception("Mess capacity is full (${activeMembers}/${mess.memberLimit} members)."))
            }

            val member = MessMember(
                uid = uid,
                messId = mess.id,
                name = name.trim(),
                email = email.trim(),
                phone = phone.trim(),
                address = address.trim(),
                idDocType = idType,
                idDocNumber = idNumber.trim(),
                photoUrl = resolvedPhotoUrl,
                role = "MEMBER",
                status = "PENDING"
            )

            val profile = UserProfile(
                uid = uid,
                fullName = name.trim(),
                email = email.trim(),
                phone = phone.trim(),
                address = address.trim(),
                idDocType = idType,
                idDocNumber = idNumber.trim(),
                photoUrl = resolvedPhotoUrl,
                currentMessId = mess.id,
                role = "MEMBER",
                status = "PENDING"
            )

            _currentUserProfile.value = profile
            _members.value = _members.value + member
            _currentMess.value = mess

            logAudit(
                messId = mess.id,
                action = "JOIN_REQUEST",
                module = "MEMBER",
                targetId = uid,
                newValues = "Applicant: $name ($email)",
                reason = "Submitted Join Request with Secret Key"
            )

            firestore?.let { db ->
                try {
                    db.collection("users").document(uid).set(profile).await()
                    db.collection("messes").document(mess.id).collection("members").document(uid).set(member).await()
                } catch (e: Exception) {
                    Log.w("MessRepository", "Join request saved locally: ${e.message}")
                }
            }

            Result.success("Join request submitted successfully! Awaiting Admin approval.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProfilePhoto(photoUrl: String) {
        val current = _currentUserProfile.value ?: return
        val updated = current.copy(photoUrl = photoUrl)
        _currentUserProfile.value = updated

        val list = _members.value.toMutableList()
        val index = list.indexOfFirst { it.uid == current.uid }
        if (index != -1) {
            list[index] = list[index].copy(photoUrl = photoUrl)
            _members.value = list
        }

        firestore?.let { db ->
            try {
                db.collection("users").document(current.uid)
                    .set(mapOf("photoUrl" to photoUrl), SetOptions.merge()).await()
                _currentMess.value?.id?.let { messId ->
                    db.collection("messes").document(messId).collection("members").document(current.uid)
                        .set(mapOf("photoUrl" to photoUrl), SetOptions.merge()).await()
                }
            } catch (e: Exception) {
                Log.w("MessRepository", "Profile photo saved locally: ${e.message}")
            }
        }
    }

    // --- Member Management ---
    suspend fun updateMemberStatus(memberUid: String, newStatus: String, reason: String? = null) {
        val list = _members.value.toMutableList()
        val index = list.indexOfFirst { it.uid == memberUid }
        if (index != -1) {
            val updated = list[index].copy(status = newStatus, rejectionReason = reason)
            list[index] = updated
            _members.value = list

            if (_currentUserProfile.value?.uid == memberUid) {
                _currentUserProfile.value = _currentUserProfile.value?.copy(status = newStatus, rejectionReason = reason)
            }

            _currentMess.value?.id?.let { messId ->
                logAudit(
                    messId = messId,
                    action = "MEMBER_$newStatus",
                    module = "MEMBER",
                    targetId = memberUid,
                    reason = reason ?: "Admin updated status to $newStatus"
                )
                firestore?.let { db ->
                    try {
                        db.collection("messes").document(messId).collection("members").document(memberUid)
                            .update(mapOf("status" to newStatus, "rejectionReason" to reason))
                        db.collection("users").document(memberUid)
                            .update(mapOf("status" to newStatus, "rejectionReason" to reason))
                    } catch (e: Exception) {
                        Log.e("MessRepository", "Failed to sync member status: ${e.message}")
                    }
                }
            }
        }
    }

    suspend fun removeMember(memberUid: String, reason: String) {
        updateMemberStatus(memberUid, "LEFT", reason)
    }

    // --- Secret Key Controls ---
    suspend fun regenerateSecretKey() {
        val newKey = generateSecretKey()
        _currentMess.value = _currentMess.value?.copy(secretKey = newKey)
        _currentMess.value?.id?.let { messId ->
            logAudit(
                messId = messId,
                action = "REGENERATE_SECRET_KEY",
                module = "SECRET_KEY",
                targetId = messId,
                newValues = "New Key: $newKey",
                reason = "Admin requested key regeneration"
            )
            firestore?.collection("messes")?.document(messId)?.update("secretKey", newKey)
        }
    }

    suspend fun toggleSecretKeyEnabled(enabled: Boolean) {
        _currentMess.value = _currentMess.value?.copy(secretKeyEnabled = enabled)
        _currentMess.value?.id?.let { messId ->
            logAudit(
                messId = messId,
                action = if (enabled) "ENABLE_SECRET_KEY" else "DISABLE_SECRET_KEY",
                module = "SECRET_KEY",
                targetId = messId,
                reason = "Toggled key status"
            )
            firestore?.collection("messes")?.document(messId)?.update("secretKeyEnabled", enabled)
        }
    }

    // --- Meal Entries ---
    suspend fun addMealEntry(entry: MealEntry) {
        val total = entry.breakfast + entry.lunch + entry.dinner + entry.snacks
        val finalEntry = entry.copy(
            id = if (entry.id.isBlank()) UUID.randomUUID().toString() else entry.id,
            totalMeals = total
        )

        // Check if an entry for same member and date already exists
        val currentList = _meals.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.memberUid == finalEntry.memberUid && it.date == finalEntry.date }
        if (existingIndex != -1) {
            currentList[existingIndex] = finalEntry
        } else {
            currentList.add(finalEntry)
        }
        _meals.value = currentList

        logAudit(
            messId = finalEntry.messId,
            action = if (existingIndex != -1) "UPDATE_MEAL" else "ADD_MEAL",
            module = "MEALS",
            targetId = finalEntry.id,
            newValues = "Member: ${finalEntry.memberName}, Date: ${finalEntry.date}, Meals: $total",
            reason = finalEntry.editReason ?: "Meal record updated"
        )

        firestore?.let { db ->
            try {
                db.collection("messes").document(finalEntry.messId).collection("meals").document(finalEntry.id)
                    .set(finalEntry).await()
            } catch (e: Exception) {
                Log.w("MessRepository", "Meal saved locally: ${e.message}")
            }
        }
    }

    suspend fun deleteMealEntry(mealId: String, reason: String) {
        val meal = _meals.value.firstOrNull { it.id == mealId }
        _meals.value = _meals.value.filterNot { it.id == mealId }
        meal?.let {
            logAudit(
                messId = it.messId,
                action = "DELETE_MEAL",
                module = "MEALS",
                targetId = mealId,
                previousValues = "Meals: ${it.totalMeals} on ${it.date}",
                reason = reason
            )
            firestore?.collection("messes")?.document(it.messId)?.collection("meals")?.document(mealId)?.delete()
        }
    }

    // --- Market Expenses ---
    suspend fun addExpense(expense: MarketExpense) {
        val finalExpense = expense.copy(
            id = if (expense.id.isBlank()) UUID.randomUUID().toString() else expense.id
        )
        val currentList = _expenses.value.toMutableList()
        val existingIdx = currentList.indexOfFirst { it.id == finalExpense.id }
        if (existingIdx != -1) {
            currentList[existingIdx] = finalExpense
        } else {
            currentList.add(finalExpense)
        }
        _expenses.value = currentList

        logAudit(
            messId = finalExpense.messId,
            action = if (existingIdx != -1) "UPDATE_EXPENSE" else "ADD_EXPENSE",
            module = "EXPENSES",
            targetId = finalExpense.id,
            newValues = "Amount: ৳${finalExpense.amount}, Cat: ${finalExpense.category}, Desc: ${finalExpense.description}",
            reason = finalExpense.editReason ?: "Market expense recorded"
        )

        firestore?.let { db ->
            try {
                db.collection("messes").document(finalExpense.messId).collection("expenses").document(finalExpense.id)
                    .set(finalExpense).await()
            } catch (e: Exception) {
                Log.w("MessRepository", "Expense saved locally: ${e.message}")
            }
        }
    }

    suspend fun deleteExpense(expenseId: String, reason: String) {
        val item = _expenses.value.firstOrNull { it.id == expenseId }
        _expenses.value = _expenses.value.filterNot { it.id == expenseId }
        item?.let {
            logAudit(
                messId = it.messId,
                action = "DELETE_EXPENSE",
                module = "EXPENSES",
                targetId = expenseId,
                previousValues = "Amount: ৳${it.amount}, Desc: ${it.description}",
                reason = reason
            )
            firestore?.collection("messes")?.document(it.messId)?.collection("expenses")?.document(expenseId)?.delete()
        }
    }

    // --- Deposits ---
    suspend fun addDeposit(deposit: Deposit) {
        val finalDeposit = deposit.copy(
            id = if (deposit.id.isBlank()) UUID.randomUUID().toString() else deposit.id
        )
        val list = _deposits.value.toMutableList()
        val existingIdx = list.indexOfFirst { it.id == finalDeposit.id }
        if (existingIdx != -1) {
            list[existingIdx] = finalDeposit
        } else {
            list.add(finalDeposit)
        }
        _deposits.value = list

        logAudit(
            messId = finalDeposit.messId,
            action = if (existingIdx != -1) "UPDATE_DEPOSIT" else "ADD_DEPOSIT",
            module = "DEPOSITS",
            targetId = finalDeposit.id,
            newValues = "Member: ${finalDeposit.memberName}, Amount: ৳${finalDeposit.amount}",
            reason = "Deposit transaction"
        )

        firestore?.let { db ->
            try {
                db.collection("messes").document(finalDeposit.messId).collection("deposits").document(finalDeposit.id)
                    .set(finalDeposit).await()
            } catch (e: Exception) {
                Log.w("MessRepository", "Deposit saved locally: ${e.message}")
            }
        }
    }

    // --- Notices ---
    suspend fun addNotice(notice: Notice) {
        val finalNotice = notice.copy(
            id = if (notice.id.isBlank()) UUID.randomUUID().toString() else notice.id
        )
        _notices.value = listOf(finalNotice) + _notices.value

        logAudit(
            messId = finalNotice.messId,
            action = "PUBLISH_NOTICE",
            module = "NOTICE",
            targetId = finalNotice.id,
            newValues = "Title: ${finalNotice.title}",
            reason = "Notice publication"
        )

        firestore?.let { db ->
            try {
                db.collection("messes").document(finalNotice.messId).collection("notices").document(finalNotice.id)
                    .set(finalNotice).await()
            } catch (e: Exception) {
                Log.w("MessRepository", "Notice saved locally: ${e.message}")
            }
        }
    }

    // --- Backups ---
    suspend fun createBackup(actor: String): BackupRecord {
        val mess = _currentMess.value
        val record = BackupRecord(
            id = "BK_" + System.currentTimeMillis(),
            messId = mess?.id ?: "LOCAL",
            totalMembers = _members.value.size,
            totalMeals = _meals.value.sumOf { it.totalMeals },
            totalExpenses = _expenses.value.sumOf { it.amount },
            totalDeposits = _deposits.value.sumOf { it.amount },
            createdBy = actor
        )
        _backups.value = listOf(record) + _backups.value
        mess?.id?.let {
            logAudit(
                messId = it,
                action = "CREATE_BACKUP",
                module = "BACKUP",
                targetId = record.id,
                reason = "Manual snapshot generated by $actor"
            )
        }
        return record
    }

    // --- Audit Logging ---
    private fun logAudit(
        messId: String,
        action: String,
        module: String,
        targetId: String,
        previousValues: String? = null,
        newValues: String? = null,
        reason: String? = null
    ) {
        val actor = _currentUserProfile.value
        val log = AuditLog(
            id = "AUD_" + UUID.randomUUID().toString().take(8),
            messId = messId,
            actorUid = actor?.uid ?: "SYSTEM",
            actorName = actor?.fullName ?: "Manager",
            actorRole = actor?.role ?: "ADMIN",
            action = action,
            module = module,
            targetId = targetId,
            previousValues = previousValues,
            newValues = newValues,
            reason = reason,
            timestamp = System.currentTimeMillis()
        )
        _auditLogs.value = listOf(log) + _auditLogs.value
    }

    // --- Financial Calculations (Non-negotiable formulas) ---
    fun calculateTotalMeals(): Double {
        return _meals.value.sumOf { it.totalMeals }
    }

    fun calculateTotalExpenses(): Double {
        return _expenses.value.sumOf { it.amount }
    }

    fun calculateChickenExpenses(): Double {
        return _expenses.value.filter { it.category == "CHICKEN" }.sumOf { it.amount }
    }

    fun calculateEggExpenses(): Double {
        return _expenses.value.filter { it.category == "EGG" }.sumOf { it.amount }
    }

    fun calculateTotalDeposits(): Double {
        return _deposits.value.sumOf { it.amount }
    }

    // Meal Rate = Total Market Expenses / Total Meals
    fun calculateMealRate(): Double {
        val meals = calculateTotalMeals()
        return if (meals > 0.0) calculateTotalExpenses() / meals else 0.0
    }

    // Fund Balance = Opening Fund Balance + Deposits Received - Expenses Paid
    fun calculateFundBalance(): Double {
        val opening = _currentMess.value?.openingFundBalance ?: 0.0
        return opening + calculateTotalDeposits() - calculateTotalExpenses()
    }

    // Member Specific Calculations
    fun calculateMemberMeals(memberUid: String): Double {
        return _meals.value.filter { it.memberUid == memberUid }.sumOf { it.totalMeals }
    }

    fun calculateMemberDeposits(memberUid: String): Double {
        return _deposits.value.filter { it.memberUid == memberUid }.sumOf { it.amount }
    }

    // Member Meal Cost = Member Total Meals * Meal Rate
    fun calculateMemberMealCost(memberUid: String): Double {
        return calculateMemberMeals(memberUid) * calculateMealRate()
    }

    // Net Member Balance = Total Deposits - Meal Cost
    fun calculateMemberNetBalance(memberUid: String): Double {
        return calculateMemberDeposits(memberUid) - calculateMemberMealCost(memberUid)
    }

    private fun generateSecretKey(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val part1 = (1..4).map { chars.random() }.joinToString("")
        val part2 = (1..4).map { chars.random() }.joinToString("")
        return "MESS-$part1-$part2"
    }
}
