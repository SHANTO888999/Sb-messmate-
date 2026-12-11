package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.model.MessMember
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.TopNotificationController
import com.example.ui.components.TopNotificationHost
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.Slate950
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.MessViewModel
import com.example.util.LanguageState
import com.example.util.LocalLanguage
import com.example.util.NoticeNotificationHelper
import com.example.util.str
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: MessViewModel by viewModels()
    private var openNoticesSignal by mutableIntStateOf(0)
    private var openMealsSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(NoticeNotificationHelper.EXTRA_OPEN_NOTICES, false) == true) {
            openNoticesSignal++
        }
        if (intent?.getBooleanExtra(NoticeNotificationHelper.EXTRA_OPEN_MEALS, false) == true) {
            openMealsSignal++
        }

        setContent {
            val languageState = remember { LanguageState() }
            val topNotificationController = remember { TopNotificationController() }

            CompositionLocalProvider(
                LocalLanguage provides languageState,
                LocalTopNotification provides topNotificationController
            ) {
                MyApplicationTheme {
                    TopNotificationHost(controller = topNotificationController) {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Slate950
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .consumeWindowInsets(innerPadding)
                            ) {
                                MainAppContent(
                                    viewModel = viewModel,
                                    openNoticesSignal = openNoticesSignal,
                                    openMealsSignal = openMealsSignal
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(NoticeNotificationHelper.EXTRA_OPEN_NOTICES, false)) {
            openNoticesSignal++
        }
        if (intent.getBooleanExtra(NoticeNotificationHelper.EXTRA_OPEN_MEALS, false)) {
            openMealsSignal++
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun MainAppContent(
    viewModel: MessViewModel,
    openNoticesSignal: Int = 0,
    openMealsSignal: Int = 0
) {
    val context = LocalContext.current
    val topNotification = LocalTopNotification.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val currentScreen by viewModel.currentScreen.collectAsState()

    val currentMess by viewModel.currentMess.collectAsState()
    val currentProfile by viewModel.currentUserProfile.collectAsState()
    val isSyncingSession by viewModel.isSyncingSession.collectAsState()
    val lastSyncError by viewModel.lastSyncError.collectAsState()
    val isTogglingTodayMeal by viewModel.isTogglingTodayMeal.collectAsState()
    val summary by viewModel.financialSummary.collectAsState()
    val members by viewModel.members.collectAsState()
    val meals by viewModel.meals.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    val deposits by viewModel.deposits.collectAsState()
    val notices by viewModel.notices.collectAsState()
    val mealOffRequests by viewModel.mealOffRequests.collectAsState()
    val leaveRequests by viewModel.leaveRequests.collectAsState()
    val auditLogs by viewModel.auditLogs.collectAsState()
    val backups by viewModel.backups.collectAsState()
    val bazarRoster by viewModel.bazarRoster.collectAsState()
    val cycleAdjustments by viewModel.cycleAdjustments.collectAsState()

    var isGoogleSignInLoading by remember { mutableStateOf(false) }
    var signInEventTick by rememberSaveable { mutableIntStateOf(0) }
    var loginNoMessNotice by remember { mutableStateOf<String?>(null) }
    var googleAuthError by remember { mutableStateOf<String?>(null) }
    var lastLandingBackPress by remember { mutableLongStateOf(0L) }

    val pressBackMsg = str("press_back_again_exit")
    val signedOutMsg = str("signed_out")

    fun resolveWebClientId(): String? {
        return try {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to read default_web_client_id: ${e.message}")
            null
        }
    }

    fun routeUserBasedOnRole() {
        val prof = viewModel.currentUserProfile.value
        val mess = viewModel.currentMess.value
        if (mess == null || prof == null) {
            return
        }
        val target = viewModel.resolveScreenFor(prof.role, prof.status)
        viewModel.resetToScreen(target)
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    // Keep Firestore listeners and cold-start / existing-mess routing synchronized with Firebase.auth
    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (uid != null) {
            viewModel.syncAuthenticatedUser(
                uid = uid,
                onSynced = {
                    val activeMess = viewModel.currentMess.value
                    val activeProfile = viewModel.currentUserProfile.value
                    when (currentScreen) {
                        AppScreen.SESSION_RESTORE -> {
                            if (activeMess != null && activeProfile != null) {
                                routeUserBasedOnRole()
                            } else {
                                viewModel.resetToScreen(AppScreen.LANDING)
                            }
                        }
                        AppScreen.LANDING, AppScreen.PENDING_STATUS -> {
                            if (activeMess != null && activeProfile != null) {
                                routeUserBasedOnRole()
                            }
                        }
                        AppScreen.LOGIN_EXISTING -> {
                            if (activeMess != null && activeProfile != null) {
                                loginNoMessNotice = null
                                routeUserBasedOnRole()
                            }
                        }
                        AppScreen.ADMIN_DASHBOARD, AppScreen.MEMBER_DASHBOARD -> {
                            if (activeMess != null && activeProfile != null) {
                                val expected = viewModel.resolveScreenFor(activeProfile.role, activeProfile.status)
                                if (expected != currentScreen) {
                                    viewModel.resetToScreen(expected)
                                }
                            }
                        }
                        else -> Unit
                    }
                },
                onError = { err ->
                    Log.w("MainActivity", "Session sync failed: $err")
                }
            )
        } else {
            viewModel.clearSession()
            if (currentScreen == AppScreen.SESSION_RESTORE ||
                currentScreen == AppScreen.ADMIN_DASHBOARD ||
                currentScreen == AppScreen.MEMBER_DASHBOARD
            ) {
                viewModel.resetToScreen(AppScreen.LANDING)
            }
        }
    }

    // Auto-transition live on role / status changes (e.g., pending approval or Admin ownership transfer)
    LaunchedEffect(currentProfile?.role, currentProfile?.status, currentMess?.id) {
        val mess = currentMess
        val prof = currentProfile
        if (mess != null && prof != null) {
            if (currentScreen == AppScreen.PENDING_STATUS && prof.status != "PENDING") {
                routeUserBasedOnRole()
            } else if (currentScreen == AppScreen.ADMIN_DASHBOARD || currentScreen == AppScreen.MEMBER_DASHBOARD) {
                val expected = viewModel.resolveScreenFor(prof.role, prof.status)
                if (expected != currentScreen) {
                    viewModel.resetToScreen(expected)
                }
            }
        }
    }

    // Interactive Google Sign-In Handler ("Sign-up with Google" / "Sign-in with Google")
    fun performGoogleSignIn(onSignedIn: (String?) -> Unit = {}) {
        if (isGoogleSignInLoading) return
        val clientId = resolveWebClientId()
        if (clientId == null) {
            val msg = "Google Sign-In is not configured in google-services.json"
            googleAuthError = msg
            topNotification.showError(msg)
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            val msg = "Unable to open Google Sign-In from current window"
            googleAuthError = msg
            topNotification.showError(msg)
            return
        }

        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
            .build()

        coroutineScope.launch {
            isGoogleSignInLoading = true
            loginNoMessNotice = null
            googleAuthError = null
            try {
                val result = try {
                    credentialManager.getCredential(activity, primaryRequest)
                } catch (_: NoCredentialException) {
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest)
                }
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                    Firebase.auth.signInWithCredential(authCredential).await()
                    val signedInUser = Firebase.auth.currentUser
                    currentUser = signedInUser
                    googleAuthError = null
                    signInEventTick++
                    topNotification.showSuccess(
                        "Welcome, ${signedInUser?.displayName ?: signedInUser?.email ?: "User"}!"
                    )
                    onSignedIn(signedInUser?.uid)
                } else {
                    val msg = "Unsupported Google credential returned"
                    googleAuthError = msg
                    topNotification.showError(msg)
                }
            } catch (_: GetCredentialCancellationException) {
                Log.w("MainActivity", "Google Sign-In cancelled by user")
            } catch (_: NoCredentialException) {
                val msg = "No Google account found on this device. Please add a Google account in Settings or use Gmail & Password above."
                googleAuthError = msg
                topNotification.showError(msg)
            } catch (e: GetCredentialException) {
                Log.e("MainActivity", "CredentialManager error: ${e.type} - ${e.message}", e)
                val msg = "Google Sign-In failed: ${e.localizedMessage ?: e.type}. You can also sign in using Gmail & Password above."
                googleAuthError = msg
                topNotification.showError(msg)
            } catch (e: Exception) {
                Log.e("MainActivity", "Google Sign-In unexpected error: ${e.message}", e)
                val msg = "Google Sign-In failed: ${e.localizedMessage ?: "Unknown error"}"
                googleAuthError = msg
                topNotification.showError(msg)
            } finally {
                isGoogleSignInLoading = false
            }
        }
    }

    fun checkAndRestoreMessForCurrentUser() {
        val user = Firebase.auth.currentUser ?: currentUser
        val uid = user?.uid
        if (uid == null) {
            topNotification.showWarning("Please sign in with Google first")
            return
        }
        loginNoMessNotice = null
        viewModel.syncAuthenticatedUser(
            uid = uid,
            onSynced = {
                val mess = viewModel.currentMess.value
                val prof = viewModel.currentUserProfile.value
                if (mess != null && prof != null) {
                    routeUserBasedOnRole()
                } else {
                    loginNoMessNotice = "No existing mess found for ${user.email ?: "this Google account"}."
                }
            },
            onError = { err ->
                topNotification.showError(err)
            }
        )
    }

    fun performSignOut() {
        coroutineScope.launch {
            withContext(NonCancellable) {
                try {
                    viewModel.clearSession()
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("MainActivity", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    currentUser = null
                    loginNoMessNotice = null
                    viewModel.resetToScreen(AppScreen.LANDING)
                    topNotification.showInfo(signedOutMsg)
                }
            }
        }
    }

    // Custom Root BackHandler: intercepts system Back at the root Composable and pops
    // navigation destinations cleanly instead of exiting the application.
    val canPopBack by viewModel.canPopBack.collectAsState()
    BackHandler {
        val handledPop = when (currentScreen) {
            AppScreen.LOGIN_EXISTING -> {
                loginNoMessNotice = null
                viewModel.navigateBack(AppScreen.LANDING)
            }
            AppScreen.SESSION_RESTORE,
            AppScreen.PENDING_STATUS,
            AppScreen.REJECTED_STATUS,
            AppScreen.SUSPENDED_STATUS -> {
                if (canPopBack) viewModel.navigateBack(AppScreen.LANDING)
                else {
                    viewModel.resetToScreen(AppScreen.LANDING)
                    true
                }
            }
            else -> viewModel.navigateBack(AppScreen.LANDING)
        }
        if (!handledPop) {
            val now = System.currentTimeMillis()
            if (now - lastLandingBackPress < 2000L) {
                context.findActivity()?.finish()
            } else {
                lastLandingBackPress = now
                topNotification.showInfo(pressBackMsg)
            }
        }
    }

    when (currentScreen) {
        AppScreen.SESSION_RESTORE -> {
            SessionRestoringScreen(
                email = currentUser?.email,
                errorMessage = lastSyncError,
                onRetry = {
                    val uid = currentUser?.uid ?: Firebase.auth.currentUser?.uid
                    if (uid != null) {
                        viewModel.syncAuthenticatedUser(
                            uid = uid,
                            onSynced = {
                                if (viewModel.currentMess.value != null && viewModel.currentUserProfile.value != null) {
                                    routeUserBasedOnRole()
                                } else {
                                    viewModel.resetToScreen(AppScreen.LANDING)
                                }
                            }
                        )
                    } else {
                        viewModel.resetToScreen(AppScreen.LANDING)
                    }
                },
                onContinueToLanding = {
                    viewModel.resetToScreen(AppScreen.LANDING)
                }
            )
        }

        AppScreen.LANDING -> {
            LandingScreen(
                onCreateMessClick = {
                    googleAuthError = null
                    viewModel.navigateTo(AppScreen.ONBOARDING)
                },
                onJoinMessClick = {
                    googleAuthError = null
                    viewModel.navigateTo(AppScreen.JOIN_MESS)
                },
                onAlreadyCreatedMessClick = {
                    if (currentMess != null && currentProfile != null) {
                        routeUserBasedOnRole()
                    } else {
                        loginNoMessNotice = null
                        googleAuthError = null
                        viewModel.navigateTo(AppScreen.LOGIN_EXISTING)
                    }
                },
                onGoogleSignInClick = { performGoogleSignIn() },
                isSignedIn = currentMess != null,
                currentMessName = currentMess?.name
            )
        }

        AppScreen.LOGIN_EXISTING -> {
            LoginExistingMessScreen(
                currentUserEmail = currentUser?.email,
                hasActiveMess = currentMess != null && currentProfile != null,
                isSyncing = isSyncingSession,
                isGoogleSignInLoading = isGoogleSignInLoading,
                syncErrorMessage = lastSyncError,
                noMessFoundNotice = loginNoMessNotice,
                googleAuthError = googleAuthError,
                onBack = {
                    loginNoMessNotice = null
                    googleAuthError = null
                    viewModel.navigateBack(AppScreen.LANDING)
                },
                onGoogleSignInClick = {
                    performGoogleSignIn { signedUid ->
                        if (!signedUid.isNullOrBlank()) {
                            checkAndRestoreMessForCurrentUser()
                        }
                    }
                },
                onEmailAuthSuccess = { _, email, _ ->
                    googleAuthError = null
                    currentUser = Firebase.auth.currentUser
                    signInEventTick++
                    topNotification.showSuccess(if (email.isNotBlank()) "Signed in as $email" else "Signed in")
                    checkAndRestoreMessForCurrentUser()
                },
                onCheckMessSession = { checkAndRestoreMessForCurrentUser() },
                onCreateNewMessClick = {
                    loginNoMessNotice = null
                    googleAuthError = null
                    viewModel.navigateTo(AppScreen.ONBOARDING)
                },
                onJoinExistingMessClick = {
                    loginNoMessNotice = null
                    googleAuthError = null
                    viewModel.navigateTo(AppScreen.JOIN_MESS)
                },
                onSignOutClick = { performSignOut() }
            )
        }

        AppScreen.ONBOARDING -> {
            OnboardingScreen(
                onComplete = { _ ->
                    routeUserBasedOnRole()
                },
                onBack = {
                    googleAuthError = null
                    viewModel.navigateBack(AppScreen.LANDING)
                },
                onGoogleSignInClick = { performGoogleSignIn() },
                onEmailAuthSuccess = { _, email, _ ->
                    googleAuthError = null
                    currentUser = Firebase.auth.currentUser
                    signInEventTick++
                    topNotification.showSuccess(if (email.isNotBlank()) "Signed in as $email" else "Signed in")
                },
                signInEventTick = signInEventTick,
                isGoogleSignInLoading = isGoogleSignInLoading,
                googleAuthError = googleAuthError,
                currentUserEmail = currentUser?.email,
                currentUserName = currentUser?.displayName,
                onCreateMessSubmit = { name, address, adminName, phone, email, limit, fund, photoUrl, onSuccess, onError ->
                    viewModel.createMess(name, address, adminName, phone, email, limit, fund, photoUrl, onSuccess, onError)
                }
            )
        }

        AppScreen.JOIN_MESS -> {
            JoinMessScreen(
                onBack = {
                    googleAuthError = null
                    viewModel.navigateBack(AppScreen.LANDING)
                },
                onGoogleSignInClick = { performGoogleSignIn() },
                onEmailAuthSuccess = { _, email, _ ->
                    googleAuthError = null
                    currentUser = Firebase.auth.currentUser
                    signInEventTick++
                    topNotification.showSuccess(if (email.isNotBlank()) "Signed in as $email" else "Signed in")
                },
                signInEventTick = signInEventTick,
                isGoogleSignInLoading = isGoogleSignInLoading,
                googleAuthError = googleAuthError,
                currentUserEmail = currentUser?.email,
                currentUserName = currentUser?.displayName,
                onSubmitJoinRequest = { id, key, name, email, phone, addr, type, num, photoUrl, onSuccess, onError ->
                    viewModel.submitJoinRequest(id, key, name, email, phone, addr, type, num, photoUrl, onSuccess, onError)
                },
                onSuccessSubmitted = {
                    viewModel.resetToScreen(AppScreen.PENDING_STATUS)
                }
            )
        }

        AppScreen.ADMIN_DASHBOARD -> {
            val activeSessionKey = currentProfile?.uid ?: currentUser?.uid ?: currentMess?.id ?: "admin"
            key(activeSessionKey) {
                AdminDashboardScreen(
                    mess = currentMess,
                    currentProfile = currentProfile,
                    summary = summary,
                    members = members,
                    meals = meals,
                    expenses = expenses,
                    deposits = deposits,
                    notices = notices,
                    auditLogs = auditLogs,
                    backups = backups,
                    onUpdateProfilePhoto = { uri -> viewModel.updateProfilePhoto(uri) },
                    onUpdateProfileDetails = { name, phone, messName, onSuccess, onError ->
                        viewModel.updateProfileDetails(name, phone, messName, onSuccess, onError)
                    },
                    onUpdateMealSystem = { count, slots, customName, cycleStart, cycleEnd, allowSelfMeal, onSuccess, onError ->
                        viewModel.updateMealSystem(
                            mealCountPerDay = count,
                            enabledMealSlots = slots,
                            customMealName = customName,
                            cycleStartDate = cycleStart,
                            cycleEndDate = cycleEnd,
                            allowMemberSelfMeal = allowSelfMeal,
                            onSuccess = onSuccess,
                            onError = onError
                        )
                    },
                    onAssignMemberRole = { targetUid, newRole, onSuccess, onError ->
                        viewModel.assignMemberRole(targetUid, newRole, onSuccess, onError)
                    },
                    onTransferOwnership = { targetUid, onSuccess, onError ->
                        viewModel.transferAdminOwnership(targetUid, onSuccess, onError)
                    },
                    onAddMeal = { uid, mName, date, b, l, d, s, reason, onSuccess, onError ->
                        viewModel.addDailyMeals(uid, mName, date, b, l, d, s, reason, onSuccess, onError)
                    },
                    onDeleteMeal = { mealId, reason, onSuccess, onError ->
                        viewModel.deleteMeal(mealId, reason, onSuccess, onError)
                    },
                    onAddExpense = { amt, cat, desc, date, reason, onSuccess, onError ->
                        viewModel.addExpense(amt, cat, desc, date, reason, onSuccess, onError)
                    },
                    onDeleteExpense = { expId, reason, onSuccess, onError ->
                        viewModel.deleteExpense(expId, reason, onSuccess, onError)
                    },
                    onAddDeposit = { uid, mName, amt, date, desc, ref, onSuccess, onError ->
                        viewModel.addDeposit(uid, mName, amt, date, desc, ref, onSuccess, onError)
                    },
                    onSoftDeleteDeposit = { depositId, onSuccess, onError ->
                        viewModel.softDeleteDeposit(depositId, onSuccess, onError)
                    },
                    onPublishNotice = { title, content, isPinned, notifyAdmin, onSuccess, onError ->
                        viewModel.publishNotice(title, content, isPinned, notifyAdmin, onSuccess, onError)
                    },
                    onApproveMember = { uid, onSuccess, onError ->
                        viewModel.approveMember(uid, onSuccess, onError)
                    },
                    onRejectMember = { uid, reason, onSuccess, onError ->
                        viewModel.rejectMember(uid, reason, onSuccess, onError)
                    },
                    onSuspendMember = { uid, reason, onSuccess, onError ->
                        viewModel.suspendMember(uid, reason, onSuccess, onError)
                    },
                    onReactivateMember = { uid, onSuccess, onError ->
                        viewModel.reactivateMember(uid, onSuccess, onError)
                    },
                    onRemoveMember = { uid, reason, onSuccess, onError ->
                        viewModel.removeMember(uid, reason, onSuccess, onError)
                    },
                    onRegenerateKey = { onSuccess, onError ->
                        viewModel.regenerateSecretKey(onSuccess, onError)
                    },
                    onToggleKey = { enabled, onSuccess, onError ->
                        viewModel.toggleSecretKey(enabled, onSuccess, onError)
                    },
                    onCreateBackup = { callback ->
                        viewModel.createBackup(callback)
                    },
                    isMealSyncing = isTogglingTodayMeal,
                    onToggleTodayMeal = { isLunch, optedIn ->
                        viewModel.toggleTodayMeal(isLunch, optedIn) { err ->
                            topNotification.showError(err)
                        }
                    },
                    onToggleDailyMeal = { slot, optedIn, date ->
                        viewModel.toggleDailyMeal(slot, optedIn, date) { err ->
                            topNotification.showError(err)
                        }
                    },
                    onSetAllMembersMeals = { date, slots, turnOn, onSuccess, onError ->
                        viewModel.setAllMembersRegularMealsForDate(date, slots, turnOn, onSuccess, onError)
                    },
                    onSetSelfAllMealsOn = { date, slots, onSuccess, onError ->
                        viewModel.setSelfAllMealsOnForDate(date, slots, onSuccess, onError)
                    },
                    mealOffRequests = mealOffRequests,
                    onReviewMealOffRequest = { reqId, approved, reason, onSuccess, onError ->
                        viewModel.reviewMealOffRequest(reqId, approved, reason, onSuccess, onError)
                    },
                    leaveRequests = leaveRequests,
                    onReviewLeaveRequest = { reqId, approved, reason, onSuccess, onError ->
                        viewModel.reviewLeaveRequest(reqId, approved, reason, onSuccess, onError)
                    },
                    openNoticesSignal = openNoticesSignal,
                    openMealsSignal = openMealsSignal,
                    bazarRoster = bazarRoster,
                    cycleAdjustments = cycleAdjustments,
                    onUpdateExtendedSettings = { count, slots, customName, cycleStart, cycleEnd, allowSelfMeal, lowAlert, lowThresh, cutoffOn, bCut, lCut, dCut, cCut, onSuccess, onError ->
                        viewModel.updateMealSystem(
                            mealCountPerDay = count,
                            enabledMealSlots = slots,
                            customMealName = customName,
                            cycleStartDate = cycleStart,
                            cycleEndDate = cycleEnd,
                            allowMemberSelfMeal = allowSelfMeal,
                            lowFundAlertEnabled = lowAlert,
                            lowFundThreshold = lowThresh,
                            mealCutoffEnabled = cutoffOn,
                            breakfastCutoffHour = bCut,
                            lunchCutoffHour = lCut,
                            dinnerCutoffHour = dCut,
                            customCutoffHour = cCut,
                            onSuccess = onSuccess,
                            onError = onError
                        )
                    },
                    onAddManualMember = { name, phone, address, docType, docNum, photoUrl, openingDep, onSuccess, onError ->
                        viewModel.addManualMember(
                            name = name,
                            phone = phone,
                            address = address,
                            idDocType = docType,
                            idDocNumber = docNum,
                            photoUrl = photoUrl,
                            openingDeposit = openingDep,
                            onSuccess = { onSuccess() },
                            onError = onError
                        )
                    },
                    onUpdateManualMember = { uid, name, phone, address, docType, docNum, photoUrl, onSuccess, onError ->
                        viewModel.updateManualMember(
                            memberUid = uid,
                            name = name,
                            phone = phone,
                            address = address,
                            idDocType = docType,
                            idDocNumber = docNum,
                            photoUrl = photoUrl,
                            onSuccess = onSuccess,
                            onError = onError
                        )
                    },
                    onSaveBazarDuty = { date, mUid, note, onSuccess, onError ->
                        viewModel.saveBazarDuty(date, mUid, note, onSuccess, onError)
                    },
                    onAutoAssignBazar = { startDate, days, onSuccess, onError ->
                        viewModel.autoAssignBazarRoster(startDate, days, onSuccess, onError)
                    },
                    onToggleBazarDone = { dutyId, completed, onError ->
                        viewModel.toggleBazarCompleted(dutyId, completed, onError)
                    },
                    onDeleteBazarDuty = { dutyId, onSuccess, onError ->
                        viewModel.deleteBazarDuty(dutyId, onSuccess, onError)
                    },
                    onCloseCycle = { nextStart, nextEnd, onSuccess, onError ->
                        viewModel.closeCycleAndCarryForward(nextStart, nextEnd, onSuccess, onError)
                    },
                    onSignOut = { performSignOut() }
                )
            }
        }

        AppScreen.MEMBER_DASHBOARD -> {
            val activeSessionKey = currentProfile?.uid ?: currentUser?.uid ?: currentMess?.id ?: "member"
            key(activeSessionKey) {
                val activeMember = members.firstOrNull { it.uid == currentProfile?.uid }
                    ?: MessMember(
                        uid = currentProfile?.uid ?: "",
                        name = currentProfile?.fullName ?: "Resident",
                        email = currentProfile?.email ?: "",
                        role = currentProfile?.role ?: "MEMBER",
                        status = currentProfile?.status ?: "ACTIVE"
                    )

                MemberDashboardScreen(
                    currentMember = activeMember,
                    currentProfile = currentProfile,
                    mess = currentMess,
                    meals = meals,
                    expenses = expenses,
                    deposits = deposits,
                    notices = notices,
                    allMembers = members,
                    isMealSyncing = isTogglingTodayMeal,
                    onToggleTodayMeal = { isLunch, optedIn ->
                        viewModel.toggleTodayMeal(isLunch, optedIn) { err ->
                            topNotification.showError(err)
                        }
                    },
                    onToggleDailyMeal = { slot, optedIn, date ->
                        viewModel.toggleDailyMeal(slot, optedIn, date) { err ->
                            topNotification.showError(err)
                        }
                    },
                    onSetSelfAllMealsOn = { date, slots, onSuccess, onError ->
                        viewModel.setSelfAllMealsOnForDate(date, slots, onSuccess, onError)
                    },
                    onUpdateProfilePhoto = { uri -> viewModel.updateProfilePhoto(uri) },
                    onUpdateProfileDetails = { name, phone, messName, onSuccess, onError ->
                        viewModel.updateProfileDetails(name, phone, messName, onSuccess, onError)
                    },
                    mealOffRequests = mealOffRequests,
                    onSubmitMealOffRequest = { startDate, endDate, slots, allSlots, reason, onSuccess, onError ->
                        viewModel.submitMealOffRequest(startDate, endDate, slots, allSlots, reason, onSuccess, onError)
                    },
                    onSubmitMealRequest = { dayPlans, reason, onSuccess, onError ->
                        viewModel.submitMealRequest(dayPlans, reason, onSuccess, onError)
                    },
                    leaveRequests = leaveRequests,
                    onSubmitLeaveRequest = { reason, netBalance, onSuccess, onError ->
                        viewModel.submitLeaveRequest(reason, netBalance, onSuccess, onError)
                    },
                    openNoticesSignal = openNoticesSignal,
                    openMealsSignal = openMealsSignal,
                    bazarRoster = bazarRoster,
                    cycleAdjustments = cycleAdjustments,
                    onToggleBazarDone = { dutyId, completed, onError ->
                        viewModel.toggleBazarCompleted(dutyId, completed, onError)
                    },
                    onSignOut = { performSignOut() }
                )
            }
        }

        AppScreen.PENDING_STATUS -> {
            PendingApprovalScreen(
                onCheckStatus = {
                    val uid = currentUser?.uid ?: Firebase.auth.currentUser?.uid
                    if (uid != null) {
                        viewModel.syncAuthenticatedUser(uid) { routeUserBasedOnRole() }
                    } else {
                        routeUserBasedOnRole()
                    }
                },
                onBackToLanding = { viewModel.resetToScreen(AppScreen.LANDING) }
            )
        }

        AppScreen.REJECTED_STATUS -> {
            RejectionStatusScreen(
                reason = currentProfile?.rejectionReason,
                onBackToLanding = { viewModel.resetToScreen(AppScreen.LANDING) }
            )
        }

        AppScreen.SUSPENDED_STATUS -> {
            SuspendedStatusScreen(
                reason = currentProfile?.rejectionReason,
                onBackToLanding = { viewModel.resetToScreen(AppScreen.LANDING) }
            )
        }
    }
}

