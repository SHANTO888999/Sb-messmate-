package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.CachedSession
import com.example.data.local.SessionCache
import com.example.data.model.*
import com.example.util.MessDateHelper
import com.example.util.NoticeNotificationHelper
import com.example.work.MealReminderEvaluator
import com.example.work.MealReminderScheduler
import com.example.work.NoticeSyncWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val sessionCache: SessionCache? = null,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = createFirestoreInstance(context.applicationContext),
        auth = Firebase.auth,
        sessionCache = SessionCache(context.applicationContext),
        appContext = context.applicationContext
    )

    companion object {
        private fun createFirestoreInstance(context: Context): FirebaseFirestore {
            val dbId = context.getString(R.string.firestore_database_id).trim()
            require(dbId.isNotEmpty()) { "Missing firestore_database_id in resources." }
            return FirebaseFirestore.getInstance(dbId)
        }

        private fun defaultRoles(): List<CustomRole> = listOf(
            CustomRole("1", "Main Admin", "Full Mess Management Authority", listOf("*")),
            CustomRole("2", "Meal Manager", "Enter & edit meals", listOf("meals.create", "meals.edit", "meals.view")),
            CustomRole("3", "Market Manager", "Enter & manage expenses", listOf("expenses.create", "expenses.edit", "expenses.view")),
            CustomRole("4", "Accountant", "Manage deposits & accounts", listOf("deposits.create", "deposits.edit", "deposits.view"))
        )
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

    private val _mealOffRequests = MutableStateFlow<List<MealOffRequest>>(emptyList())
    val mealOffRequests: StateFlow<List<MealOffRequest>> = _mealOffRequests.asStateFlow()

    private val _leaveRequests = MutableStateFlow<List<LeaveRequest>>(emptyList())
    val leaveRequests: StateFlow<List<LeaveRequest>> = _leaveRequests.asStateFlow()

    private val _bazarRoster = MutableStateFlow<List<BazarDuty>>(emptyList())
    val bazarRoster: StateFlow<List<BazarDuty>> = _bazarRoster.asStateFlow()

    private val _cycleAdjustments = MutableStateFlow<List<CycleAdjustment>>(emptyList())
    val cycleAdjustments: StateFlow<List<CycleAdjustment>> = _cycleAdjustments.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val activeListeners = mutableListOf<ListenerRegistration>()
    private val recentlyPublishedNoticeIds = mutableSetOf<String>()
    private var listeningMessId: String? = null
    private var listeningUid: String? = null

    fun getCurrentUid(): String? = auth.currentUser?.uid

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please continue with Google Sign-In first.")

    private fun isValidDocId(id: String?): Boolean =
        !id.isNullOrBlank() && id.length <= 128 && Regex("""^[a-zA-Z0-9_\-]+$""").matches(id)

    private fun cleanMap(vararg pairs: Pair<String, Any?>): Map<String, Any> {
        val result = mutableMapOf<String, Any>()
        for ((k, v) in pairs) {
            if (v != null) result[k] = v
        }
        return result
    }

    private fun toFriendlyFirestoreException(e: Exception, fallback: String): Exception {
        val msg = e.localizedMessage.orEmpty()
        val fsCode = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code
        val friendly = when {
            fsCode == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
                "Permission denied. Please ensure you are signed in as an active Mess Admin."
            fsCode == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE ||
                msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("network", ignoreCase = true) ->
                "Unable to reach server. Check your internet connection and try again."
            msg.isNotBlank() -> msg
            else -> fallback
        }
        return Exception(friendly, e)
    }

    private suspend fun ensureActiveMess(): Mess {
        val uid = requireUserId()
        val cachedMess = _currentMess.value
        if (cachedMess != null && isValidDocId(cachedMess.id) && cachedMess.ownerUid.isNotBlank()) {
            return cachedMess
        }

        val candidateMessId = cachedMess?.id?.takeIf { isValidDocId(it) }
            ?: _currentUserProfile.value?.currentMessId?.takeIf { isValidDocId(it) }

        if (candidateMessId != null) {
            val snap = db.collection("messes").document(candidateMessId).get().await()
            val fetched = snap.toObject(Mess::class.java)?.copy(id = snap.id)
            if (fetched != null && fetched.ownerUid.isNotBlank()) {
                _currentMess.value = fetched
                return fetched
            }
        }

        val discovered = discoverMessForUid(uid)
        if (discovered != null && discovered.ownerUid.isNotBlank()) {
            _currentMess.value = discovered
            return discovered
        }

        throw IllegalStateException("No active mess session found. Please reopen the app or re-sync your mess.")
    }

    fun stopMessListeners() {
        activeListeners.forEach { it.remove() }
        activeListeners.clear()
        listeningMessId = null
        listeningUid = null
    }

    fun hydrateFromCache(cached: CachedSession) {
        if (_currentMess.value == null) {
            _currentMess.value = Mess(
                id = cached.messId,
                name = cached.messName,
                status = "ACTIVE"
            )
        }
        if (_currentUserProfile.value == null) {
            _currentUserProfile.value = UserProfile(
                uid = cached.uid,
                fullName = cached.fullName,
                email = cached.email,
                phone = cached.phone,
                photoUrl = cached.photoUrl,
                currentMessId = cached.messId,
                role = cached.role,
                status = cached.status,
                rejectionReason = cached.rejectionReason
            )
        }
    }

    private fun persistCacheIfPossible(mess: Mess?, profile: UserProfile?) {
        if (mess != null && profile != null && mess.id.isNotBlank() && profile.uid.isNotBlank()) {
            sessionCache?.save(
                CachedSession(
                    uid = profile.uid,
                    messId = mess.id,
                    messName = mess.name,
                    role = profile.role,
                    status = profile.status,
                    fullName = profile.fullName,
                    email = profile.email,
                    phone = profile.phone,
                    photoUrl = profile.photoUrl,
                    rejectionReason = profile.rejectionReason
                )
            )
        }
    }

    fun clearSession() {
        stopMessListeners()
        appContext?.let {
            NoticeSyncWorker.cancel(it)
            MealReminderScheduler.cancelAll(it)
        }
        recentlyPublishedNoticeIds.clear()
        sessionCache?.clear()
        _currentMess.value = null
        _currentUserProfile.value = null
        _members.value = emptyList()
        _meals.value = emptyList()
        _expenses.value = emptyList()
        _deposits.value = emptyList()
        _notices.value = emptyList()
        _auditLogs.value = emptyList()
        _backups.value = emptyList()
        _mealOffRequests.value = emptyList()
        _leaveRequests.value = emptyList()
        _bazarRoster.value = emptyList()
        _cycleAdjustments.value = emptyList()
        _roles.value = emptyList()
        _approvals.value = emptyList()
        _isOffline.value = false
    }

    private fun syncMealReminders() {
        val ctx = appContext ?: return
        val cache = sessionCache ?: return
        val uid = getCurrentUid() ?: return
        MealReminderEvaluator.evaluateAndDispatch(
            context = ctx,
            cache = cache,
            uid = uid,
            role = _currentUserProfile.value?.role,
            mess = _currentMess.value,
            members = _members.value,
            meals = _meals.value,
            mealOffRequests = _mealOffRequests.value
        )
    }

    private suspend fun discoverMessForUid(uid: String): Mess? {
        // Fallback 1: user is in memberUids of a mess
        val byMember = db.collection("messes")
            .whereArrayContains("memberUids", uid)
            .limit(1)
            .get()
            .await()
        val memberDoc = byMember.documents.firstOrNull()
        if (memberDoc != null) {
            val mess = memberDoc.toObject(Mess::class.java)?.copy(id = memberDoc.id)
            if (mess != null) return mess
        }

        // Fallback 2: user is the ownerUid of a mess
        val byOwner = db.collection("messes")
            .whereEqualTo("ownerUid", uid)
            .limit(1)
            .get()
            .await()
        val ownerDoc = byOwner.documents.firstOrNull()
        if (ownerDoc != null) {
            val mess = ownerDoc.toObject(Mess::class.java)?.copy(id = ownerDoc.id)
            if (mess != null) return mess
        }

        // Fallback 3: user is in adminUids of a mess
        val byAdmin = db.collection("messes")
            .whereArrayContains("adminUids", uid)
            .limit(1)
            .get()
            .await()
        val adminDoc = byAdmin.documents.firstOrNull()
        return adminDoc?.toObject(Mess::class.java)?.copy(id = adminDoc.id)
    }

    // --- Real-Time Sync for Authenticated User ---
    suspend fun syncAuthenticatedUser(uid: String): Result<UserProfile?> {
        var currentPath = "users/$uid"
        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            var profile = userDoc.toObject(UserProfile::class.java)

            var resolvedMess: Mess? = null
            val candidateMessId = profile?.currentMessId?.takeIf { it.isNotBlank() }
            if (candidateMessId != null) {
                currentPath = "messes/$candidateMessId"
                val messDoc = db.collection("messes").document(candidateMessId).get().await()
                if (messDoc.exists()) {
                    resolvedMess = messDoc.toObject(Mess::class.java)?.copy(id = messDoc.id)
                }
            }

            if (resolvedMess == null) {
                currentPath = "messes"
                resolvedMess = discoverMessForUid(uid)
            }

            if (resolvedMess != null) {
                val messId = resolvedMess.id
                _currentMess.value = resolvedMess

                // Reconcile authoritative role & status from /messes/{messId}/members/{uid}
                currentPath = "messes/$messId/members/$uid"
                val memberDoc = db.collection("messes").document(messId)
                    .collection("members").document(uid).get().await()
                val member = memberDoc.toObject(MessMember::class.java)
                val authUser = auth.currentUser

                if (member != null) {
                    val effectiveRole = if (resolvedMess.ownerUid == uid || uid in resolvedMess.adminUids) {
                        "ADMIN"
                    } else {
                        member.role
                    }
                    val mergedProfile = (profile ?: UserProfile(
                        uid = member.uid,
                        fullName = member.name,
                        email = member.email,
                        phone = member.phone,
                        address = member.address,
                        idDocType = member.idDocType,
                        idDocNumber = member.idDocNumber,
                        photoUrl = member.photoUrl,
                        currentMessId = messId
                    )).copy(
                        role = effectiveRole,
                        status = member.status,
                        rejectionReason = member.rejectionReason,
                        currentMessId = messId
                    )

                    if (profile == null ||
                        profile.status != mergedProfile.status ||
                        profile.role != mergedProfile.role ||
                        profile.rejectionReason != mergedProfile.rejectionReason ||
                        profile.currentMessId != messId
                    ) {
                        currentPath = "users/$uid"
                        if (userDoc.exists()) {
                            db.collection("users").document(uid).update(
                                cleanMap(
                                    "role" to mergedProfile.role,
                                    "status" to mergedProfile.status,
                                    "rejectionReason" to mergedProfile.rejectionReason,
                                    "currentMessId" to messId,
                                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        } else {
                            db.collection("users").document(uid).set(
                                cleanMap(
                                    "uid" to uid,
                                    "fullName" to mergedProfile.fullName,
                                    "email" to mergedProfile.email,
                                    "phone" to mergedProfile.phone.takeIf { it.isNotBlank() },
                                    "address" to mergedProfile.address.takeIf { it.isNotBlank() },
                                    "idDocType" to mergedProfile.idDocType.takeIf { it.isNotBlank() },
                                    "idDocNumber" to mergedProfile.idDocNumber.takeIf { it.isNotBlank() },
                                    "photoUrl" to mergedProfile.photoUrl,
                                    "currentMessId" to messId,
                                    "role" to mergedProfile.role,
                                    "status" to mergedProfile.status,
                                    "rejectionReason" to mergedProfile.rejectionReason,
                                    "createdAt" to mergedProfile.createdAt,
                                    "serverCreatedAt" to FieldValue.serverTimestamp(),
                                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                    profile = mergedProfile
                } else if (resolvedMess.ownerUid == uid) {
                    // Self-heal missing owner member/user docs if owner owns this mess
                    val recoveredName = profile?.fullName?.takeIf { it.isNotBlank() }
                        ?: resolvedMess.ownerName.takeIf { it.isNotBlank() }
                        ?: authUser?.displayName
                        ?: "Admin"
                    val recoveredEmail = profile?.email?.takeIf { it.isNotBlank() }
                        ?: resolvedMess.ownerEmail.takeIf { it.isNotBlank() }
                        ?: authUser?.email
                        ?: "admin@mess.com"
                    val recoveredProfile = (profile ?: UserProfile(
                        uid = uid,
                        fullName = recoveredName,
                        email = recoveredEmail,
                        photoUrl = authUser?.photoUrl?.toString()
                    )).copy(
                        currentMessId = messId,
                        role = "ADMIN",
                        status = "ACTIVE"
                    )
                    if (!userDoc.exists()) {
                        db.collection("users").document(uid).set(
                            cleanMap(
                                "uid" to uid,
                                "fullName" to recoveredProfile.fullName,
                                "email" to recoveredProfile.email,
                                "photoUrl" to recoveredProfile.photoUrl,
                                "currentMessId" to messId,
                                "role" to "ADMIN",
                                "status" to "ACTIVE",
                                "createdAt" to recoveredProfile.createdAt,
                                "serverCreatedAt" to FieldValue.serverTimestamp(),
                                "serverUpdatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else if (profile?.currentMessId != messId || profile.role != "ADMIN" || profile.status != "ACTIVE") {
                        db.collection("users").document(uid).update(
                            cleanMap(
                                "currentMessId" to messId,
                                "role" to "ADMIN",
                                "status" to "ACTIVE",
                                "serverUpdatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    val ownerMemberUids = (resolvedMess.memberUids + uid).distinct()
                    db.collection("messes").document(messId).collection("members").document(uid).set(
                        cleanMap(
                            "uid" to uid,
                            "messId" to messId,
                            "ownerUid" to uid,
                            "memberUids" to ownerMemberUids,
                            "name" to recoveredProfile.fullName,
                            "email" to recoveredProfile.email,
                            "photoUrl" to recoveredProfile.photoUrl,
                            "role" to "ADMIN",
                            "status" to "ACTIVE",
                            "joiningDate" to System.currentTimeMillis(),
                            "serverCreatedAt" to FieldValue.serverTimestamp(),
                            "serverUpdatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    profile = recoveredProfile
                } else if (profile != null && profile.currentMessId != messId) {
                    profile = profile.copy(currentMessId = messId)
                }

                if (_roles.value.isEmpty()) {
                    _roles.value = defaultRoles()
                }
                _currentUserProfile.value = profile
                persistCacheIfPossible(resolvedMess, profile)
                startMessListeners(messId, uid)
            } else {
                _currentUserProfile.value = profile
                stopMessListeners()
                _currentMess.value = null
                sessionCache?.clear()
            }

            _isOffline.value = false
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, currentPath)
            _isOffline.value = true
            Result.failure(e)
        }
    }

    fun startMessListeners(messId: String, uid: String) {
        if (listeningMessId == messId && listeningUid == uid && activeListeners.isNotEmpty()) {
            return
        }
        stopMessListeners()
        listeningMessId = messId
        listeningUid = uid

        val messRef = db.collection("messes").document(messId)

        // 1. Live Mess document
        activeListeners.add(
            messRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, "messes/$messId")
                    return@addSnapshotListener
                }
                val mess = snapshot?.toObject(Mess::class.java)?.copy(id = snapshot.id)
                if (mess != null) {
                    _currentMess.value = mess
                    val existingProf = _currentUserProfile.value
                    if (existingProf != null && existingProf.uid == uid) {
                        val isAdminNow = mess.ownerUid == uid || uid in mess.adminUids
                        val selfMemberRole = _members.value.firstOrNull { it.uid == uid }?.role
                        val reconciledRole = if (isAdminNow) "ADMIN" else (selfMemberRole ?: existingProf.role)
                        if (reconciledRole != existingProf.role) {
                            val updatedProf = existingProf.copy(role = reconciledRole)
                            _currentUserProfile.value = updatedProf
                            persistCacheIfPossible(mess, updatedProf)
                        }
                    }
                    syncMealReminders()
                    _isOffline.value = false
                }
            }
        )

        // 2. Live self-member status listener (ensures PENDING -> ACTIVE/REJECTED & role updates sync immediately)
        activeListeners.add(
            messRef.collection("members").document(uid).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, "messes/$messId/members/$uid")
                    return@addSnapshotListener
                }
                val member = snapshot?.toObject(MessMember::class.java)
                if (member != null && member.uid == uid) {
                    val liveMess = _currentMess.value
                    val isAdminByMess = liveMess != null && (liveMess.ownerUid == uid || uid in liveMess.adminUids)
                    val effectiveRole = if (isAdminByMess) "ADMIN" else member.role
                    val existingProf = _currentUserProfile.value
                    val baseProfile = if (existingProf != null && existingProf.uid == uid) {
                        existingProf
                    } else {
                        UserProfile(
                            uid = member.uid,
                            fullName = member.name,
                            email = member.email,
                            phone = member.phone,
                            address = member.address,
                            idDocType = member.idDocType,
                            idDocNumber = member.idDocNumber,
                            photoUrl = member.photoUrl,
                            currentMessId = messId
                        )
                    }
                    val updatedProf = baseProfile.copy(
                        fullName = member.name.takeIf { it.isNotBlank() } ?: baseProfile.fullName,
                        phone = member.phone.takeIf { it.isNotBlank() } ?: baseProfile.phone,
                        photoUrl = member.photoUrl?.takeIf { it.isNotBlank() } ?: baseProfile.photoUrl,
                        role = effectiveRole,
                        status = member.status,
                        rejectionReason = member.rejectionReason,
                        currentMessId = messId
                    )
                    _currentUserProfile.value = updatedProf
                    persistCacheIfPossible(liveMess, updatedProf)
                    syncMealReminders()
                }
            }
        )

        // 3. Members subcollection (bounded to memberUids)
        activeListeners.add(
            messRef.collection("members")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/members")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _members.value = snapshot.documents.mapNotNull { it.toObject(MessMember::class.java) }
                        syncMealReminders()
                    }
                }
        )

        // 4. Meals subcollection
        activeListeners.add(
            messRef.collection("meals")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/meals")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _meals.value = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(MealEntry::class.java)?.copy(id = doc.id)
                        }
                        syncMealReminders()
                    }
                }
        )

        // 5. Expenses subcollection
        activeListeners.add(
            messRef.collection("expenses")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/expenses")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _expenses.value = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(MarketExpense::class.java)?.copy(id = doc.id)
                        }
                    }
                }
        )

        // 6. Deposits subcollection
        activeListeners.add(
            messRef.collection("deposits")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/deposits")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _deposits.value = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(Deposit::class.java)?.copy(id = doc.id)
                        }
                    }
                }
        )

        // 7. Notices subcollection + Real-time Android System Notification delivery
        activeListeners.add(
            messRef.collection("notices")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/notices")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val parsed = snapshot.documents
                            .mapNotNull { doc -> doc.toObject(Notice::class.java)?.copy(id = doc.id) }
                            .sortedByDescending { it.timestamp }
                        _notices.value = parsed

                        val ctx = appContext
                        val cache = sessionCache
                        if (ctx != null && cache != null) {
                            if (!cache.isNoticesSeeded(uid, messId)) {
                                val existingIds = parsed.map { it.id }.filter { it.isNotBlank() }
                                if (existingIds.isNotEmpty()) {
                                    cache.markNoticesSeen(uid, messId, existingIds)
                                } else {
                                    cache.setNoticesSeeded(uid, messId)
                                }
                            } else {
                                val seenIds = cache.loadSeenNoticeIds(uid, messId)
                                val unseenNotices = parsed
                                    .filter { n ->
                                        n.id.isNotBlank() &&
                                            !seenIds.contains(n.id) &&
                                            (n.notifyAdmin || n.authorUid != uid) &&
                                            !recentlyPublishedNoticeIds.contains(n.id)
                                    }
                                    .sortedBy { it.timestamp }

                                if (unseenNotices.isNotEmpty()) {
                                    val currentMessName = _currentMess.value?.name.orEmpty()
                                    val newlyNotifiedIds = mutableListOf<String>()
                                    unseenNotices.forEach { notice ->
                                        NoticeNotificationHelper.showNoticeNotification(
                                            context = ctx,
                                            messName = currentMessName,
                                            notice = notice
                                        )
                                        newlyNotifiedIds.add(notice.id)
                                    }
                                    cache.markNoticesSeen(uid, messId, newlyNotifiedIds)
                                }
                            }
                        }
                    }
                }
        )
        appContext?.let { NoticeSyncWorker.schedule(it) }

        // 8. Audit Logs subcollection
        activeListeners.add(
            messRef.collection("auditLogs")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/auditLogs")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _auditLogs.value = snapshot.documents
                            .mapNotNull { doc -> doc.toObject(AuditLog::class.java)?.copy(id = doc.id) }
                            .sortedByDescending { it.timestamp }
                    }
                }
        )

        // 9. Backups subcollection (only owner reads backups)
        if (_currentMess.value?.ownerUid == uid || _currentUserProfile.value?.role == "ADMIN") {
            activeListeners.add(
                messRef.collection("backups")
                    .whereEqualTo("ownerUid", uid)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            handleFirestoreError(error, OperationType.LIST, "messes/$messId/backups")
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            _backups.value = snapshot.documents
                                .mapNotNull { doc -> doc.toObject(BackupRecord::class.java)?.copy(id = doc.id) }
                                .sortedByDescending { it.timestamp }
                        }
                    }
            )
        }

        // 10. Meal Off Requests subcollection
        activeListeners.add(
            messRef.collection("mealOffRequests")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/mealOffRequests")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _mealOffRequests.value = snapshot.documents
                            .mapNotNull { doc -> doc.toObject(MealOffRequest::class.java)?.copy(id = doc.id) }
                            .sortedByDescending { it.createdAt }
                        syncMealReminders()
                    }
                }
        )

        // 11. Leave Requests subcollection
        activeListeners.add(
            messRef.collection("leaveRequests")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/leaveRequests")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _leaveRequests.value = snapshot.documents
                            .mapNotNull { doc -> doc.toObject(LeaveRequest::class.java)?.copy(id = doc.id) }
                            .sortedByDescending { it.createdAt }
                    }
                }
        )

        // 12. Bazar Roster subcollection
        activeListeners.add(
            messRef.collection("bazarRoster")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/bazarRoster")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _bazarRoster.value = snapshot.documents
                            .mapNotNull { doc -> doc.toObject(BazarDuty::class.java)?.copy(id = doc.id) }
                            .sortedBy { it.date }
                    }
                }
        )

        // 13. Cycle Carry-Forward Adjustments subcollection
        activeListeners.add(
            messRef.collection("cycleAdjustments")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "messes/$messId/cycleAdjustments")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _cycleAdjustments.value = snapshot.documents
                            .mapNotNull { doc -> doc.toObject(CycleAdjustment::class.java)?.copy(id = doc.id) }
                    }
                }
        )

        syncMealReminders()
    }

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
        var currentPath = "messes"
        return try {
            val uid = requireUserId()
            val messId = "MESS_" + UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
            val secretKey = generateSecretKey()
            val now = System.currentTimeMillis()
            val resolvedPhotoUrl = photoUrl?.takeIf { it.isNotBlank() } ?: auth.currentUser?.photoUrl?.toString()
            val memberUids = listOf(uid)

            val mess = Mess(
                id = messId,
                name = messName.trim(),
                address = messAddress.trim(),
                ownerUid = uid,
                ownerName = adminName.trim(),
                ownerEmail = adminEmail.trim(),
                secretKey = secretKey,
                secretKeyEnabled = true,
                memberLimit = memberLimit.coerceIn(1, 100),
                openingFundBalance = openingFund,
                status = "ACTIVE",
                createdAt = now,
                memberUids = memberUids
            )

            val adminProfile = UserProfile(
                uid = uid,
                fullName = adminName.trim(),
                email = adminEmail.trim(),
                phone = adminPhone.trim(),
                photoUrl = resolvedPhotoUrl,
                currentMessId = messId,
                role = "ADMIN",
                status = "ACTIVE",
                createdAt = now
            )

            val adminMember = MessMember(
                uid = uid,
                messId = messId,
                name = adminName.trim(),
                email = adminEmail.trim(),
                phone = adminPhone.trim(),
                photoUrl = resolvedPhotoUrl,
                role = "ADMIN",
                status = "ACTIVE",
                joiningDate = now,
                ownerUid = uid,
                memberUids = memberUids
            )

            // 1. Write /messes/{messId} first so exists(/messes/{messId}) passes for subcollection writes
            currentPath = "messes/$messId"
            val messPayload = cleanMap(
                "name" to mess.name,
                "address" to mess.address,
                "ownerUid" to mess.ownerUid,
                "ownerName" to mess.ownerName,
                "ownerEmail" to mess.ownerEmail,
                "secretKey" to mess.secretKey,
                "secretKeyExpiry" to mess.secretKeyExpiry,
                "secretKeyEnabled" to mess.secretKeyEnabled,
                "memberLimit" to mess.memberLimit,
                "status" to mess.status,
                "openingFundBalance" to mess.openingFundBalance,
                "monthStartDay" to mess.monthStartDay,
                "memberUids" to memberUids,
                "adminUids" to mess.adminUids,
                "mealCountPerDay" to mess.mealCountPerDay,
                "enabledMealSlots" to mess.enabledMealSlots,
                "customMealName" to mess.customMealName,
                "allowMemberSelfMeal" to mess.allowMemberSelfMeal,
                "createdAt" to mess.createdAt,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(messId).set(messPayload).await()

            // 2. Write /messInvites/{secretKey}
            currentPath = "messInvites/$secretKey"
            val invitePayload = cleanMap(
                "messId" to messId,
                "messName" to mess.name,
                "ownerUid" to uid,
                "ownerEmail" to mess.ownerEmail,
                "secretKey" to secretKey,
                "secretKeyEnabled" to true,
                "memberLimit" to mess.memberLimit,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messInvites").document(secretKey).set(invitePayload).await()

            // 3. Write /users/{uid}
            currentPath = "users/$uid"
            val profilePayload = cleanMap(
                "uid" to adminProfile.uid,
                "fullName" to adminProfile.fullName,
                "email" to adminProfile.email,
                "phone" to adminProfile.phone.takeIf { it.isNotBlank() },
                "photoUrl" to adminProfile.photoUrl,
                "currentMessId" to messId,
                "role" to adminProfile.role,
                "status" to adminProfile.status,
                "createdAt" to adminProfile.createdAt,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(profilePayload).await()

            // 4. Write /messes/{messId}/members/{uid}
            currentPath = "messes/$messId/members/$uid"
            val memberPayload = cleanMap(
                "uid" to adminMember.uid,
                "messId" to messId,
                "ownerUid" to uid,
                "memberUids" to memberUids,
                "name" to adminMember.name,
                "email" to adminMember.email,
                "phone" to adminMember.phone.takeIf { it.isNotBlank() },
                "photoUrl" to adminMember.photoUrl,
                "role" to adminMember.role,
                "status" to adminMember.status,
                "joiningDate" to adminMember.joiningDate,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(messId).collection("members").document(uid).set(memberPayload).await()

            // Update local reactive state & start listeners
            _currentMess.value = mess
            _currentUserProfile.value = adminProfile
            persistCacheIfPossible(mess, adminProfile)
            _members.value = listOf(adminMember)
            _roles.value = defaultRoles()
            _isOffline.value = false

            logAudit(
                messId = messId,
                action = "CREATE_MESS",
                module = "MESS",
                targetId = messId,
                newValues = mess.name,
                reason = "Mess created"
            )

            startMessListeners(messId, uid)
            Result.success(mess)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    // --- Search & Join Mess via /messInvites/{secretKey} ---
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
        var currentPath = "messInvites"
        return try {
            val uid = requireUserId()
            val cleanKey = secretKey.trim().uppercase()
            val cleanId = identifier.trim()
            val now = System.currentTimeMillis()
            val resolvedPhotoUrl = photoUrl?.takeIf { it.isNotBlank() } ?: auth.currentUser?.photoUrl?.toString()

            // Lookup exact invite doc by secretKey
            currentPath = "messInvites/$cleanKey"
            val inviteSnap = db.collection("messInvites").document(cleanKey).get().await()
            val invite = inviteSnap.toObject(MessInvite::class.java)
                ?: return Result.failure(Exception("Invalid Secret Key or Mess not found. Please verify with your Mess Admin."))

            if (!invite.secretKeyEnabled) {
                return Result.failure(Exception("Secret Key has been disabled by Mess Admin."))
            }

            if (cleanId.isNotBlank() &&
                !invite.messName.equals(cleanId, ignoreCase = true) &&
                !(invite.ownerEmail ?: "").equals(cleanId, ignoreCase = true)
            ) {
                return Result.failure(Exception("Mess Name or Admin Gmail does not match this Secret Key."))
            }

            val messId = invite.messId
            val ownerUid = invite.ownerUid
            val memberUids = listOf(ownerUid, uid).distinct()

            val member = MessMember(
                uid = uid,
                messId = messId,
                name = name.trim(),
                email = email.trim(),
                phone = phone.trim(),
                address = address.trim(),
                idDocType = idType,
                idDocNumber = idNumber.trim(),
                photoUrl = resolvedPhotoUrl,
                role = "MEMBER",
                status = "PENDING",
                joiningDate = now,
                ownerUid = ownerUid,
                memberUids = memberUids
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
                currentMessId = messId,
                role = "MEMBER",
                status = "PENDING",
                createdAt = now
            )

            // 1. Write /users/{uid}
            currentPath = "users/$uid"
            val profilePayload = cleanMap(
                "uid" to profile.uid,
                "fullName" to profile.fullName,
                "email" to profile.email,
                "phone" to profile.phone.takeIf { it.isNotBlank() },
                "address" to profile.address.takeIf { it.isNotBlank() },
                "idDocType" to profile.idDocType.takeIf { it.isNotBlank() },
                "idDocNumber" to profile.idDocNumber.takeIf { it.isNotBlank() },
                "photoUrl" to profile.photoUrl,
                "currentMessId" to messId,
                "role" to profile.role,
                "status" to profile.status,
                "createdAt" to profile.createdAt,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(profilePayload).await()

            // 2. Write /messes/{messId}/members/{uid} as PENDING MEMBER
            currentPath = "messes/$messId/members/$uid"
            val memberPayload = cleanMap(
                "uid" to member.uid,
                "messId" to messId,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "name" to member.name,
                "email" to member.email,
                "phone" to member.phone.takeIf { it.isNotBlank() },
                "address" to member.address.takeIf { it.isNotBlank() },
                "idDocType" to member.idDocType.takeIf { it.isNotBlank() },
                "idDocNumber" to member.idDocNumber.takeIf { it.isNotBlank() },
                "photoUrl" to member.photoUrl,
                "role" to "MEMBER",
                "status" to "PENDING",
                "joiningDate" to member.joiningDate,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(messId).collection("members").document(uid).set(memberPayload).await()

            _currentUserProfile.value = profile
            val joinMessStub = Mess(
                id = messId,
                name = invite.messName,
                ownerUid = ownerUid,
                ownerEmail = invite.ownerEmail ?: "",
                secretKey = cleanKey,
                secretKeyEnabled = invite.secretKeyEnabled,
                memberLimit = invite.memberLimit
            )
            _currentMess.value = joinMessStub
            persistCacheIfPossible(joinMessStub, profile)

            logAudit(
                messId = messId,
                action = "JOIN_REQUEST",
                module = "MEMBER",
                targetId = uid,
                newValues = "Applicant: $name ($email)",
                reason = "Submitted Join Request with Secret Key",
                overrideOwnerUid = ownerUid,
                overrideMemberUids = memberUids
            )

            startMessListeners(messId, uid)
            Result.success("Join request submitted successfully! Awaiting Admin approval.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePhoto(photoUrl: String) {
        val current = _currentUserProfile.value ?: return
        val uid = getCurrentUid() ?: return
        val safePhoto = photoUrl.trim().takeIf { it.isNotBlank() && it.length <= 65536 } ?: return
        val updated = current.copy(photoUrl = safePhoto)
        _currentUserProfile.value = updated

        val list = _members.value.toMutableList()
        val index = list.indexOfFirst { it.uid == uid }
        if (index != -1) {
            list[index] = list[index].copy(photoUrl = safePhoto)
            _members.value = list
        }
        persistCacheIfPossible(_currentMess.value, updated)

        try {
            db.collection("users").document(uid)
                .update(cleanMap("photoUrl" to safePhoto, "serverUpdatedAt" to FieldValue.serverTimestamp()))
                .await()
            _currentMess.value?.id?.let { messId ->
                db.collection("messes").document(messId).collection("members").document(uid)
                    .update(cleanMap("photoUrl" to safePhoto, "serverUpdatedAt" to FieldValue.serverTimestamp()))
                    .await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    suspend fun updateProfileDetails(
        fullName: String,
        phone: String,
        messName: String? = null
    ): Result<Unit> {
        val cleanName = fullName.trim()
        val cleanPhone = phone.trim()
        val cleanMessName = messName?.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Name cannot be empty"))
        }
        if (cleanName.length > 120) {
            return Result.failure(IllegalArgumentException("Name must be 120 characters or less"))
        }
        if (cleanPhone.length > 32) {
            return Result.failure(IllegalArgumentException("Phone number is too long"))
        }
        if (cleanMessName != null) {
            if (cleanMessName.isBlank()) {
                return Result.failure(IllegalArgumentException("Mess name cannot be empty"))
            }
            if (cleanMessName.length > 120) {
                return Result.failure(IllegalArgumentException("Mess name must be 120 characters or less"))
            }
        }

        val uid = getCurrentUid() ?: return Result.failure(IllegalStateException("Please sign in first"))
        val current = _currentUserProfile.value
        val currentMessVal = _currentMess.value
        val isPrimaryOwner = currentMessVal?.ownerUid == uid && currentMessVal.id.isNotBlank()
        val isAdminUser = currentMessVal != null && currentMessVal.id.isNotBlank() &&
            (isPrimaryOwner || uid in currentMessVal.adminUids || current?.role == "ADMIN")

        val updatedProfile = current?.copy(fullName = cleanName, phone = cleanPhone)
        if (updatedProfile != null) {
            _currentUserProfile.value = updatedProfile
        }

        val list = _members.value.toMutableList()
        val index = list.indexOfFirst { it.uid == uid }
        if (index != -1) {
            list[index] = list[index].copy(name = cleanName, phone = cleanPhone)
            _members.value = list
        }

        val updatedMess = if (isAdminUser && currentMessVal != null) {
            currentMessVal.copy(
                name = cleanMessName ?: currentMessVal.name,
                ownerName = if (isPrimaryOwner) cleanName else currentMessVal.ownerName
            ).also { _currentMess.value = it }
        } else {
            currentMessVal
        }
        persistCacheIfPossible(updatedMess, updatedProfile)

        var currentPath = "users/$uid"
        return try {
            val phoneFieldValue: Any = cleanPhone.ifBlank { FieldValue.delete() }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "fullName" to cleanName,
                        "phone" to phoneFieldValue,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            val messId = currentMessVal?.id?.takeIf { it.isNotBlank() }
                ?: current?.currentMessId?.takeIf { it.isNotBlank() }
            if (messId != null) {
                currentPath = "messes/$messId/members/$uid"
                db.collection("messes").document(messId).collection("members").document(uid)
                    .update(
                        mapOf(
                            "name" to cleanName,
                            "phone" to phoneFieldValue,
                            "serverUpdatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }

            if (isAdminUser && currentMessVal != null && (isPrimaryOwner || !cleanMessName.isNullOrBlank())) {
                currentPath = "messes/${currentMessVal.id}"
                val messUpdates = mutableMapOf<String, Any>(
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
                if (isPrimaryOwner) {
                    messUpdates["ownerName"] = cleanName
                }
                if (!cleanMessName.isNullOrBlank()) {
                    messUpdates["name"] = cleanMessName
                }
                db.collection("messes").document(currentMessVal.id)
                    .update(messUpdates)
                    .await()

                if (!cleanMessName.isNullOrBlank() && currentMessVal.secretKey.isNotBlank()) {
                    try {
                        db.collection("messInvites").document(currentMessVal.secretKey)
                            .update(
                                mapOf(
                                    "messName" to cleanMessName,
                                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            .await()
                    } catch (_: Exception) {
                        // Ignore if invite record doesn't exist or was disabled
                    }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    // --- Member Management ---
    suspend fun updateMemberStatus(memberUid: String, newStatus: String, reason: String? = null): Result<Unit> {
        val prevMembers = _members.value
        val prevMess = _currentMess.value
        return try {
            val mess = ensureActiveMess()
            val messId = mess.id
            val ownerUid = mess.ownerUid.ifBlank {
                return Result.failure(IllegalStateException("Mess owner information missing."))
            }
            val messRef = db.collection("messes").document(messId)

            val targetMember = prevMembers.firstOrNull { it.uid == memberUid }
            val isOfflineMember = targetMember?.isOffline == true || memberUid.startsWith("MEM_")

            val nowMillis = System.currentTimeMillis()
            val isDepartureStatus = newStatus == "LEFT" || newStatus == "SUSPENDED"
            val list = prevMembers.toMutableList()
            val index = list.indexOfFirst { it.uid == memberUid }
            if (index != -1) {
                val currentMemberUids = mess.memberUids.toMutableSet().apply { add(ownerUid) }
                if (!isOfflineMember) {
                    if (newStatus == "ACTIVE") {
                        currentMemberUids.add(memberUid)
                    } else if (newStatus == "REJECTED" || isDepartureStatus) {
                        if (memberUid != ownerUid) currentMemberUids.remove(memberUid)
                    }
                }
                val updatedMemberUids = currentMemberUids.toList()
                val localDocMemberUids = when {
                    isOfflineMember -> updatedMemberUids
                    newStatus == "ACTIVE" -> updatedMemberUids
                    isDepartureStatus -> (updatedMemberUids + ownerUid).filter { it != memberUid }.distinct()
                        .ifEmpty { listOf(ownerUid) }
                    else -> listOf(ownerUid, memberUid).distinct()
                }

                list[index] = list[index].copy(
                    status = newStatus,
                    rejectionReason = reason,
                    leftAt = if (isDepartureStatus) nowMillis else if (newStatus == "ACTIVE") null else list[index].leftAt,
                    memberUids = localDocMemberUids
                )
                _members.value = list
                _currentMess.value = mess.copy(memberUids = updatedMemberUids)
            }

            val resolvedActiveUids = resolveMemberUids(ownerUid)
            val activeMembersOnly = (resolvedActiveUids + ownerUid).filter { it != memberUid }.distinct()
                .ifEmpty { listOf(ownerUid) }
            val memberDocUpdate = cleanMap(
                "status" to newStatus,
                "rejectionReason" to reason,
                "leftAt" to if (isDepartureStatus) nowMillis else null,
                "memberUids" to when {
                    isOfflineMember -> resolvedActiveUids
                    newStatus == "ACTIVE" -> (resolvedActiveUids + memberUid).distinct()
                    isDepartureStatus -> activeMembersOnly
                    else -> listOf(ownerUid, memberUid).distinct()
                },
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            ).toMutableMap()
            if (newStatus == "ACTIVE") {
                memberDocUpdate["leftAt"] = FieldValue.delete()
            }
            messRef.collection("members").document(memberUid).update(memberDocUpdate).await()

            if (!isOfflineMember) {
                val arrayOp = if (newStatus == "ACTIVE") {
                    FieldValue.arrayUnion(memberUid)
                } else {
                    FieldValue.arrayRemove(memberUid)
                }
                val tsUpdate = mapOf(
                    "memberUids" to arrayOp,
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
                messRef.update(tsUpdate).await()

                // Propagate access visibility to subcollections (excluding immutable auditLogs)
                // Always constrain list queries by memberUids == ownerUid to satisfy Firestore rules
                for (colName in listOf("members", "meals", "expenses", "deposits", "notices", "mealOffRequests", "leaveRequests", "bazarRoster", "cycleAdjustments")) {
                    val snap = messRef.collection(colName)
                        .whereArrayContains("memberUids", ownerUid)
                        .get()
                        .await()
                    if (!snap.isEmpty) {
                        val batch = db.batch()
                        var hasWrites = false
                        snap.documents.forEach { doc ->
                            val skipDepartedMemberSelfDoc = colName == "members" && doc.id == memberUid && isDepartureStatus
                            if (!skipDepartedMemberSelfDoc) {
                                batch.update(doc.reference, tsUpdate)
                                hasWrites = true
                            }
                        }
                        if (hasWrites) {
                            batch.commit().await()
                        }
                    }
                }
            }

            logAudit(
                messId = messId,
                action = "MEMBER_$newStatus",
                module = "MEMBER",
                targetId = memberUid,
                reason = reason ?: "Admin updated status to $newStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _members.value = prevMembers
            _currentMess.value = prevMess
            val messId = prevMess?.id ?: "unknown"
            handleFirestoreError(e, OperationType.UPDATE, "messes/$messId/members/$memberUid")
            Result.failure(toFriendlyFirestoreException(e, "Failed to update member status"))
        }
    }

    suspend fun removeMember(memberUid: String, reason: String): Result<Unit> {
        return updateMemberStatus(memberUid, "LEFT", reason)
    }

    // --- Admin Manual / Offline Member Creation (No Gmail or Code Required) ---
    suspend fun addManualMember(
        name: String,
        phone: String = "",
        address: String = "",
        idDocType: String = "National ID",
        idDocNumber: String = "",
        photoUrl: String? = null,
        openingDeposit: Double = 0.0
    ): Result<MessMember> {
        val prevMembers = _members.value
        var currentPath = "messes"
        return try {
            val uid = requireUserId()
            val mess = ensureActiveMess()
            val isAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdminUser) {
                return Result.failure(IllegalStateException("Only Mess Admins can add manual members."))
            }
            val cleanName = name.trim().take(120)
            if (cleanName.isBlank()) {
                return Result.failure(IllegalArgumentException("Please enter member name."))
            }
            if (openingDeposit < 0.0 || !openingDeposit.isFinite() || openingDeposit > 10_000_000.0) {
                return Result.failure(IllegalArgumentException("Enter a valid opening deposit amount."))
            }
            val activeCount = prevMembers.count { it.status == "ACTIVE" }
            if (activeCount >= mess.memberLimit) {
                return Result.failure(IllegalStateException("Mess member limit (${mess.memberLimit}) reached."))
            }

            val ownerUid = mess.ownerUid
            val memberUids = resolveMemberUids(ownerUid)
            val memberUid = "MEM_" + UUID.randomUUID().toString().replace("-", "").take(10).uppercase(Locale.US)
            val now = System.currentTimeMillis()
            val cleanPhone = phone.trim().take(32)
            val cleanAddr = address.trim().take(300)
            val cleanDocType = idDocType.trim().ifBlank { "National ID" }.take(80)
            val cleanDocNum = idDocNumber.trim().take(80)
            val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(65535)

            val newMember = MessMember(
                uid = memberUid,
                messId = mess.id,
                name = cleanName,
                email = "",
                phone = cleanPhone,
                address = cleanAddr,
                idDocType = cleanDocType,
                idDocNumber = cleanDocNum,
                photoUrl = cleanPhoto,
                role = "MEMBER",
                status = "ACTIVE",
                isOffline = true,
                joiningDate = now,
                ownerUid = ownerUid,
                memberUids = memberUids
            )
            _members.value = prevMembers + newMember

            currentPath = "messes/${mess.id}/members/$memberUid"
            val payload = cleanMap(
                "uid" to memberUid,
                "messId" to mess.id,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "name" to cleanName,
                "phone" to cleanPhone.takeIf { it.isNotBlank() },
                "address" to cleanAddr.takeIf { it.isNotBlank() },
                "idDocType" to cleanDocType,
                "idDocNumber" to cleanDocNum.takeIf { it.isNotBlank() },
                "photoUrl" to cleanPhoto,
                "role" to "MEMBER",
                "status" to "ACTIVE",
                "isOffline" to true,
                "joiningDate" to now,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(mess.id)
                .collection("members").document(memberUid)
                .set(payload)
                .await()

            if (openingDeposit > 0.0) {
                val actorName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() } ?: "Admin"
                addDeposit(
                    Deposit(
                        messId = mess.id,
                        memberUid = memberUid,
                        memberName = cleanName,
                        amount = openingDeposit,
                        date = MessDateHelper.currentMessDateIso(),
                        description = "Opening Deposit",
                        recordedBy = actorName
                    )
                )
            }

            logAudit(
                messId = mess.id,
                action = "ADD_MANUAL_MEMBER",
                module = "MEMBER",
                targetId = memberUid,
                newValues = cleanName,
                reason = "Offline member added by Admin"
            )
            Result.success(newMember)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _members.value = prevMembers
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to add member"))
        }
    }

    suspend fun updateManualMember(
        memberUid: String,
        name: String,
        phone: String = "",
        address: String = "",
        idDocType: String = "National ID",
        idDocNumber: String = "",
        photoUrl: String? = null
    ): Result<Unit> {
        val prevMembers = _members.value
        var currentPath = "messes"
        return try {
            val uid = requireUserId()
            val mess = ensureActiveMess()
            val isAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdminUser) {
                return Result.failure(IllegalStateException("Only Mess Admins can edit member details."))
            }
            val cleanName = name.trim().take(120)
            if (cleanName.isBlank()) {
                return Result.failure(IllegalArgumentException("Please enter member name."))
            }
            val cleanPhone = phone.trim().take(32)
            val cleanAddr = address.trim().take(300)
            val cleanDocType = idDocType.trim().ifBlank { "National ID" }.take(80)
            val cleanDocNum = idDocNumber.trim().take(80)
            val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(65535)

            _members.value = prevMembers.map { m ->
                if (m.uid == memberUid) {
                    m.copy(
                        name = cleanName,
                        phone = cleanPhone,
                        address = cleanAddr,
                        idDocType = cleanDocType,
                        idDocNumber = cleanDocNum,
                        photoUrl = cleanPhoto ?: m.photoUrl
                    )
                } else {
                    m
                }
            }

            currentPath = "messes/${mess.id}/members/$memberUid"
            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "phone" to cleanPhone.ifBlank { FieldValue.delete() },
                "address" to cleanAddr.ifBlank { FieldValue.delete() },
                "idDocType" to cleanDocType,
                "idDocNumber" to cleanDocNum.ifBlank { FieldValue.delete() },
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhoto != null) {
                updates["photoUrl"] = cleanPhoto
            }
            db.collection("messes").document(mess.id)
                .collection("members").document(memberUid)
                .update(updates)
                .await()

            logAudit(
                messId = mess.id,
                action = "UPDATE_MANUAL_MEMBER",
                module = "MEMBER",
                targetId = memberUid,
                newValues = cleanName,
                reason = "Admin updated member details"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _members.value = prevMembers
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to update member details"))
        }
    }

    // --- Mess Management (Meal System & Cycle Schedule Configuration) ---
    suspend fun updateMealSystem(
        mealCountPerDay: Int,
        enabledMealSlots: List<String>,
        customMealName: String,
        cycleStartDate: String = "",
        cycleEndDate: String = "",
        allowMemberSelfMeal: Boolean = _currentMess.value?.allowMemberSelfMeal ?: true,
        lowFundAlertEnabled: Boolean = _currentMess.value?.lowFundAlertEnabled ?: true,
        lowFundThreshold: Double = _currentMess.value?.lowFundThreshold ?: 1000.0,
        mealCutoffEnabled: Boolean = _currentMess.value?.mealCutoffEnabled ?: false,
        breakfastCutoffHour: Int = _currentMess.value?.breakfastCutoffHour ?: 7,
        lunchCutoffHour: Int = _currentMess.value?.lunchCutoffHour ?: 11,
        dinnerCutoffHour: Int = _currentMess.value?.dinnerCutoffHour ?: 17,
        customCutoffHour: Int = _currentMess.value?.customCutoffHour ?: 15
    ): Result<Unit> {
        val uid = getCurrentUid() ?: return Result.failure(IllegalStateException("Please sign in first"))
        val mess = _currentMess.value ?: return Result.failure(IllegalStateException("No active mess found"))
        val allowedSlots = listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM")
        val sanitizedSlots = enabledMealSlots.filter { it in allowedSlots }.distinct().ifEmpty { listOf("LUNCH", "DINNER") }
        val sanitizedCount = mealCountPerDay.coerceIn(1, 4)
        val sanitizedCustomName = customMealName.trim().take(60)
        val cleanStart = cycleStartDate.trim()
        val cleanEnd = cycleEndDate.trim()
        if (cleanStart.isNotBlank() || cleanEnd.isNotBlank()) {
            if (!com.example.util.MessDateHelper.isValidIsoDate(cleanStart) ||
                !com.example.util.MessDateHelper.isValidIsoDate(cleanEnd) ||
                cleanEnd < cleanStart
            ) {
                return Result.failure(IllegalArgumentException("End date must be on or after start date"))
            }
        }
        val derivedStartDay = com.example.util.MessDateHelper.parseIsoCalendar(cleanStart)
            ?.get(java.util.Calendar.DAY_OF_MONTH)
            ?: 1
        val cleanThreshold = if (lowFundThreshold.isFinite()) lowFundThreshold.coerceIn(0.0, 10_000_000.0) else 1000.0
        val cleanBreakfastCutoff = breakfastCutoffHour.coerceIn(0, 23)
        val cleanLunchCutoff = lunchCutoffHour.coerceIn(0, 23)
        val cleanDinnerCutoff = dinnerCutoffHour.coerceIn(0, 23)
        val cleanCustomCutoff = customCutoffHour.coerceIn(0, 23)

        val previousMess = mess
        val updatedMess = mess.copy(
            mealCountPerDay = sanitizedCount,
            enabledMealSlots = sanitizedSlots,
            customMealName = sanitizedCustomName,
            cycleStartDate = cleanStart,
            cycleEndDate = cleanEnd,
            monthStartDay = derivedStartDay,
            allowMemberSelfMeal = allowMemberSelfMeal,
            lowFundAlertEnabled = lowFundAlertEnabled,
            lowFundThreshold = cleanThreshold,
            mealCutoffEnabled = mealCutoffEnabled,
            breakfastCutoffHour = cleanBreakfastCutoff,
            lunchCutoffHour = cleanLunchCutoff,
            dinnerCutoffHour = cleanDinnerCutoff,
            customCutoffHour = cleanCustomCutoff
        )
        _currentMess.value = updatedMess

        val path = "messes/${mess.id}"
        return try {
            db.collection("messes").document(mess.id).update(
                cleanMap(
                    "mealCountPerDay" to sanitizedCount,
                    "enabledMealSlots" to sanitizedSlots,
                    "customMealName" to sanitizedCustomName,
                    "cycleStartDate" to cleanStart,
                    "cycleEndDate" to cleanEnd,
                    "monthStartDay" to derivedStartDay,
                    "allowMemberSelfMeal" to allowMemberSelfMeal,
                    "lowFundAlertEnabled" to lowFundAlertEnabled,
                    "lowFundThreshold" to cleanThreshold,
                    "mealCutoffEnabled" to mealCutoffEnabled,
                    "breakfastCutoffHour" to cleanBreakfastCutoff,
                    "lunchCutoffHour" to cleanLunchCutoff,
                    "dinnerCutoffHour" to cleanDinnerCutoff,
                    "customCutoffHour" to cleanCustomCutoff,
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val cycleNote = if (cleanStart.isNotBlank() && cleanEnd.isNotBlank()) " • $cleanStart–$cleanEnd" else ""
            logAudit(
                messId = mess.id,
                action = "UPDATE_MESS_MANAGEMENT",
                module = "MESS",
                targetId = mess.id,
                newValues = "$sanitizedCount meals/day$cycleNote",
                reason = "Mess settings updated"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _currentMess.value = previousMess
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Maintain: Roles (Co-Admin / Cashier / Member) & Ownership Transfer ---
    suspend fun assignMemberRole(targetUid: String, newRole: String): Result<Unit> {
        val callerUid = getCurrentUid() ?: return Result.failure(IllegalStateException("Please sign in first"))
        val mess = _currentMess.value ?: return Result.failure(IllegalStateException("No active mess found"))
        val cleanRole = newRole.trim().uppercase(Locale.US)
        if (cleanRole !in listOf("ADMIN", "CASHIER", "MEMBER")) {
            return Result.failure(IllegalArgumentException("Unsupported role: $newRole"))
        }
        if (targetUid == mess.ownerUid && cleanRole != "ADMIN") {
            return Result.failure(IllegalStateException("Transfer primary admin ownership before changing the primary admin's role."))
        }
        val targetMember = _members.value.firstOrNull { it.uid == targetUid && it.status == "ACTIVE" }
            ?: return Result.failure(IllegalStateException("Selected member is not active."))

        val updatedAdminUids = if (cleanRole == "ADMIN") {
            if (targetUid == mess.ownerUid) mess.adminUids else (mess.adminUids + targetUid).distinct()
        } else {
            mess.adminUids.filter { it != targetUid }
        }

        val prevMembers = _members.value
        val prevMess = mess
        val prevProfile = _currentUserProfile.value

        _members.value = prevMembers.map { m -> if (m.uid == targetUid) m.copy(role = cleanRole) else m }
        val nextMess = mess.copy(adminUids = updatedAdminUids)
        _currentMess.value = nextMess
        if (targetUid == callerUid && prevProfile != null) {
            val nextProf = prevProfile.copy(role = cleanRole)
            _currentUserProfile.value = nextProf
            persistCacheIfPossible(nextMess, nextProf)
        }

        val messRef = db.collection("messes").document(mess.id)
        return try {
            messRef.collection("members").document(targetUid).update(
                cleanMap(
                    "role" to cleanRole,
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            messRef.update(
                cleanMap(
                    "adminUids" to updatedAdminUids,
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (targetUid == callerUid) {
                db.collection("users").document(callerUid).update(
                    cleanMap(
                        "role" to cleanRole,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAudit(
                messId = mess.id,
                action = "ASSIGN_ROLE",
                module = "MEMBER",
                targetId = targetUid,
                previousValues = "Role: ${targetMember.role}",
                newValues = "Role: $cleanRole (${targetMember.name})",
                reason = "Admin updated member role"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _members.value = prevMembers
            _currentMess.value = prevMess
            _currentUserProfile.value = prevProfile
            handleFirestoreError(e, OperationType.UPDATE, "messes/${mess.id}/members/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun transferAdminOwnership(targetUid: String): Result<Unit> {
        val callerUid = getCurrentUid() ?: return Result.failure(IllegalStateException("Please sign in first"))
        val mess = _currentMess.value ?: return Result.failure(IllegalStateException("No active mess found"))
        if (mess.ownerUid != callerUid) {
            return Result.failure(IllegalStateException("Only the primary Mess Admin can transfer ownership."))
        }
        if (targetUid == callerUid) {
            return Result.failure(IllegalArgumentException("You are already the primary Mess Admin."))
        }
        val targetMember = _members.value.firstOrNull { it.uid == targetUid && it.status == "ACTIVE" }
            ?: return Result.failure(IllegalStateException("Select an active member to promote."))

        val messRef = db.collection("messes").document(mess.id)
        val newAdminUids = mess.adminUids.filter { it != callerUid && it != targetUid }
        val prevMess = mess
        val prevMembers = _members.value
        val prevProfile = _currentUserProfile.value

        return try {
            // 1. Log audit while current caller is still mess ownerUid
            logAudit(
                messId = mess.id,
                action = "TRANSFER_ADMIN_OWNERSHIP",
                module = "MESS",
                targetId = targetUid,
                previousValues = "Owner: ${mess.ownerName}",
                newValues = "Owner: ${targetMember.name} (${targetMember.email})",
                reason = "Primary admin transferred ownership and became regular member"
            )

            // 2. Propagate new ownerUid to subcollections while resource.data.ownerUid == callerUid
            val membersSnap = messRef.collection("members")
                .whereArrayContains("memberUids", callerUid)
                .get()
                .await()
            membersSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    val existingUids = (doc.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: mess.memberUids
                    val nextDocUids = (existingUids + targetUid).distinct()
                    val updates = mutableMapOf<String, Any>(
                        "ownerUid" to targetUid,
                        "memberUids" to nextDocUids,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    if (doc.id == targetUid) updates["role"] = "ADMIN"
                    else if (doc.id == callerUid) updates["role"] = "MEMBER"
                    batch.update(doc.reference, updates)
                }
                batch.commit().await()
            }

            for (colName in listOf("meals", "expenses", "deposits", "notices", "mealOffRequests", "leaveRequests", "bazarRoster", "cycleAdjustments")) {
                val snap = messRef.collection(colName)
                    .whereArrayContains("memberUids", callerUid)
                    .get()
                    .await()
                if (!snap.isEmpty) {
                    snap.documents.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { doc ->
                            val existingUids = (doc.get("memberUids") as? List<*>)
                                ?.mapNotNull { it as? String }
                                ?: mess.memberUids
                            val nextDocUids = (existingUids + targetUid).distinct()
                            batch.update(
                                doc.reference,
                                mapOf(
                                    "ownerUid" to targetUid,
                                    "memberUids" to nextDocUids,
                                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        batch.commit().await()
                    }
                }
            }

            // 3. Update /messInvites/{secretKey} BEFORE changing /messes/{messId}.ownerUid
            if (mess.secretKey.isNotBlank()) {
                try {
                    db.collection("messInvites").document(mess.secretKey).update(
                        cleanMap(
                            "ownerUid" to targetUid,
                            "ownerEmail" to targetMember.email.takeIf { it.isNotBlank() },
                            "serverUpdatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                    // Ignore if invite doc was disabled/deleted
                }
            }

            // 4. Update /messes/{messId} ownerUid, ownerName, ownerEmail, adminUids
            messRef.update(
                cleanMap(
                    "ownerUid" to targetUid,
                    "ownerName" to targetMember.name,
                    "ownerEmail" to targetMember.email.ifBlank { mess.ownerEmail },
                    "adminUids" to newAdminUids,
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 5. Downgrade caller's /users/{callerUid} role to MEMBER
            db.collection("users").document(callerUid).update(
                cleanMap(
                    "role" to "MEMBER",
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 6. Sync local state cleanly so UI transitions Admin -> Member Dashboard immediately
            val nextMess = mess.copy(
                ownerUid = targetUid,
                ownerName = targetMember.name,
                ownerEmail = targetMember.email.ifBlank { mess.ownerEmail },
                adminUids = newAdminUids
            )
            _currentMess.value = nextMess
            _members.value = prevMembers.map { m ->
                when (m.uid) {
                    targetUid -> m.copy(role = "ADMIN", ownerUid = targetUid)
                    callerUid -> m.copy(role = "MEMBER", ownerUid = targetUid)
                    else -> m.copy(ownerUid = targetUid)
                }
            }
            val nextProfile = prevProfile?.copy(role = "MEMBER")
            _currentUserProfile.value = nextProfile
            persistCacheIfPossible(nextMess, nextProfile)

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _currentMess.value = prevMess
            _members.value = prevMembers
            _currentUserProfile.value = prevProfile
            handleFirestoreError(e, OperationType.UPDATE, "messes/${mess.id}")
            Result.failure(e)
        }
    }

    // --- Secret Key Controls ---
    suspend fun regenerateSecretKey(): Result<Unit> {
        val prevMess = _currentMess.value
        return try {
            val mess = ensureActiveMess()
            val ownerUid = mess.ownerUid
            val oldKey = mess.secretKey
            val newKey = generateSecretKey()
            _currentMess.value = mess.copy(secretKey = newKey)

            db.collection("messes").document(mess.id)
                .update(mapOf("secretKey" to newKey, "serverUpdatedAt" to FieldValue.serverTimestamp()))
                .await()
            if (oldKey.isNotBlank()) {
                try {
                    db.collection("messInvites").document(oldKey).delete().await()
                } catch (_: Exception) {}
            }
            val invitePayload = cleanMap(
                "messId" to mess.id,
                "messName" to mess.name,
                "ownerUid" to ownerUid,
                "ownerEmail" to mess.ownerEmail.takeIf { it.isNotBlank() },
                "secretKey" to newKey,
                "secretKeyEnabled" to mess.secretKeyEnabled,
                "memberLimit" to mess.memberLimit,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messInvites").document(newKey).set(invitePayload).await()

            logAudit(
                messId = mess.id,
                action = "REGENERATE_SECRET_KEY",
                module = "SECRET_KEY",
                targetId = mess.id,
                newValues = "Invite key rotated",
                reason = "Invite key regenerated"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _currentMess.value = prevMess
            val messId = prevMess?.id ?: "unknown"
            handleFirestoreError(e, OperationType.UPDATE, "messes/$messId")
            Result.failure(toFriendlyFirestoreException(e, "Failed to rotate secret key"))
        }
    }

    suspend fun toggleSecretKeyEnabled(enabled: Boolean): Result<Unit> {
        val prevMess = _currentMess.value
        return try {
            val mess = ensureActiveMess()
            _currentMess.value = mess.copy(secretKeyEnabled = enabled)

            db.collection("messes").document(mess.id)
                .update(mapOf("secretKeyEnabled" to enabled, "serverUpdatedAt" to FieldValue.serverTimestamp()))
                .await()
            if (mess.secretKey.isNotBlank()) {
                try {
                    db.collection("messInvites").document(mess.secretKey)
                        .update(mapOf("secretKeyEnabled" to enabled, "serverUpdatedAt" to FieldValue.serverTimestamp()))
                        .await()
                } catch (_: Exception) {}
            }
            logAudit(
                messId = mess.id,
                action = if (enabled) "ENABLE_SECRET_KEY" else "DISABLE_SECRET_KEY",
                module = "SECRET_KEY",
                targetId = mess.id,
                reason = "Toggled key status"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _currentMess.value = prevMess
            val messId = prevMess?.id ?: "unknown"
            handleFirestoreError(e, OperationType.UPDATE, "messes/$messId")
            Result.failure(toFriendlyFirestoreException(e, "Failed to update join setting"))
        }
    }

    private fun resolveOwnerUid(): String =
        _currentMess.value?.ownerUid?.takeIf { it.isNotBlank() } ?: requireUserId()

    private fun resolveMemberUids(ownerUid: String): List<String> {
        val ordered = linkedSetOf<String>()
        if (isValidDocId(ownerUid)) ordered.add(ownerUid)
        _currentMess.value?.memberUids
            ?.filter { isValidDocId(it) && !it.startsWith("MEM_") }
            ?.forEach { ordered.add(it) }
        _members.value
            .filter { it.status == "ACTIVE" && !it.isOffline && !it.uid.startsWith("MEM_") && isValidDocId(it.uid) }
            .forEach { ordered.add(it.uid) }
        return ordered.take(100)
    }

    // --- Meal Entries ---
    suspend fun addMealEntry(entry: MealEntry): Result<Unit> {
        val previousMeals = _meals.value
        var currentPath = "messes"
        return try {
            val mess = ensureActiveMess()
            if (!isValidDocId(entry.memberUid)) {
                return Result.failure(IllegalArgumentException("Invalid member selected."))
            }
            val cleanDate = MessDateHelper.normalizeIsoDate(entry.date)
                ?: return Result.failure(IllegalArgumentException("Invalid meal date."))
            val ownerUid = mess.ownerUid
            val extraMemberUid = entry.memberUid.takeUnless { it.startsWith("MEM_") }
            val memberUids = (resolveMemberUids(ownerUid) + listOfNotNull(extraMemberUid))
                .filter { isValidDocId(it) }
                .distinct()
                .take(100)
            val safeMemberName = entry.memberName.trim().ifBlank { "Member" }.take(120)
            val safeUpdatedBy = entry.updatedBy.trim()
                .ifBlank { _currentUserProfile.value?.fullName?.trim().orEmpty() }
                .ifBlank { auth.currentUser?.displayName?.trim().orEmpty() }
                .ifBlank { "Admin" }
                .take(120)
            val cleanB = entry.breakfast.coerceIn(0.0, 50.0)
            val cleanL = entry.lunch.coerceIn(0.0, 50.0)
            val cleanD = entry.dinner.coerceIn(0.0, 50.0)
            val cleanS = entry.snacks.coerceIn(0.0, 50.0)
            val total = (cleanB + cleanL + cleanD + cleanS).coerceIn(0.0, 200.0)
            val existingListMatch = previousMeals.firstOrNull {
                (entry.id.isNotBlank() && it.id == entry.id) ||
                    (it.memberUid == entry.memberUid && it.date == cleanDate)
            }
            val mealId = entry.id.takeIf { isValidDocId(it) }
                ?: existingListMatch?.id?.takeIf { isValidDocId(it) }
                ?: "${cleanDate}_${entry.memberUid}"
            val finalEntry = entry.copy(
                id = mealId,
                messId = mess.id,
                date = cleanDate,
                memberName = safeMemberName,
                breakfast = cleanB,
                lunch = cleanL,
                dinner = cleanD,
                snacks = cleanS,
                totalMeals = total,
                updatedBy = safeUpdatedBy,
                editReason = entry.editReason?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                ownerUid = existingListMatch?.ownerUid?.takeIf { it.isNotBlank() } ?: ownerUid,
                memberUids = existingListMatch?.memberUids?.takeIf { it.isNotEmpty() && ownerUid in it } ?: memberUids
            )

            val currentList = previousMeals.toMutableList()
            val existingIndex = currentList.indexOfFirst {
                it.id == finalEntry.id || (it.memberUid == finalEntry.memberUid && it.date == finalEntry.date)
            }
            if (existingIndex != -1) {
                currentList[existingIndex] = finalEntry
            } else {
                currentList.add(finalEntry)
            }
            _meals.value = currentList
            syncMealReminders()

            currentPath = "messes/${finalEntry.messId}/meals/${finalEntry.id}"
            val docRef = db.collection("messes").document(finalEntry.messId)
                .collection("meals").document(finalEntry.id)
            val remoteSnap = docRef.get().await()
            if (remoteSnap.exists()) {
                docRef.update(
                    cleanMap(
                        "breakfast" to finalEntry.breakfast,
                        "lunch" to finalEntry.lunch,
                        "dinner" to finalEntry.dinner,
                        "snacks" to finalEntry.snacks,
                        "totalMeals" to finalEntry.totalMeals,
                        "updatedBy" to finalEntry.updatedBy,
                        "editReason" to finalEntry.editReason,
                        "timestamp" to finalEntry.timestamp,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = cleanMap(
                    "messId" to finalEntry.messId,
                    "ownerUid" to finalEntry.ownerUid,
                    "memberUids" to finalEntry.memberUids,
                    "date" to finalEntry.date,
                    "memberUid" to finalEntry.memberUid,
                    "memberName" to finalEntry.memberName,
                    "breakfast" to finalEntry.breakfast,
                    "lunch" to finalEntry.lunch,
                    "dinner" to finalEntry.dinner,
                    "snacks" to finalEntry.snacks,
                    "totalMeals" to finalEntry.totalMeals,
                    "updatedBy" to finalEntry.updatedBy,
                    "editReason" to finalEntry.editReason,
                    "timestamp" to finalEntry.timestamp,
                    "serverCreatedAt" to FieldValue.serverTimestamp(),
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }

            logAudit(
                messId = finalEntry.messId,
                action = if (remoteSnap.exists() || existingIndex != -1) "UPDATE_MEAL" else "ADD_MEAL",
                module = "MEALS",
                targetId = finalEntry.id,
                newValues = "Member: ${finalEntry.memberName}, Date: ${finalEntry.date}, Meals: $total",
                reason = finalEntry.editReason ?: "Meal record updated"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _meals.value = previousMeals
            syncMealReminders()
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to save meal entry"))
        }
    }

    /**
     * Self-service toggle allowing an active resident (or Admin) to opt in or out of
     * daily Breakfast, Lunch, or Dinner. Syncs directly to `/messes/{messId}/meals/{date}_{uid}` in Firestore.
     */
    suspend fun toggleDailyMeal(
        slot: MealSlot,
        optedIn: Boolean,
        dateOverride: String? = null
    ): Result<MealEntry> {
        var currentPath = "messes"
        val previousMeals = _meals.value
        return try {
            val uid = requireUserId()
            val mess = _currentMess.value
                ?: return Result.failure(IllegalStateException("No active mess session found."))
            val isMessAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isMessAdminUser && !mess.allowMemberSelfMeal) {
                return Result.failure(IllegalStateException("Self meal entry is turned off by Admin."))
            }
            val messId = mess.id
            val ownerUid = mess.ownerUid.takeIf { it.isNotBlank() } ?: uid
            val memberUids = (resolveMemberUids(ownerUid) + uid).distinct()

            val targetDate = dateOverride ?: MessDateHelper.currentMessDateIso()
            if (!isMessAdminUser && MessDateHelper.isSlotPastCutoff(mess, slot.name, targetDate)) {
                return Result.failure(IllegalStateException("Meal cut-off time has passed for today."))
            }
            if (optedIn && MessDateHelper.isSlotApprovedOff(_mealOffRequests.value, uid, targetDate, slot.name)) {
                return Result.failure(IllegalStateException("This meal is locked OFF by an approved Meal Off Request."))
            }
            val resolvedMemberName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() }
                ?: _members.value.firstOrNull { it.uid == uid }?.name?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Resident"

            val cachedExisting = previousMeals.firstOrNull { it.memberUid == uid && it.date == targetDate }
            val deterministicId = "${targetDate}_${uid}"
            val targetId = cachedExisting?.id?.takeIf { it.isNotBlank() } ?: deterministicId
            currentPath = "messes/$messId/meals/$targetId"
            val docRef = db.collection("messes").document(messId).collection("meals").document(targetId)

            val remoteSnap = docRef.get().await()
            val remoteEntry = if (remoteSnap.exists()) {
                remoteSnap.toObject(MealEntry::class.java)?.copy(id = remoteSnap.id)
            } else {
                null
            }

            val baseEntry = remoteEntry ?: cachedExisting
            val toggleVal = if (optedIn) 1.0 else 0.0
            val newBreakfast = if (slot == MealSlot.BREAKFAST) toggleVal else (baseEntry?.breakfast ?: 0.0)
            val newLunch = if (slot == MealSlot.LUNCH) toggleVal else (baseEntry?.lunch ?: 0.0)
            val newDinner = if (slot == MealSlot.DINNER) toggleVal else (baseEntry?.dinner ?: 0.0)
            val newSnacks = if (slot == MealSlot.CUSTOM) toggleVal else (baseEntry?.snacks ?: 0.0)
            val newTotal = newBreakfast + newLunch + newDinner + newSnacks
            val now = System.currentTimeMillis()
            val slotLabel = if (slot == MealSlot.CUSTOM) {
                mess.customMealName.takeIf { it.isNotBlank() } ?: slot.label
            } else {
                slot.label
            }
            val reason = "Opted ${if (optedIn) "in" else "out"} of ${slotLabel.lowercase(Locale.US)} ($targetDate)"

            val updatedEntry = MealEntry(
                id = targetId,
                messId = messId,
                date = targetDate,
                memberUid = uid,
                memberName = baseEntry?.memberName?.takeIf { it.isNotBlank() } ?: resolvedMemberName,
                breakfast = newBreakfast,
                lunch = newLunch,
                dinner = newDinner,
                snacks = newSnacks,
                totalMeals = newTotal,
                updatedBy = resolvedMemberName,
                editReason = reason,
                timestamp = now,
                ownerUid = baseEntry?.ownerUid?.takeIf { it.isNotBlank() } ?: ownerUid,
                memberUids = baseEntry?.memberUids?.takeIf { it.isNotEmpty() } ?: memberUids
            )

            // Optimistic update so toggle UI responds immediately
            val nextList = previousMeals.toMutableList()
            val idx = nextList.indexOfFirst { it.id == targetId || (it.memberUid == uid && it.date == targetDate) }
            if (idx != -1) {
                nextList[idx] = updatedEntry
            } else {
                nextList.add(updatedEntry)
            }
            _meals.value = nextList
            syncMealReminders()

            if (remoteSnap.exists()) {
                docRef.update(
                    cleanMap(
                        "breakfast" to newBreakfast,
                        "lunch" to newLunch,
                        "dinner" to newDinner,
                        "snacks" to newSnacks,
                        "totalMeals" to newTotal,
                        "updatedBy" to resolvedMemberName,
                        "editReason" to reason,
                        "timestamp" to now,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val createPayload = cleanMap(
                    "messId" to messId,
                    "ownerUid" to updatedEntry.ownerUid,
                    "memberUids" to updatedEntry.memberUids,
                    "date" to targetDate,
                    "memberUid" to uid,
                    "memberName" to updatedEntry.memberName,
                    "breakfast" to newBreakfast,
                    "lunch" to newLunch,
                    "dinner" to newDinner,
                    "snacks" to newSnacks,
                    "totalMeals" to newTotal,
                    "updatedBy" to resolvedMemberName,
                    "editReason" to reason,
                    "timestamp" to now,
                    "serverCreatedAt" to FieldValue.serverTimestamp(),
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }

            val totalAfterToggle = newBreakfast + newLunch + newDinner + newSnacks
            logAudit(
                messId = messId,
                action = "TOGGLE_DAILY_MEAL",
                module = "MEALS",
                targetId = targetId,
                newValues = "$targetDate • $totalAfterToggle meal(s)",
                reason = reason
            )

            Result.success(updatedEntry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _meals.value = previousMeals
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTodayMeal(
        isLunch: Boolean,
        optedIn: Boolean,
        dateOverride: String? = null
    ): Result<MealEntry> = toggleDailyMeal(
        slot = if (isLunch) MealSlot.LUNCH else MealSlot.DINNER,
        optedIn = optedIn,
        dateOverride = dateOverride
    )

    suspend fun setAllMembersRegularMealsForDate(
        date: String,
        activeSlots: List<String>,
        turnOn: Boolean = true
    ): Result<Int> {
        val previousMeals = _meals.value
        var currentPath = "messes"
        return try {
            val callerUid = requireUserId()
            val mess = _currentMess.value
                ?: return Result.failure(IllegalStateException("No active mess session found."))
            val isMessAdminUser = mess.ownerUid == callerUid ||
                callerUid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isMessAdminUser) {
                return Result.failure(IllegalStateException("Only Mess Admins can update all members' meals."))
            }

            val activeMembers = _members.value.filter { it.status == "ACTIVE" && it.uid.isNotBlank() }
            if (activeMembers.isEmpty()) {
                return Result.success(0)
            }

            val normalizedSlots = activeSlots.map { it.uppercase() }.toSet()
                .ifEmpty { setOf("BREAKFAST", "LUNCH", "DINNER") }
            val messId = mess.id
            val ownerUid = mess.ownerUid.takeIf { it.isNotBlank() } ?: callerUid
            val memberUids = resolveMemberUids(ownerUid)
            val actorName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() }
                ?: mess.ownerName.takeIf { it.isNotBlank() }
                ?: "Admin"
            val now = System.currentTimeMillis()
            val reason = if (turnOn) {
                "Bulk regular meals turned ON ($date)"
            } else {
                "Bulk meals turned OFF ($date)"
            }

            currentPath = "messes/$messId/meals"
            val mealsCol = db.collection("messes").document(messId).collection("meals")
            val remoteDateSnap = mealsCol
                .whereArrayContains("memberUids", callerUid)
                .get()
                .await()
            val remoteByMemberUid = mutableMapOf<String, Pair<String, MealEntry>>()
            remoteDateSnap.documents.forEach { doc ->
                val entry = doc.toObject(MealEntry::class.java)?.copy(id = doc.id) ?: return@forEach
                if (entry.date == date && entry.memberUid.isNotBlank()) {
                    remoteByMemberUid[entry.memberUid] = doc.id to entry
                }
            }

            data class PendingMealWrite(
                val docId: String,
                val existsRemote: Boolean,
                val entry: MealEntry
            )

            val writes = mutableListOf<PendingMealWrite>()
            val optimisticList = previousMeals.toMutableList()

            activeMembers.forEach { member ->
                val remotePair = remoteByMemberUid[member.uid]
                val cachedMatch = previousMeals.firstOrNull { it.memberUid == member.uid && it.date == date }
                val existingEntry = remotePair?.second ?: cachedMatch
                val docId = remotePair?.first
                    ?: cachedMatch?.id?.takeIf { it.isNotBlank() }
                    ?: "${date}_${member.uid}"
                val existsRemote = if (remotePair != null) {
                    true
                } else {
                    mealsCol.document(docId).get().await().exists()
                }

                fun computeSlot(slotKey: String, currentVal: Double): Double {
                    if (slotKey !in normalizedSlots) return currentVal
                    return if (turnOn) {
                        val lockedOff = MessDateHelper.isSlotApprovedOff(_mealOffRequests.value, member.uid, date, slotKey)
                        if (lockedOff) 0.0 else if (currentVal >= 1.0) currentVal else 1.0
                    } else {
                        0.0
                    }
                }

                val curB = existingEntry?.breakfast ?: 0.0
                val curL = existingEntry?.lunch ?: 0.0
                val curD = existingEntry?.dinner ?: 0.0
                val curS = existingEntry?.snacks ?: 0.0

                val nextB = computeSlot("BREAKFAST", curB)
                val nextL = computeSlot("LUNCH", curL)
                val nextD = computeSlot("DINNER", curD)
                val nextS = computeSlot("CUSTOM", curS)
                val nextTotal = nextB + nextL + nextD + nextS

                if (existingEntry != null &&
                    curB == nextB && curL == nextL && curD == nextD && curS == nextS &&
                    existingEntry.totalMeals == nextTotal
                ) {
                    return@forEach
                }

                val safeMemberName = member.name.ifBlank { "Member" }
                val updated = MealEntry(
                    id = docId,
                    messId = messId,
                    date = date,
                    memberUid = member.uid,
                    memberName = existingEntry?.memberName?.takeIf { it.isNotBlank() } ?: safeMemberName,
                    breakfast = nextB,
                    lunch = nextL,
                    dinner = nextD,
                    snacks = nextS,
                    totalMeals = nextTotal,
                    updatedBy = actorName,
                    editReason = reason,
                    timestamp = now,
                    ownerUid = existingEntry?.ownerUid?.takeIf { it.isNotBlank() } ?: ownerUid,
                    memberUids = (existingEntry?.memberUids?.takeIf { it.isNotEmpty() } ?: memberUids)
                        .let { base ->
                            val extras = listOfNotNull(member.uid.takeUnless { member.isOffline || it.startsWith("MEM_") }, ownerUid)
                            (base + extras).distinct()
                        }
                )

                val idx = optimisticList.indexOfFirst {
                    it.id == docId || (it.memberUid == member.uid && it.date == date)
                }
                if (idx != -1) optimisticList[idx] = updated else optimisticList.add(updated)
                writes.add(PendingMealWrite(docId, existsRemote, updated))
            }

            if (writes.isEmpty()) {
                return Result.success(0)
            }

            _meals.value = optimisticList
            syncMealReminders()

            writes.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val docRef = mealsCol.document(item.docId)
                    if (item.existsRemote) {
                        batch.update(
                            docRef,
                            cleanMap(
                                "breakfast" to item.entry.breakfast,
                                "lunch" to item.entry.lunch,
                                "dinner" to item.entry.dinner,
                                "snacks" to item.entry.snacks,
                                "totalMeals" to item.entry.totalMeals,
                                "updatedBy" to item.entry.updatedBy,
                                "editReason" to item.entry.editReason,
                                "timestamp" to item.entry.timestamp,
                                "serverUpdatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            docRef,
                            cleanMap(
                                "messId" to item.entry.messId,
                                "ownerUid" to item.entry.ownerUid,
                                "memberUids" to item.entry.memberUids,
                                "date" to item.entry.date,
                                "memberUid" to item.entry.memberUid,
                                "memberName" to item.entry.memberName,
                                "breakfast" to item.entry.breakfast,
                                "lunch" to item.entry.lunch,
                                "dinner" to item.entry.dinner,
                                "snacks" to item.entry.snacks,
                                "totalMeals" to item.entry.totalMeals,
                                "updatedBy" to item.entry.updatedBy,
                                "editReason" to item.entry.editReason,
                                "timestamp" to item.entry.timestamp,
                                "serverCreatedAt" to FieldValue.serverTimestamp(),
                                "serverUpdatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }

            logAudit(
                messId = messId,
                action = "UPDATE_MEAL",
                module = "MEALS",
                targetId = date,
                newValues = "$date • ${if (turnOn) "All ON" else "All OFF"} (${writes.size})",
                reason = reason
            )

            Result.success(writes.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _meals.value = previousMeals
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun setSelfAllMealsOnForDate(
        date: String,
        activeSlots: List<String>
    ): Result<MealEntry> {
        val previousMeals = _meals.value
        var currentPath = "messes"
        return try {
            val uid = requireUserId()
            val mess = _currentMess.value
                ?: return Result.failure(IllegalStateException("No active mess session found."))
            val isMessAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isMessAdminUser && !mess.allowMemberSelfMeal) {
                return Result.failure(IllegalStateException("Self meal entry is turned off by Admin."))
            }

            val normalizedSlots = activeSlots.map { it.uppercase() }.toSet()
                .ifEmpty { setOf("BREAKFAST", "LUNCH", "DINNER") }
            val anyEligibleSlot = normalizedSlots.any { slot ->
                !MessDateHelper.isSlotApprovedOff(_mealOffRequests.value, uid, date, slot) &&
                    (isMessAdminUser || !MessDateHelper.isSlotPastCutoff(mess, slot, date))
            }
            if (!anyEligibleSlot) {
                return Result.failure(IllegalStateException("No open meal slots left to turn ON for $date."))
            }

            val messId = mess.id
            val ownerUid = mess.ownerUid.takeIf { it.isNotBlank() } ?: uid
            val memberUids = (resolveMemberUids(ownerUid) + uid).distinct()
            val resolvedMemberName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() }
                ?: _members.value.firstOrNull { it.uid == uid }?.name?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Resident"

            val cachedExisting = previousMeals.firstOrNull { it.memberUid == uid && it.date == date }
            val targetId = cachedExisting?.id?.takeIf { it.isNotBlank() } ?: "${date}_$uid"
            currentPath = "messes/$messId/meals/$targetId"
            val docRef = db.collection("messes").document(messId).collection("meals").document(targetId)
            val remoteSnap = docRef.get().await()
            val remoteEntry = if (remoteSnap.exists()) {
                remoteSnap.toObject(MealEntry::class.java)?.copy(id = remoteSnap.id)
            } else {
                null
            }
            val baseEntry = remoteEntry ?: cachedExisting

            fun selfSlotValue(slotKey: String, existingVal: Double): Double {
                if (slotKey !in normalizedSlots) return existingVal
                if (MessDateHelper.isSlotApprovedOff(_mealOffRequests.value, uid, date, slotKey)) return 0.0
                if (!isMessAdminUser && MessDateHelper.isSlotPastCutoff(mess, slotKey, date)) return existingVal
                return 1.0
            }

            val nextB = selfSlotValue("BREAKFAST", baseEntry?.breakfast ?: 0.0)
            val nextL = selfSlotValue("LUNCH", baseEntry?.lunch ?: 0.0)
            val nextD = selfSlotValue("DINNER", baseEntry?.dinner ?: 0.0)
            val nextS = selfSlotValue("CUSTOM", baseEntry?.snacks ?: 0.0)
            val nextTotal = nextB + nextL + nextD + nextS
            val now = System.currentTimeMillis()
            val reason = "Opted in to all available meals ($date)"

            val updatedEntry = MealEntry(
                id = targetId,
                messId = messId,
                date = date,
                memberUid = uid,
                memberName = baseEntry?.memberName?.takeIf { it.isNotBlank() } ?: resolvedMemberName,
                breakfast = nextB,
                lunch = nextL,
                dinner = nextD,
                snacks = nextS,
                totalMeals = nextTotal,
                updatedBy = resolvedMemberName,
                editReason = reason,
                timestamp = now,
                ownerUid = baseEntry?.ownerUid?.takeIf { it.isNotBlank() } ?: ownerUid,
                memberUids = baseEntry?.memberUids?.takeIf { it.isNotEmpty() } ?: memberUids
            )

            val nextList = previousMeals.toMutableList()
            val idx = nextList.indexOfFirst { it.id == targetId || (it.memberUid == uid && it.date == date) }
            if (idx != -1) nextList[idx] = updatedEntry else nextList.add(updatedEntry)
            _meals.value = nextList
            syncMealReminders()

            if (remoteSnap.exists()) {
                docRef.update(
                    cleanMap(
                        "breakfast" to nextB,
                        "lunch" to nextL,
                        "dinner" to nextD,
                        "snacks" to nextS,
                        "totalMeals" to nextTotal,
                        "updatedBy" to resolvedMemberName,
                        "editReason" to reason,
                        "timestamp" to now,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        "messId" to messId,
                        "ownerUid" to updatedEntry.ownerUid,
                        "memberUids" to updatedEntry.memberUids,
                        "date" to date,
                        "memberUid" to uid,
                        "memberName" to updatedEntry.memberName,
                        "breakfast" to nextB,
                        "lunch" to nextL,
                        "dinner" to nextD,
                        "snacks" to nextS,
                        "totalMeals" to nextTotal,
                        "updatedBy" to resolvedMemberName,
                        "editReason" to reason,
                        "timestamp" to now,
                        "serverCreatedAt" to FieldValue.serverTimestamp(),
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAudit(
                messId = messId,
                action = "TOGGLE_DAILY_MEAL",
                module = "MEALS",
                targetId = targetId,
                newValues = "$date • $nextTotal meal(s)",
                reason = reason
            )

            Result.success(updatedEntry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _meals.value = previousMeals
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }


    suspend fun deleteMealEntry(mealId: String, reason: String): Result<Unit> {
        val previousMeals = _meals.value
        val meal = previousMeals.firstOrNull { it.id == mealId }
            ?: return Result.failure(IllegalArgumentException("Meal record not found."))
        _meals.value = previousMeals.filterNot { it.id == mealId }
        syncMealReminders()

        return try {
            db.collection("messes").document(meal.messId)
                .collection("meals").document(mealId)
                .delete()
                .await()
            logAudit(
                messId = meal.messId,
                action = "DELETE_MEAL",
                module = "MEALS",
                targetId = mealId,
                previousValues = "Meals: ${meal.totalMeals} on ${meal.date}",
                reason = reason.trim().ifBlank { "Meal deleted" }.take(300)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _meals.value = previousMeals
            syncMealReminders()
            handleFirestoreError(e, OperationType.DELETE, "messes/${meal.messId}/meals/$mealId")
            Result.failure(toFriendlyFirestoreException(e, "Failed to delete meal entry"))
        }
    }

    // --- Meal Requests (Off / Extra / Custom Multi-Day Plan) ---
    suspend fun submitMealOffRequest(
        startDate: String,
        endDate: String,
        slots: List<String>,
        allSlots: Boolean,
        reason: String? = null
    ): Result<MealOffRequest> {
        val mess = _currentMess.value
            ?: return Result.failure(IllegalStateException("No active mess session found."))
        val cleanStart = startDate.trim()
        val cleanEnd = endDate.trim()
        if (!MessDateHelper.isValidIsoDate(cleanStart) || !MessDateHelper.isValidIsoDate(cleanEnd) || cleanEnd < cleanStart) {
            return Result.failure(IllegalArgumentException("End date must be on or after start date."))
        }
        val dayCount = MessDateHelper.daysInRangeCount(cleanStart, cleanEnd)
        if (dayCount <= 0 || dayCount > 31) {
            return Result.failure(IllegalArgumentException("Select between 1 and 31 days."))
        }
        val allowedSlots = listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM")
        val enabled = mess.enabledMealSlots.filter { it in allowedSlots }.ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
        val chosenSlots = if (allSlots) {
            enabled
        } else {
            slots.map { it.uppercase(Locale.US) }.filter { it in allowedSlots }.distinct()
        }
        if (chosenSlots.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one meal slot."))
        }
        val slotMap = chosenSlots.associateWith { 0 }
        val plans = MessDateHelper.enumerateDatesInRange(cleanStart, cleanEnd, maxDays = 31)
            .map { d -> MealDayPlan(date = d, slots = slotMap) }
        return submitMealRequest(dayPlans = plans, reason = reason)
    }

    suspend fun submitMealRequest(
        dayPlans: List<MealDayPlan>,
        reason: String? = null
    ): Result<MealOffRequest> {
        var currentPath = "messes"
        val previousRequests = _mealOffRequests.value
        return try {
            val uid = requireUserId()
            val mess = _currentMess.value
                ?: return Result.failure(IllegalStateException("No active mess session found."))

            val allowedSlots = listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM")
            val enabled = mess.enabledMealSlots.filter { it in allowedSlots }.ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
            val cleanedPlans = dayPlans
                .mapNotNull { plan ->
                    val cleanDate = plan.date.trim()
                    if (!MessDateHelper.isValidIsoDate(cleanDate)) return@mapNotNull null
                    val cleanSlots = plan.slots.entries
                        .mapNotNull { (k, v) ->
                            val norm = k.trim().uppercase(Locale.US)
                            if (norm in allowedSlots) norm to v.coerceIn(0, 20) else null
                        }
                        .toMap()
                    if (cleanSlots.isEmpty()) null else MealDayPlan(date = cleanDate, slots = cleanSlots)
                }
                .associateBy { it.date }
                .values
                .sortedBy { it.date }

            if (cleanedPlans.isEmpty() || cleanedPlans.size > 31) {
                return Result.failure(IllegalArgumentException("Select between 1 and 31 days."))
            }

            val cleanStart = cleanedPlans.first().date
            val cleanEnd = cleanedPlans.last().date
            val allValues = cleanedPlans.flatMap { it.slots.values }
            val requestType = when {
                allValues.all { it == 0 } -> "OFF"
                allValues.all { it > 1 } -> "EXTRA"
                else -> "MIXED"
            }
            val nonDefaultSlots = cleanedPlans
                .flatMap { p -> p.slots.entries.filter { it.value != 1 }.map { it.key } }
                .distinct()
            val chosenSlots = nonDefaultSlots.ifEmpty {
                cleanedPlans.flatMap { it.slots.keys }.distinct()
            }.take(4)
            if (chosenSlots.isEmpty()) {
                return Result.failure(IllegalArgumentException("Select at least one meal slot."))
            }
            val isAllOff = requestType == "OFF" &&
                enabled.all { slot -> cleanedPlans.all { it.slots[slot] == 0 } }
            val dayPlansJson = MessDateHelper.serializeDayPlans(cleanedPlans)

            val ownerUid = mess.ownerUid.takeIf { it.isNotBlank() } ?: uid
            val memberUids = (resolveMemberUids(ownerUid) + uid).distinct()
            val memberName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() }
                ?: _members.value.firstOrNull { it.uid == uid }?.name?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Resident"
            val requestId = "MOR_" + UUID.randomUUID().toString().replace("-", "").take(10)
            val now = System.currentTimeMillis()
            val cleanReason = reason?.trim()?.takeIf { it.isNotBlank() }?.take(300)

            val request = MealOffRequest(
                id = requestId,
                messId = mess.id,
                memberUid = uid,
                memberName = memberName,
                startDate = cleanStart,
                endDate = cleanEnd,
                slots = chosenSlots,
                allSlots = isAllOff,
                requestType = requestType,
                dayPlansJson = dayPlansJson,
                reason = cleanReason,
                status = "PENDING",
                createdAt = now,
                ownerUid = ownerUid,
                memberUids = memberUids
            )
            _mealOffRequests.value = listOf(request) + previousRequests
            currentPath = "messes/${mess.id}/mealOffRequests/$requestId"

            val payload = cleanMap(
                "messId" to mess.id,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "memberUid" to uid,
                "memberName" to memberName,
                "startDate" to cleanStart,
                "endDate" to cleanEnd,
                "slots" to chosenSlots,
                "allSlots" to isAllOff,
                "requestType" to requestType,
                "dayPlansJson" to dayPlansJson,
                "reason" to cleanReason,
                "status" to "PENDING",
                "createdAt" to now,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(mess.id)
                .collection("mealOffRequests").document(requestId)
                .set(payload)
                .await()

            logAudit(
                messId = mess.id,
                action = "SUBMIT_MEAL_OFF_REQUEST",
                module = "MEALS",
                targetId = requestId,
                newValues = "$memberName • $cleanStart${if (cleanEnd != cleanStart) "..$cleanEnd" else ""} ($requestType)",
                reason = cleanReason ?: "Member meal request"
            )
            Result.success(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _mealOffRequests.value = previousRequests
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun reviewMealOffRequest(
        requestId: String,
        approved: Boolean,
        rejectionReason: String? = null
    ): Result<Unit> {
        var currentPath = "messes"
        val previousRequests = _mealOffRequests.value
        val previousMeals = _meals.value
        return try {
            val callerUid = requireUserId()
            val mess = _currentMess.value
                ?: return Result.failure(IllegalStateException("No active mess session found."))
            val isAdmin = mess.ownerUid == callerUid ||
                callerUid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdmin) {
                return Result.failure(IllegalStateException("Only Mess Admin can review meal requests."))
            }

            val req = previousRequests.firstOrNull { it.id == requestId }
                ?: return Result.failure(IllegalArgumentException("Meal request not found."))
            val reviewerName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() } ?: "Admin"
            val now = System.currentTimeMillis()
            val nextStatus = if (approved) "APPROVED" else "REJECTED"
            val cleanRejection = if (approved) null else rejectionReason?.trim()?.takeIf { it.isNotBlank() }?.take(300)

            val updatedReq = req.copy(
                status = nextStatus,
                reviewedBy = reviewerName,
                reviewedAt = now,
                rejectionReason = cleanRejection
            )
            _mealOffRequests.value = previousRequests.map { if (it.id == requestId) updatedReq else it }

            val messRef = db.collection("messes").document(mess.id)
            currentPath = "messes/${mess.id}/mealOffRequests/$requestId"
            val reqUpdate = mutableMapOf<String, Any>(
                "status" to nextStatus,
                "reviewedBy" to reviewerName,
                "reviewedAt" to now,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanRejection != null) {
                reqUpdate["rejectionReason"] = cleanRejection
            } else {
                reqUpdate["rejectionReason"] = FieldValue.delete()
            }
            messRef.collection("mealOffRequests").document(requestId).update(reqUpdate).await()

            if (approved) {
                val plans = MessDateHelper.parseDayPlans(
                    req = req,
                    fallbackSlots = listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM")
                )
                val ownerUid = mess.ownerUid.takeIf { it.isNotBlank() } ?: callerUid
                val memberUids = (resolveMemberUids(ownerUid) + req.memberUid).distinct()
                val nextMeals = _meals.value.toMutableList()
                val reasonNote = "Approved Meal Request (${req.startDate}${if (req.endDate != req.startDate) "..${req.endDate}" else ""})"

                for (plan in plans) {
                    val dateIso = plan.date
                    val slotMap = plan.slots
                    val deterministicId = "${dateIso}_${req.memberUid}"
                    val localExisting = nextMeals.firstOrNull {
                        it.id == deterministicId || (it.memberUid == req.memberUid && it.date == dateIso)
                    }
                    val docId = localExisting?.id?.takeIf { it.isNotBlank() } ?: deterministicId
                    currentPath = "messes/${mess.id}/meals/$docId"
                    val mealDocRef = messRef.collection("meals").document(docId)
                    val remoteSnap = mealDocRef.get().await()
                    val base = if (remoteSnap.exists()) {
                        remoteSnap.toObject(MealEntry::class.java)?.copy(id = remoteSnap.id) ?: localExisting
                    } else {
                        localExisting
                    }

                    val newB = slotMap["BREAKFAST"]?.toDouble()?.coerceIn(0.0, 50.0) ?: (base?.breakfast ?: 0.0)
                    val newL = slotMap["LUNCH"]?.toDouble()?.coerceIn(0.0, 50.0) ?: (base?.lunch ?: 0.0)
                    val newD = slotMap["DINNER"]?.toDouble()?.coerceIn(0.0, 50.0) ?: (base?.dinner ?: 0.0)
                    val newS = slotMap["CUSTOM"]?.toDouble()?.coerceIn(0.0, 50.0) ?: (base?.snacks ?: 0.0)
                    val newTotal = newB + newL + newD + newS

                    val updatedEntry = MealEntry(
                        id = docId,
                        messId = mess.id,
                        date = dateIso,
                        memberUid = req.memberUid,
                        memberName = base?.memberName?.takeIf { it.isNotBlank() } ?: req.memberName,
                        breakfast = newB,
                        lunch = newL,
                        dinner = newD,
                        snacks = newS,
                        totalMeals = newTotal,
                        updatedBy = reviewerName,
                        editReason = reasonNote,
                        timestamp = now,
                        ownerUid = base?.ownerUid?.takeIf { it.isNotBlank() } ?: ownerUid,
                        memberUids = base?.memberUids?.takeIf { it.isNotEmpty() } ?: memberUids
                    )

                    val idx = nextMeals.indexOfFirst { it.id == docId || (it.memberUid == req.memberUid && it.date == dateIso) }
                    if (idx != -1) nextMeals[idx] = updatedEntry else nextMeals.add(updatedEntry)

                    if (remoteSnap.exists()) {
                        mealDocRef.update(
                            cleanMap(
                                "breakfast" to newB,
                                "lunch" to newL,
                                "dinner" to newD,
                                "snacks" to newS,
                                "totalMeals" to newTotal,
                                "updatedBy" to reviewerName,
                                "editReason" to reasonNote,
                                "timestamp" to now,
                                "serverUpdatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else {
                        mealDocRef.set(
                            cleanMap(
                                "messId" to mess.id,
                                "ownerUid" to updatedEntry.ownerUid,
                                "memberUids" to updatedEntry.memberUids,
                                "date" to dateIso,
                                "memberUid" to req.memberUid,
                                "memberName" to updatedEntry.memberName,
                                "breakfast" to newB,
                                "lunch" to newL,
                                "dinner" to newD,
                                "snacks" to newS,
                                "totalMeals" to newTotal,
                                "updatedBy" to reviewerName,
                                "editReason" to reasonNote,
                                "timestamp" to now,
                                "serverCreatedAt" to FieldValue.serverTimestamp(),
                                "serverUpdatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                _meals.value = nextMeals
            }

            syncMealReminders()
            logAudit(
                messId = mess.id,
                action = if (approved) "APPROVE_MEAL_OFF" else "REJECT_MEAL_OFF",
                module = "MEALS",
                targetId = requestId,
                newValues = "${req.memberName}: $nextStatus (${req.startDate}${if (req.endDate != req.startDate) "..${req.endDate}" else ""})",
                reason = cleanRejection ?: "Admin ${nextStatus.lowercase(Locale.US)} meal request"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _mealOffRequests.value = previousRequests
            _meals.value = previousMeals
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    // --- Leave Requests ---
    suspend fun submitLeaveRequest(
        reason: String? = null,
        netBalance: Double = 0.0
    ): Result<LeaveRequest> {
        var currentPath = "messes"
        val previousRequests = _leaveRequests.value
        return try {
            val uid = requireUserId()
            val mess = _currentMess.value
                ?: return Result.failure(IllegalStateException("No active mess session found."))
            if (previousRequests.any { it.memberUid == uid && it.status == "PENDING" }) {
                return Result.failure(IllegalStateException("Leave request is already pending."))
            }

            val ownerUid = mess.ownerUid.takeIf { it.isNotBlank() } ?: uid
            val memberUids = (resolveMemberUids(ownerUid) + uid).distinct()
            val memberSelf = _members.value.firstOrNull { it.uid == uid }
            val prof = _currentUserProfile.value
            val memberName = prof?.fullName?.takeIf { it.isNotBlank() }
                ?: memberSelf?.name?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Resident"
            val memberEmail = prof?.email?.takeIf { it.isNotBlank() } ?: memberSelf?.email ?: ""
            val memberPhone = prof?.phone?.takeIf { it.isNotBlank() } ?: memberSelf?.phone ?: ""
            val requestId = "LR_" + UUID.randomUUID().toString().replace("-", "").take(10)
            val now = System.currentTimeMillis()
            val cleanReason = reason?.trim()?.takeIf { it.isNotBlank() }?.take(300)

            val request = LeaveRequest(
                id = requestId,
                messId = mess.id,
                memberUid = uid,
                memberName = memberName,
                memberEmail = memberEmail,
                memberPhone = memberPhone,
                netBalance = netBalance,
                reason = cleanReason,
                status = "PENDING",
                createdAt = now,
                ownerUid = ownerUid,
                memberUids = memberUids
            )
            _leaveRequests.value = listOf(request) + previousRequests
            currentPath = "messes/${mess.id}/leaveRequests/$requestId"

            val payload = cleanMap(
                "messId" to mess.id,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "memberUid" to uid,
                "memberName" to memberName,
                "memberEmail" to memberEmail.takeIf { it.isNotBlank() },
                "memberPhone" to memberPhone.takeIf { it.isNotBlank() },
                "netBalance" to netBalance,
                "reason" to cleanReason,
                "status" to "PENDING",
                "createdAt" to now,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(mess.id)
                .collection("leaveRequests").document(requestId)
                .set(payload)
                .await()

            logAudit(
                messId = mess.id,
                action = "SUBMIT_LEAVE_REQUEST",
                module = "MEMBER",
                targetId = requestId,
                newValues = "$memberName (${String.format(java.util.Locale.US, "%.2f", netBalance)})",
                reason = cleanReason ?: "Member leave request"
            )
            Result.success(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _leaveRequests.value = previousRequests
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun reviewLeaveRequest(
        requestId: String,
        approved: Boolean,
        rejectionReason: String? = null
    ): Result<Unit> {
        var currentPath = "messes"
        val previousRequests = _leaveRequests.value
        return try {
            val callerUid = requireUserId()
            val mess = _currentMess.value
                ?: return Result.failure(IllegalStateException("No active mess session found."))
            val isAdmin = mess.ownerUid == callerUid ||
                callerUid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdmin) {
                return Result.failure(IllegalStateException("Only Mess Admin can review leave requests."))
            }

            val req = previousRequests.firstOrNull { it.id == requestId }
                ?: return Result.failure(IllegalArgumentException("Leave request not found."))
            val reviewerName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() } ?: "Admin"
            val now = System.currentTimeMillis()
            val nextStatus = if (approved) "APPROVED" else "REJECTED"
            val cleanRejection = if (approved) null else rejectionReason?.trim()?.takeIf { it.isNotBlank() }?.take(300)

            val updatedReq = req.copy(
                status = nextStatus,
                reviewedBy = reviewerName,
                reviewedAt = now,
                rejectionReason = cleanRejection
            )
            _leaveRequests.value = previousRequests.map { if (it.id == requestId) updatedReq else it }

            val messRef = db.collection("messes").document(mess.id)
            currentPath = "messes/${mess.id}/leaveRequests/$requestId"
            val reqUpdate = mutableMapOf<String, Any>(
                "status" to nextStatus,
                "reviewedBy" to reviewerName,
                "reviewedAt" to now,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanRejection != null) {
                reqUpdate["rejectionReason"] = cleanRejection
            } else {
                reqUpdate["rejectionReason"] = FieldValue.delete()
            }
            messRef.collection("leaveRequests").document(requestId).update(reqUpdate).await()

            if (approved) {
                updateMemberStatus(
                    memberUid = req.memberUid,
                    newStatus = "LEFT",
                    reason = req.reason?.takeIf { it.isNotBlank() } ?: "Leave approved by Admin"
                )
            }

            logAudit(
                messId = mess.id,
                action = if (approved) "APPROVE_LEAVE_REQUEST" else "REJECT_LEAVE_REQUEST",
                module = "MEMBER",
                targetId = requestId,
                newValues = "${req.memberName}: $nextStatus",
                reason = cleanRejection ?: "Admin ${nextStatus.lowercase(Locale.US)} leave request"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _leaveRequests.value = previousRequests
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    // --- Market Expenses ---
    suspend fun addExpense(expense: MarketExpense): Result<Unit> {
        val previousExpenses = _expenses.value
        var currentPath = "messes"
        return try {
            val mess = ensureActiveMess()
            if (!expense.amount.isFinite() || expense.amount <= 0.0 || expense.amount > 10_000_000.0) {
                return Result.failure(IllegalArgumentException("Enter a valid expense amount greater than 0."))
            }
            val cleanDesc = expense.description.trim().take(300)
            if (cleanDesc.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter an expense description."))
            }
            val cleanDate = MessDateHelper.normalizeIsoDate(expense.date)
                ?: return Result.failure(IllegalArgumentException("Please pick a valid expense date."))
            val cleanCategory = expense.category.trim().ifBlank { "GENERAL" }.take(64)
            val cleanRecordedBy = expense.recordedBy.trim()
                .ifBlank { _currentUserProfile.value?.fullName?.trim().orEmpty() }
                .ifBlank { auth.currentUser?.displayName?.trim().orEmpty() }
                .ifBlank { "Admin" }
                .take(120)

            val ownerUid = mess.ownerUid
            val memberUids = resolveMemberUids(ownerUid)
            val expenseId = expense.id.takeIf { isValidDocId(it) } ?: UUID.randomUUID().toString()
            val finalExpense = expense.copy(
                id = expenseId,
                messId = mess.id,
                amount = expense.amount,
                description = cleanDesc,
                date = cleanDate,
                category = cleanCategory,
                recordedBy = cleanRecordedBy,
                receiptUrl = expense.receiptUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000),
                editReason = expense.editReason?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                ownerUid = ownerUid,
                memberUids = memberUids
            )
            val currentList = previousExpenses.toMutableList()
            val existingIdx = currentList.indexOfFirst { it.id == finalExpense.id }
            if (existingIdx != -1) {
                currentList[existingIdx] = finalExpense
            } else {
                currentList.add(finalExpense)
            }
            _expenses.value = currentList

            currentPath = "messes/${finalExpense.messId}/expenses/${finalExpense.id}"
            val payload = cleanMap(
                "messId" to finalExpense.messId,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "amount" to finalExpense.amount,
                "description" to finalExpense.description,
                "date" to finalExpense.date,
                "category" to finalExpense.category,
                "recordedBy" to finalExpense.recordedBy,
                "receiptUrl" to finalExpense.receiptUrl,
                "editReason" to finalExpense.editReason,
                "timestamp" to finalExpense.timestamp,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(finalExpense.messId)
                .collection("expenses").document(finalExpense.id)
                .set(payload)
                .await()

            logAudit(
                messId = finalExpense.messId,
                action = if (existingIdx != -1) "UPDATE_EXPENSE" else "ADD_EXPENSE",
                module = "EXPENSES",
                targetId = finalExpense.id,
                newValues = "Amount: ৳${finalExpense.amount}, Cat: ${finalExpense.category}, Desc: ${finalExpense.description}",
                reason = finalExpense.editReason ?: "Market expense recorded"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _expenses.value = previousExpenses
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to save expense"))
        }
    }

    suspend fun deleteExpense(expenseId: String, reason: String): Result<Unit> {
        val previousExpenses = _expenses.value
        val item = previousExpenses.firstOrNull { it.id == expenseId }
            ?: return Result.failure(IllegalArgumentException("Expense not found."))
        _expenses.value = previousExpenses.filterNot { it.id == expenseId }

        return try {
            db.collection("messes").document(item.messId)
                .collection("expenses").document(expenseId)
                .delete()
                .await()
            logAudit(
                messId = item.messId,
                action = "DELETE_EXPENSE",
                module = "EXPENSES",
                targetId = expenseId,
                previousValues = "Amount: ৳${item.amount}, Desc: ${item.description}",
                reason = reason.trim().ifBlank { "Expense deleted" }.take(300)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _expenses.value = previousExpenses
            handleFirestoreError(e, OperationType.DELETE, "messes/${item.messId}/expenses/$expenseId")
            Result.failure(toFriendlyFirestoreException(e, "Failed to delete expense"))
        }
    }

    // --- Deposits ---
    suspend fun addDeposit(deposit: Deposit): Result<Unit> {
        val previousDeposits = _deposits.value
        var currentPath = "messes"
        return try {
            val mess = ensureActiveMess()
            if (!isValidDocId(deposit.memberUid)) {
                return Result.failure(IllegalArgumentException("Invalid member selected for deposit."))
            }
            if (!deposit.amount.isFinite() || deposit.amount <= 0.0 || deposit.amount > 10_000_000.0) {
                return Result.failure(IllegalArgumentException("Enter a valid deposit amount greater than 0."))
            }
            val cleanDate = MessDateHelper.normalizeIsoDate(deposit.date)
                ?: return Result.failure(IllegalArgumentException("Please select a valid deposit date."))

            val ownerUid = mess.ownerUid
            val extraMemberUid = deposit.memberUid.takeUnless { it.startsWith("MEM_") }
            val memberUids = (resolveMemberUids(ownerUid) + listOfNotNull(extraMemberUid))
                .filter { isValidDocId(it) }
                .distinct()
                .take(100)
            val cleanMemberName = deposit.memberName.trim()
                .ifBlank { _members.value.firstOrNull { it.uid == deposit.memberUid }?.name?.trim().orEmpty() }
                .ifBlank { "Member" }
                .take(120)
            val cleanRecordedBy = deposit.recordedBy.trim()
                .ifBlank { _currentUserProfile.value?.fullName?.trim().orEmpty() }
                .ifBlank { auth.currentUser?.displayName?.trim().orEmpty() }
                .ifBlank { "Admin" }
                .take(120)
            val cleanDesc = deposit.description.trim().take(300)
            val cleanRef = deposit.reference?.trim()?.takeIf { it.isNotBlank() }?.take(160)

            val depositId = deposit.id.takeIf { isValidDocId(it) } ?: UUID.randomUUID().toString()
            val finalDeposit = deposit.copy(
                id = depositId,
                messId = mess.id,
                memberName = cleanMemberName,
                date = cleanDate,
                description = cleanDesc,
                reference = cleanRef,
                recordedBy = cleanRecordedBy,
                ownerUid = ownerUid,
                memberUids = memberUids
            )

            val list = previousDeposits.toMutableList()
            val existingIdx = list.indexOfFirst { it.id == finalDeposit.id }
            if (existingIdx != -1) {
                list[existingIdx] = finalDeposit
            } else {
                list.add(finalDeposit)
            }
            _deposits.value = list

            currentPath = "messes/${finalDeposit.messId}/deposits/${finalDeposit.id}"
            val payload = cleanMap(
                "messId" to finalDeposit.messId,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "memberUid" to finalDeposit.memberUid,
                "memberName" to finalDeposit.memberName,
                "amount" to finalDeposit.amount,
                "date" to finalDeposit.date,
                "description" to finalDeposit.description.takeIf { it.isNotBlank() },
                "reference" to finalDeposit.reference,
                "recordedBy" to finalDeposit.recordedBy,
                "deleted" to finalDeposit.deleted,
                "timestamp" to finalDeposit.timestamp,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(finalDeposit.messId)
                .collection("deposits").document(finalDeposit.id)
                .set(payload)
                .await()

            logAudit(
                messId = finalDeposit.messId,
                action = if (existingIdx != -1) "UPDATE_DEPOSIT" else "ADD_DEPOSIT",
                module = "DEPOSITS",
                targetId = finalDeposit.id,
                newValues = "Member: ${finalDeposit.memberName}, Amount: ৳${finalDeposit.amount}",
                reason = "Deposit transaction"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _deposits.value = previousDeposits
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to save deposit"))
        }
    }

    suspend fun softDeleteDeposit(depositId: String): Result<Unit> {
        val currentDeposits = _deposits.value
        val target = currentDeposits.firstOrNull { it.id == depositId }
            ?: return Result.failure(IllegalArgumentException("Deposit not found"))
        if (target.deleted) return Result.success(Unit)
        val uid = getCurrentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val now = System.currentTimeMillis()
        _deposits.value = currentDeposits.map {
            if (it.id == depositId) it.copy(deleted = true, deletedAt = now, deletedBy = uid) else it
        }
        return try {
            db.collection("messes").document(target.messId)
                .collection("deposits").document(depositId)
                .update(
                    cleanMap(
                        "deleted" to true,
                        "deletedAt" to now,
                        "deletedBy" to uid,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            logAudit(
                messId = target.messId,
                action = "SOFT_DELETE_DEPOSIT",
                module = "DEPOSITS",
                targetId = depositId,
                previousValues = "Member: ${target.memberName}, Amount: ৳${target.amount}",
                reason = "Soft-deleted deposit entry"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _deposits.value = currentDeposits
            handleFirestoreError(e, OperationType.WRITE, "messes/${target.messId}/deposits/$depositId")
            Result.failure(toFriendlyFirestoreException(e, "Failed to remove deposit"))
        }
    }

    // --- Notices ---
    suspend fun addNotice(notice: Notice): Result<Unit> {
        val previousNotices = _notices.value
        var currentPath = "messes"
        return try {
            val uid = getCurrentUid().orEmpty()
            val mess = ensureActiveMess()
            val cleanTitle = notice.title.trim().take(180)
            val cleanContent = notice.content.trim().take(4000)
            if (cleanTitle.isEmpty() || cleanContent.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter both a notice title and message."))
            }
            val cleanAuthorName = notice.authorName.trim()
                .ifBlank { _currentUserProfile.value?.fullName?.trim().orEmpty() }
                .ifBlank { auth.currentUser?.displayName?.trim().orEmpty() }
                .ifBlank { "Manager" }
                .take(120)
            val cleanDate = MessDateHelper.normalizeIsoDate(notice.date) ?: MessDateHelper.currentMessDateIso()

            val ownerUid = mess.ownerUid
            val memberUids = resolveMemberUids(ownerUid)
            val noticeId = notice.id.takeIf { isValidDocId(it) } ?: UUID.randomUUID().toString()
            val resolvedAuthorUid = notice.authorUid.ifBlank { uid }
            val finalNotice = notice.copy(
                id = noticeId,
                messId = mess.id,
                title = cleanTitle,
                content = cleanContent,
                authorName = cleanAuthorName,
                authorUid = resolvedAuthorUid,
                date = cleanDate,
                ownerUid = ownerUid,
                memberUids = memberUids
            )
            recentlyPublishedNoticeIds.add(noticeId)
            _notices.value = listOf(finalNotice) + previousNotices

            currentPath = "messes/${finalNotice.messId}/notices/${finalNotice.id}"
            val payload = cleanMap(
                "messId" to finalNotice.messId,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "title" to finalNotice.title,
                "content" to finalNotice.content,
                "isPinned" to finalNotice.isPinned,
                "notifyAdmin" to finalNotice.notifyAdmin,
                "authorName" to finalNotice.authorName,
                "authorUid" to resolvedAuthorUid.takeIf { it.isNotBlank() },
                "date" to finalNotice.date,
                "timestamp" to finalNotice.timestamp,
                "serverCreatedAt" to FieldValue.serverTimestamp(),
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(finalNotice.messId)
                .collection("notices").document(finalNotice.id)
                .set(payload)
                .await()

            if (uid.isNotBlank() && finalNotice.messId.isNotBlank()) {
                sessionCache?.markNoticesSeen(uid, finalNotice.messId, listOf(noticeId))
                sessionCache?.saveLastNotifiedNoticeTs(uid, finalNotice.messId, finalNotice.timestamp)
            }
            if (finalNotice.notifyAdmin) {
                appContext?.let { ctx ->
                    NoticeNotificationHelper.showNoticeNotification(
                        context = ctx,
                        messName = mess.name,
                        notice = finalNotice
                    )
                }
            }

            logAudit(
                messId = finalNotice.messId,
                action = "PUBLISH_NOTICE",
                module = "NOTICE",
                targetId = finalNotice.id,
                newValues = "Title: ${finalNotice.title}",
                reason = "Notice publication"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _notices.value = previousNotices
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to publish notice"))
        }
    }

    // --- Backups ---
    suspend fun createBackup(actor: String): BackupRecord {
        val mess = _currentMess.value
        val messId = mess?.id ?: "LOCAL"
        val ownerUid = mess?.ownerUid ?: getCurrentUid() ?: "SYSTEM"
        val memberUids = resolveMemberUids(ownerUid)
        val record = BackupRecord(
            id = "BK_" + System.currentTimeMillis(),
            messId = messId,
            totalMembers = _members.value.size,
            totalMeals = _meals.value.sumOf { it.totalMeals },
            totalExpenses = _expenses.value.sumOf { it.amount },
            totalDeposits = _deposits.value.filter { !it.deleted }.sumOf { it.amount },
            createdBy = actor,
            ownerUid = ownerUid,
            memberUids = memberUids
        )
        _backups.value = listOf(record) + _backups.value

        if (mess != null && getCurrentUid() != null) {
            try {
                val payload = cleanMap(
                    "messId" to mess.id,
                    "ownerUid" to ownerUid,
                    "memberUids" to memberUids,
                    "totalMembers" to record.totalMembers,
                    "totalMeals" to record.totalMeals,
                    "totalExpenses" to record.totalExpenses,
                    "totalDeposits" to record.totalDeposits,
                    "createdBy" to record.createdBy,
                    "timestamp" to record.timestamp,
                    "serverCreatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("messes").document(mess.id)
                    .collection("backups").document(record.id)
                    .set(payload)
                    .await()

                logAudit(
                    messId = mess.id,
                    action = "CREATE_BACKUP",
                    module = "BACKUP",
                    targetId = record.id,
                    reason = "Manual snapshot generated by $actor"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "messes/${mess.id}/backups/${record.id}")
            }
        }
        return record
    }

    // --- Audit Logging (Append-only) ---
    private suspend fun logAudit(
        messId: String,
        action: String,
        module: String,
        targetId: String,
        previousValues: String? = null,
        newValues: String? = null,
        reason: String? = null,
        overrideOwnerUid: String? = null,
        overrideMemberUids: List<String>? = null
    ) {
        val uid = getCurrentUid() ?: return
        val ownerUid = overrideOwnerUid ?: resolveOwnerUid()
        val memberUids = overrideMemberUids ?: resolveMemberUids(ownerUid)
        val actor = _currentUserProfile.value
        val logId = "AUD_" + UUID.randomUUID().toString().replace("-", "").take(8)
        val log = AuditLog(
            id = logId,
            messId = messId,
            actorUid = uid,
            actorName = actor?.fullName?.takeIf { it.isNotBlank() } ?: auth.currentUser?.displayName ?: "Manager",
            actorRole = actor?.role?.takeIf { it.isNotBlank() } ?: "ADMIN",
            action = action,
            module = module,
            targetId = targetId,
            previousValues = previousValues,
            newValues = newValues,
            reason = reason,
            timestamp = System.currentTimeMillis(),
            ownerUid = ownerUid,
            memberUids = memberUids
        )
        _auditLogs.value = listOf(log) + _auditLogs.value

        try {
            val payload = cleanMap(
                "messId" to log.messId,
                "ownerUid" to ownerUid,
                "memberUids" to memberUids,
                "actorUid" to log.actorUid,
                "actorName" to log.actorName,
                "actorRole" to log.actorRole,
                "action" to log.action,
                "module" to log.module,
                "targetId" to log.targetId,
                "previousValues" to log.previousValues?.takeIf { it.isNotBlank() },
                "newValues" to log.newValues?.takeIf { it.isNotBlank() },
                "reason" to log.reason?.takeIf { it.isNotBlank() },
                "timestamp" to log.timestamp,
                "serverCreatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(messId)
                .collection("auditLogs").document(logId)
                .set(payload)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "messes/$messId/auditLogs/$logId")
        }
    }

    // --- Bazar Duty Roster ---
    suspend fun saveBazarDuty(
        date: String,
        memberUid: String,
        note: String? = null
    ): Result<BazarDuty> {
        val previous = _bazarRoster.value
        var currentPath = "messes"
        return try {
            val uid = requireUserId()
            val mess = ensureActiveMess()
            val isAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdminUser) {
                return Result.failure(IllegalStateException("Only Mess Admins can assign bazar duties."))
            }
            val cleanDate = MessDateHelper.normalizeIsoDate(date)
                ?: return Result.failure(IllegalArgumentException("Please pick a valid date."))
            if (!isValidDocId(memberUid)) {
                return Result.failure(IllegalArgumentException("Please select a valid member."))
            }
            val targetMember = _members.value.firstOrNull { it.uid == memberUid }
                ?: return Result.failure(IllegalArgumentException("Selected member not found."))
            val ownerUid = mess.ownerUid
            val memberUids = resolveMemberUids(ownerUid)
            val actorName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() } ?: "Admin"
            val dutyId = "BZ_$cleanDate"
            val existing = previous.firstOrNull { it.id == dutyId || it.date == cleanDate }
            val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }?.take(300)
            val now = System.currentTimeMillis()
            val duty = BazarDuty(
                id = dutyId,
                messId = mess.id,
                date = cleanDate,
                memberUid = targetMember.uid,
                memberName = targetMember.name.ifBlank { "Member" }.take(120),
                completed = if (existing?.memberUid == targetMember.uid) existing.completed else false,
                note = cleanNote,
                updatedBy = actorName.take(120),
                timestamp = now,
                ownerUid = ownerUid,
                memberUids = memberUids
            )
            _bazarRoster.value = (previous.filterNot { it.id == dutyId || it.date == cleanDate } + duty)
                .sortedBy { it.date }

            currentPath = "messes/${mess.id}/bazarRoster/$dutyId"
            val docRef = db.collection("messes").document(mess.id).collection("bazarRoster").document(dutyId)
            val remoteSnap = docRef.get().await()
            if (remoteSnap.exists()) {
                docRef.update(
                    cleanMap(
                        "date" to duty.date,
                        "memberUid" to duty.memberUid,
                        "memberName" to duty.memberName,
                        "completed" to duty.completed,
                        "note" to (duty.note ?: FieldValue.delete()),
                        "updatedBy" to duty.updatedBy,
                        "timestamp" to duty.timestamp,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    cleanMap(
                        "messId" to mess.id,
                        "ownerUid" to ownerUid,
                        "memberUids" to memberUids,
                        "date" to duty.date,
                        "memberUid" to duty.memberUid,
                        "memberName" to duty.memberName,
                        "completed" to duty.completed,
                        "note" to duty.note,
                        "updatedBy" to duty.updatedBy,
                        "timestamp" to duty.timestamp,
                        "serverCreatedAt" to FieldValue.serverTimestamp(),
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logAudit(
                messId = mess.id,
                action = "ASSIGN_BAZAR_DUTY",
                module = "BAZAR",
                targetId = dutyId,
                newValues = "${duty.date} • ${duty.memberName}",
                reason = "Bazar duty assigned"
            )
            Result.success(duty)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _bazarRoster.value = previous
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to assign bazar duty"))
        }
    }

    suspend fun autoAssignBazarRoster(
        startDate: String,
        days: Int = 7
    ): Result<Int> {
        val previous = _bazarRoster.value
        var currentPath = "messes"
        return try {
            val uid = requireUserId()
            val mess = ensureActiveMess()
            val isAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdminUser) {
                return Result.failure(IllegalStateException("Only Mess Admins can rotate bazar duties."))
            }
            val cleanStart = MessDateHelper.normalizeIsoDate(startDate)
                ?: return Result.failure(IllegalArgumentException("Invalid start date."))
            val plan = MessDateHelper.bazarRotationPlan(
                members = _members.value,
                startDate = cleanStart,
                days = days,
                existingRoster = previous
            )
            if (plan.isEmpty()) {
                return Result.failure(IllegalStateException("No active members found to assign."))
            }
            val ownerUid = mess.ownerUid
            val memberUids = resolveMemberUids(ownerUid)
            val actorName = _currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() } ?: "Admin"
            val now = System.currentTimeMillis()

            val col = db.collection("messes").document(mess.id).collection("bazarRoster")
            val optimistic = previous.toMutableList()
            val toWrite = mutableListOf<BazarDuty>()
            plan.forEach { (dateIso, member) ->
                val dutyId = "BZ_$dateIso"
                val duty = BazarDuty(
                    id = dutyId,
                    messId = mess.id,
                    date = dateIso,
                    memberUid = member.uid,
                    memberName = member.name.ifBlank { "Member" }.take(120),
                    completed = false,
                    updatedBy = actorName.take(120),
                    timestamp = now,
                    ownerUid = ownerUid,
                    memberUids = memberUids
                )
                optimistic.removeAll { it.id == dutyId || it.date == dateIso }
                optimistic.add(duty)
                toWrite.add(duty)
            }
            _bazarRoster.value = optimistic.sortedBy { it.date }

            currentPath = "messes/${mess.id}/bazarRoster"
            toWrite.forEach { duty ->
                val docRef = col.document(duty.id)
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        cleanMap(
                            "date" to duty.date,
                            "memberUid" to duty.memberUid,
                            "memberName" to duty.memberName,
                            "completed" to false,
                            "updatedBy" to duty.updatedBy,
                            "timestamp" to duty.timestamp,
                            "serverUpdatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        cleanMap(
                            "messId" to mess.id,
                            "ownerUid" to ownerUid,
                            "memberUids" to memberUids,
                            "date" to duty.date,
                            "memberUid" to duty.memberUid,
                            "memberName" to duty.memberName,
                            "completed" to false,
                            "updatedBy" to duty.updatedBy,
                            "timestamp" to duty.timestamp,
                            "serverCreatedAt" to FieldValue.serverTimestamp(),
                            "serverUpdatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            logAudit(
                messId = mess.id,
                action = "AUTO_ASSIGN_BAZAR",
                module = "BAZAR",
                targetId = cleanStart,
                newValues = "${toWrite.size} days rotated from $cleanStart",
                reason = "Auto-rotated bazar schedule"
            )
            Result.success(toWrite.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _bazarRoster.value = previous
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to assign bazar schedule"))
        }
    }

    suspend fun toggleBazarCompleted(dutyId: String, completed: Boolean): Result<Unit> {
        val previous = _bazarRoster.value
        val target = previous.firstOrNull { it.id == dutyId }
            ?: return Result.failure(IllegalArgumentException("Duty not found."))
        return try {
            val uid = requireUserId()
            val mess = ensureActiveMess()
            val isAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdminUser && target.memberUid != uid) {
                return Result.failure(IllegalStateException("Only Admin or assigned member can update this duty."))
            }
            val actorName = (_currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() } ?: "Member").take(120)
            val now = System.currentTimeMillis()
            _bazarRoster.value = previous.map {
                if (it.id == dutyId) it.copy(completed = completed, updatedBy = actorName, timestamp = now) else it
            }
            db.collection("messes").document(mess.id)
                .collection("bazarRoster").document(dutyId)
                .update(
                    cleanMap(
                        "completed" to completed,
                        "updatedBy" to actorName,
                        "timestamp" to now,
                        "serverUpdatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _bazarRoster.value = previous
            handleFirestoreError(e, OperationType.UPDATE, "messes/${target.messId}/bazarRoster/$dutyId")
            Result.failure(toFriendlyFirestoreException(e, "Failed to update bazar status"))
        }
    }

    suspend fun deleteBazarDuty(dutyId: String): Result<Unit> {
        val previous = _bazarRoster.value
        val target = previous.firstOrNull { it.id == dutyId }
            ?: return Result.failure(IllegalArgumentException("Duty not found."))
        return try {
            val mess = ensureActiveMess()
            _bazarRoster.value = previous.filterNot { it.id == dutyId }
            db.collection("messes").document(mess.id)
                .collection("bazarRoster").document(dutyId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _bazarRoster.value = previous
            handleFirestoreError(e, OperationType.DELETE, "messes/${target.messId}/bazarRoster/$dutyId")
            Result.failure(toFriendlyFirestoreException(e, "Failed to remove bazar duty"))
        }
    }

    // --- Month Closing & Balance Carry Forward ---
    suspend fun closeCycleAndCarryForward(
        nextStartDate: String,
        nextEndDate: String
    ): Result<Int> {
        val prevMess = _currentMess.value
        val prevAdjustments = _cycleAdjustments.value
        var currentPath = "messes"
        return try {
            val uid = requireUserId()
            val mess = ensureActiveMess()
            val isAdminUser = mess.ownerUid == uid ||
                uid in mess.adminUids ||
                _currentUserProfile.value?.role == "ADMIN"
            if (!isAdminUser) {
                return Result.failure(IllegalStateException("Only Mess Admins can close the billing cycle."))
            }
            val cleanNextStart = MessDateHelper.normalizeIsoDate(nextStartDate)
                ?: return Result.failure(IllegalArgumentException("Invalid next cycle start date."))
            val cleanNextEnd = MessDateHelper.normalizeIsoDate(nextEndDate)
                ?: return Result.failure(IllegalArgumentException("Invalid next cycle end date."))
            if (cleanNextEnd < cleanNextStart) {
                return Result.failure(IllegalArgumentException("End date must be on or after start date."))
            }

            val currentCycle = MessDateHelper.activeCycleRange(mess)
            val cycleMeals = _meals.value.filter { MessDateHelper.isDateInCycle(it.date, currentCycle) }
            val cycleExpenses = _expenses.value.filter { MessDateHelper.isDateInCycle(it.date, currentCycle) }
            val activeDeposits = _deposits.value.filter { !it.deleted && MessDateHelper.isDateInCycle(it.date, currentCycle) }
            val currentAdjustments = prevAdjustments.filter { it.cycleStartDate == currentCycle.startDate }

            val totalM = cycleMeals.sumOf { it.totalMeals }
            val totalE = cycleExpenses.sumOf { it.amount }
            val totalD = activeDeposits.sumOf { it.amount }
            val rate = if (totalM > 0.0) totalE / totalM else 0.0
            val endingFund = kotlin.math.round((mess.openingFundBalance + totalD - totalE) * 100.0) / 100.0

            val participants = MessDateHelper.resolveMembersForCycle(
                members = _members.value,
                cycle = currentCycle,
                cycleMeals = cycleMeals,
                cycleDeposits = activeDeposits,
                cycleAdjustments = currentAdjustments
            )

            val ownerUid = mess.ownerUid
            val memberUids = resolveMemberUids(ownerUid)
            val actorName = (_currentUserProfile.value?.fullName?.takeIf { it.isNotBlank() } ?: "Admin").take(120)
            val now = System.currentTimeMillis()
            val nextStartDay = MessDateHelper.parseIsoCalendar(cleanNextStart)
                ?.get(java.util.Calendar.DAY_OF_MONTH)
                ?: 1

            val newAdjustments = mutableListOf<CycleAdjustment>()
            participants.forEach { member ->
                val carryIn = currentAdjustments.filter { it.memberUid == member.uid }.sumOf { it.amount }
                val mMeals = cycleMeals.filter { it.memberUid == member.uid }.sumOf { it.totalMeals }
                val mDep = activeDeposits.filter { it.memberUid == member.uid }.sumOf { it.amount }
                val net = kotlin.math.round((carryIn + mDep - mMeals * rate) * 100.0) / 100.0
                if (kotlin.math.abs(net) >= 0.01) {
                    val adjId = "CA_${cleanNextStart}_${member.uid}".take(128)
                    newAdjustments.add(
                        CycleAdjustment(
                            id = adjId,
                            messId = mess.id,
                            cycleStartDate = cleanNextStart,
                            memberUid = member.uid,
                            memberName = member.name.ifBlank { "Member" }.take(120),
                            amount = net,
                            fromCycleLabel = currentCycle.label.take(120),
                            note = "Carry forward",
                            createdBy = actorName,
                            timestamp = now,
                            ownerUid = ownerUid,
                            memberUids = memberUids
                        )
                    )
                }
            }

            currentPath = "messes/${mess.id}/cycleAdjustments"
            val adjCol = db.collection("messes").document(mess.id).collection("cycleAdjustments")
            newAdjustments.forEach { adj ->
                val docRef = adjCol.document(adj.id)
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(
                        cleanMap(
                            "amount" to adj.amount,
                            "memberName" to adj.memberName,
                            "fromCycleLabel" to adj.fromCycleLabel,
                            "note" to adj.note,
                            "createdBy" to adj.createdBy,
                            "timestamp" to adj.timestamp,
                            "serverUpdatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        cleanMap(
                            "messId" to mess.id,
                            "ownerUid" to ownerUid,
                            "memberUids" to memberUids,
                            "cycleStartDate" to adj.cycleStartDate,
                            "memberUid" to adj.memberUid,
                            "memberName" to adj.memberName,
                            "amount" to adj.amount,
                            "fromCycleLabel" to adj.fromCycleLabel,
                            "note" to adj.note,
                            "createdBy" to adj.createdBy,
                            "timestamp" to adj.timestamp,
                            "serverCreatedAt" to FieldValue.serverTimestamp(),
                            "serverUpdatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            currentPath = "messes/${mess.id}"
            db.collection("messes").document(mess.id).update(
                cleanMap(
                    "openingFundBalance" to endingFund,
                    "cycleStartDate" to cleanNextStart,
                    "cycleEndDate" to cleanNextEnd,
                    "monthStartDay" to nextStartDay,
                    "serverUpdatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val nextAdjList = prevAdjustments.filterNot { adj -> newAdjustments.any { it.id == adj.id } } + newAdjustments
            _cycleAdjustments.value = nextAdjList
            _currentMess.value = mess.copy(
                openingFundBalance = endingFund,
                cycleStartDate = cleanNextStart,
                cycleEndDate = cleanNextEnd,
                monthStartDay = nextStartDay
            )

            logAudit(
                messId = mess.id,
                action = "CLOSE_CYCLE",
                module = "MESS",
                targetId = cleanNextStart,
                previousValues = "${currentCycle.label} • Fund ৳${"%.2f".format(Locale.US, endingFund)}",
                newValues = "$cleanNextStart..$cleanNextEnd (${newAdjustments.size} carried)",
                reason = "Month closed and balances carried forward"
            )
            Result.success(newAdjustments.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _currentMess.value = prevMess
            _cycleAdjustments.value = prevAdjustments
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(toFriendlyFirestoreException(e, "Failed to close cycle"))
        }
    }

    // --- Financial Calculations (Non-negotiable formulas) ---
    fun calculateTotalMeals(): Double = _meals.value.sumOf { it.totalMeals }
    fun calculateTotalExpenses(): Double = _expenses.value.sumOf { it.amount }
    fun calculateChickenExpenses(): Double = _expenses.value.filter { it.category == "CHICKEN" }.sumOf { it.amount }
    fun calculateEggExpenses(): Double = _expenses.value.filter { it.category == "EGG" }.sumOf { it.amount }
    fun calculateTotalDeposits(): Double = _deposits.value.filter { !it.deleted }.sumOf { it.amount }

    fun calculateMealRate(): Double {
        val meals = calculateTotalMeals()
        return if (meals > 0.0) calculateTotalExpenses() / meals else 0.0
    }

    fun calculateFundBalance(): Double {
        val opening = _currentMess.value?.openingFundBalance ?: 0.0
        return opening + calculateTotalDeposits() - calculateTotalExpenses()
    }

    fun calculateMemberMeals(memberUid: String): Double =
        _meals.value.filter { it.memberUid == memberUid }.sumOf { it.totalMeals }

    fun calculateMemberDeposits(memberUid: String): Double =
        _deposits.value.filter { !it.deleted && it.memberUid == memberUid }.sumOf { it.amount }

    fun calculateMemberMealCost(memberUid: String): Double =
        calculateMemberMeals(memberUid) * calculateMealRate()

    fun calculateMemberCarryForward(memberUid: String): Double {
        val activeStart = MessDateHelper.activeCycleRange(_currentMess.value).startDate
        return _cycleAdjustments.value
            .filter { it.cycleStartDate == activeStart && it.memberUid == memberUid }
            .sumOf { it.amount }
    }

    fun calculateMemberNetBalance(memberUid: String): Double =
        calculateMemberCarryForward(memberUid) + calculateMemberDeposits(memberUid) - calculateMemberMealCost(memberUid)

    private fun generateSecretKey(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val part1 = (1..4).map { chars.random() }.joinToString("")
        val part2 = (1..4).map { chars.random() }.joinToString("")
        return "MESS-$part1-$part2"
    }
}
