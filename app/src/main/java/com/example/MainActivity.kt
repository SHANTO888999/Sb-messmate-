package com.example

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.data.model.MessMember
import com.example.ui.owner.OwnerRootScreen
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.Slate950
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.MessViewModel
import com.example.util.LanguageState
import com.example.util.LocalLanguage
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val languageState = remember { LanguageState() }

            CompositionLocalProvider(LocalLanguage provides languageState) {
                MyApplicationTheme {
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
                            MainAppContent(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppContent(viewModel: MessViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var currentScreen by remember { mutableStateOf(AppScreen.LANDING) }

    val currentMess by viewModel.currentMess.collectAsState()
    val currentProfile by viewModel.currentUserProfile.collectAsState()
    val summary by viewModel.financialSummary.collectAsState()
    val members by viewModel.members.collectAsState()
    val meals by viewModel.meals.collectAsState()
    val expenses by viewModel.expenses.collectAsState()
    val deposits by viewModel.deposits.collectAsState()
    val notices by viewModel.notices.collectAsState()
    val auditLogs by viewModel.auditLogs.collectAsState()
    val backups by viewModel.backups.collectAsState()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    // Role-based routing helper
    fun routeUserBasedOnRole() {
        val prof = currentProfile
        val mess = currentMess
        if (mess == null || prof == null) {
            currentScreen = AppScreen.LANDING
            return
        }
        when (prof.status) {
            "PENDING" -> currentScreen = AppScreen.PENDING_STATUS
            "REJECTED" -> currentScreen = AppScreen.REJECTED_STATUS
            "SUSPENDED" -> currentScreen = AppScreen.SUSPENDED_STATUS
            else -> {
                currentScreen = if (prof.role == "ADMIN") {
                    AppScreen.ADMIN_DASHBOARD
                } else {
                    AppScreen.MEMBER_DASHBOARD
                }
            }
        }
    }

    // Google Sign-In Handler
    fun performGoogleSignIn() {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.w("MainActivity", "default_web_client_id lookup: ${e.message}")
            "399394601820-s0ukj9d7cicl8qo7a6132p9279s6vcig.apps.googleusercontent.com"
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

        coroutineScope.launch {
            try {
                val result = credentialManager.getCredential(context as Activity, request)
                val credential = result.credential
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                    Firebase.auth.signInWithCredential(authCredential).await()
                    currentUser = Firebase.auth.currentUser
                    Toast.makeText(context, "Welcome, ${currentUser?.displayName ?: "User"}!", Toast.LENGTH_SHORT).show()
                    routeUserBasedOnRole()
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("MainActivity", "Google Sign-In cancelled: ${e.message}")
            } catch (e: Exception) {
                Log.e("MainActivity", "Google Sign-In error: ${e.message}")
                Toast.makeText(context, "Sign in status: ${e.localizedMessage ?: "Dismissed"}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun performSignOut() {
        coroutineScope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("MainActivity", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    currentUser = null
                    currentScreen = AppScreen.LANDING
                    Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    when (currentScreen) {
        AppScreen.LANDING -> {
            LandingScreen(
                onCreateMessClick = { currentScreen = AppScreen.ONBOARDING },
                onJoinMessClick = { currentScreen = AppScreen.JOIN_MESS },
                onAlreadyCreatedMessClick = { currentScreen = AppScreen.LOGIN_EXISTING },
                onGoogleSignInClick = { performGoogleSignIn() },
                onOwnerPortalClick = { currentScreen = AppScreen.OWNER_PANEL },
                isSignedIn = currentMess != null,
                currentMessName = currentMess?.name
            )
        }

        AppScreen.LOGIN_EXISTING -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            LoginExistingMessScreen(
                onBack = { currentScreen = AppScreen.LANDING },
                onGoogleSignInClick = { performGoogleSignIn() },
                onLoginSuccess = { routeUserBasedOnRole() },
                onNoMessFoundRedirectToCreate = { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    currentScreen = AppScreen.ONBOARDING
                }
            )
        }

        AppScreen.ONBOARDING -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            OnboardingScreen(
                onComplete = { mess ->
                    routeUserBasedOnRole()
                },
                onBack = { currentScreen = AppScreen.LANDING },
                onGoogleSignInClick = { performGoogleSignIn() },
                onCreateMessSubmit = { name, address, adminName, phone, email, limit, fund, photoUrl, onSuccess, onError ->
                    viewModel.createMess(name, address, adminName, phone, email, limit, fund, photoUrl, onSuccess, onError)
                }
            )
        }

        AppScreen.JOIN_MESS -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            JoinMessScreen(
                onBack = { currentScreen = AppScreen.LANDING },
                onGoogleSignInClick = { performGoogleSignIn() },
                onSubmitJoinRequest = { id, key, name, email, phone, addr, type, num, photoUrl, onSuccess, onError ->
                    viewModel.submitJoinRequest(id, key, name, email, phone, addr, type, num, photoUrl, onSuccess, onError)
                },
                onSuccessSubmitted = {
                    currentScreen = AppScreen.PENDING_STATUS
                }
            )
        }

        AppScreen.ADMIN_DASHBOARD -> {
            BackHandler { currentScreen = AppScreen.LANDING }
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
                onAddMeal = { uid, mName, date, b, l, d, s, reason ->
                    viewModel.addDailyMeals(uid, mName, date, b, l, d, s, reason)
                },
                onDeleteMeal = { mealId, reason ->
                    viewModel.deleteMeal(mealId, reason)
                },
                onAddExpense = { amt, cat, desc, date, reason ->
                    viewModel.addExpense(amt, cat, desc, date, reason)
                },
                onDeleteExpense = { expId, reason ->
                    viewModel.deleteExpense(expId, reason)
                },
                onAddDeposit = { uid, mName, amt, date, desc, ref ->
                    viewModel.addDeposit(uid, mName, amt, date, desc, ref)
                },
                onPublishNotice = { title, content, isPinned ->
                    viewModel.publishNotice(title, content, isPinned)
                },
                onApproveMember = { uid ->
                    viewModel.approveMember(uid)
                },
                onRejectMember = { uid, reason ->
                    viewModel.rejectMember(uid, reason)
                },
                onSuspendMember = { uid, reason ->
                    viewModel.suspendMember(uid, reason)
                },
                onReactivateMember = { uid ->
                    viewModel.reactivateMember(uid)
                },
                onRemoveMember = { uid, reason ->
                    viewModel.removeMember(uid, reason)
                },
                onRegenerateKey = {
                    viewModel.regenerateSecretKey()
                },
                onToggleKey = { enabled ->
                    viewModel.toggleSecretKey(enabled)
                },
                onCreateBackup = { callback ->
                    viewModel.createBackup(callback)
                },
                onSignOut = { performSignOut() }
            )
        }

        AppScreen.MEMBER_DASHBOARD -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            val activeMember = members.firstOrNull { it.uid == currentProfile?.uid }
                ?: MessMember(name = currentProfile?.fullName ?: "Resident", role = "MEMBER")

            MemberDashboardScreen(
                currentMember = activeMember,
                currentProfile = currentProfile,
                mess = currentMess,
                meals = meals,
                expenses = expenses,
                deposits = deposits,
                notices = notices,
                allMembers = members,
                onUpdateProfilePhoto = { uri -> viewModel.updateProfilePhoto(uri) },
                onSignOut = { performSignOut() }
            )
        }

        AppScreen.PENDING_STATUS -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            PendingApprovalScreen(
                onCheckStatus = { routeUserBasedOnRole() },
                onBackToLanding = { currentScreen = AppScreen.LANDING }
            )
        }

        AppScreen.REJECTED_STATUS -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            RejectionStatusScreen(
                reason = currentProfile?.rejectionReason,
                onBackToLanding = { currentScreen = AppScreen.LANDING }
            )
        }

        AppScreen.SUSPENDED_STATUS -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            SuspendedStatusScreen(
                reason = currentProfile?.rejectionReason,
                onBackToLanding = { currentScreen = AppScreen.LANDING }
            )
        }

        AppScreen.OWNER_PANEL -> {
            BackHandler { currentScreen = AppScreen.LANDING }
            OwnerRootScreen(
                onExitOwnerPanel = { currentScreen = AppScreen.LANDING },
                onGoogleSignInClick = { performGoogleSignIn() }
            )
        }
    }
}
