package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.SessionCache
import com.example.data.model.Mess
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.PhoneInputField
import com.example.ui.components.UnifiedAuthCard
import com.example.ui.theme.*
import com.example.util.PhotoStorageHelper
import com.example.util.str
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

@Composable
fun OnboardingScreen(
    onComplete: (Mess) -> Unit,
    onBack: () -> Unit,
    onGoogleSignInClick: () -> Unit = {},
    onEmailAuthSuccess: (uid: String, email: String, passwordUsed: String) -> Unit = { _, _, _ -> },
    signInEventTick: Int = 0,
    isGoogleSignInLoading: Boolean = false,
    googleAuthError: String? = null,
    currentUserEmail: String? = null,
    currentUserName: String? = null,
    onCreateMessSubmit: (name: String, address: String, adminName: String, phone: String, email: String, limit: Int, fund: Double, photoUrl: String?, (Mess) -> Unit, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val sessionCache = remember(context) { SessionCache(context) }
    val topNotification = LocalTopNotification.current

    var step by rememberSaveable { mutableIntStateOf(1) }
    var awaitingGoogleSignInAdvance by rememberSaveable { mutableStateOf(false) }

    val activeAuthUser = Firebase.auth.currentUser
    val effectiveSignedInEmail = currentUserEmail ?: activeAuthUser?.email
    val effectiveSignedInName = currentUserName ?: activeAuthUser?.displayName

    // Account verification (Step 1 via Google Sign-In)
    var authEmail by rememberSaveable { mutableStateOf(effectiveSignedInEmail ?: "") }

    // Mess details (Step 2)
    var messName by rememberSaveable { mutableStateOf("") }
    var messAddress by rememberSaveable { mutableStateOf("") }
    var memberLimit by rememberSaveable { mutableStateOf("20") }
    var openingFund by rememberSaveable { mutableStateOf("0") }

    // Admin details & verification (Step 3)
    var adminName by rememberSaveable { mutableStateOf(effectiveSignedInName ?: "") }
    var adminPhone by rememberSaveable { mutableStateOf("") }
    var adminCountryCode by rememberSaveable { mutableStateOf("+88") }
    var adminCountryFlag by rememberSaveable { mutableStateOf("🇧🇩") }
    var adminEmail by rememberSaveable { mutableStateOf(effectiveSignedInEmail ?: "") }
    var idType by rememberSaveable { mutableStateOf("National ID Card (NID)") }
    var idNumber by rememberSaveable { mutableStateOf("") }
    var selectedProfilePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedCoverPhotoUri by remember { mutableStateOf<Uri?>(null) }

    var generatedMess by remember { mutableStateOf<Mess?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successNotice by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun notifyError(msg: String) {
        successNotice = null
        errorMessage = msg
        topNotification.showError(msg)
    }

    fun notifySuccess(msg: String) {
        errorMessage = null
        successNotice = msg
        topNotification.showSuccess(msg)
    }

    // Handle Android Back button cleanly across all steps (3 -> 2 -> 1 -> Landing)
    BackHandler {
        errorMessage = null
        successNotice = null
        if (step in 2..3) {
            step--
        } else {
            onBack()
        }
    }

    // Sync contact details whenever Google user updates, and advance ONLY after an explicit Step 1 sign-in tap
    var handledSignInTick by rememberSaveable { mutableIntStateOf(signInEventTick) }
    LaunchedEffect(signInEventTick, effectiveSignedInEmail, effectiveSignedInName) {
        effectiveSignedInEmail?.let { email ->
            if (authEmail.isBlank() || awaitingGoogleSignInAdvance) authEmail = email
            if (adminEmail.isBlank() || awaitingGoogleSignInAdvance) adminEmail = email
        }
        effectiveSignedInName?.let { dispName ->
            if (adminName.isBlank() || awaitingGoogleSignInAdvance) adminName = dispName
        }
        if (signInEventTick > handledSignInTick) {
            handledSignInTick = signInEventTick
            if (awaitingGoogleSignInAdvance && Firebase.auth.currentUser != null && step == 1) {
                awaitingGoogleSignInAdvance = false
                step = 2
                notifySuccess("Authenticated as ${effectiveSignedInEmail ?: "Google User"}")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Slate950, Slate900, Slate950))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        if (step > 1 && step < 4) step-- else onBack()
                    },
                    modifier = Modifier.testTag("onboarding_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = str("back"),
                        tint = TextPrimary
                    )
                }

                Text(
                    text = "${str("create_mess_short")} (${str("step")} ${step}/3)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Box(modifier = Modifier.size(48.dp))
            }

            // Step Indicator Progress
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (i in 1..3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (i <= step) CyanGlow else Slate700
                            )
                    )
                }
            }

            if (successNotice != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldGlow.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGlowLight)
                        Text(text = successNotice!!, color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoseGlow.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, RoseGlow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = RoseGlow)
                        Text(text = errorMessage!!, color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            // Step Content
            AnimatedContent(targetState = step, label = "OnboardingStep") { currentStep ->
                when (currentStep) {
                    1 -> Step1AccountAuth(
                        email = authEmail,
                        isAuthenticated = activeAuthUser != null && !effectiveSignedInEmail.isNullOrBlank(),
                        isSignInLoading = isGoogleSignInLoading,
                        googleAuthError = googleAuthError,
                        onGoogleSignInClick = {
                            errorMessage = null
                            successNotice = null
                            awaitingGoogleSignInAdvance = true
                            onGoogleSignInClick()
                        },
                        onEmailAuthSuccess = { uid, email, pass ->
                            errorMessage = null
                            successNotice = "Authenticated as $email"
                            authEmail = email
                            adminEmail = email
                            onEmailAuthSuccess(uid, email, pass)
                            step = 2
                        },
                        onAuthError = { msg -> notifyError(msg) },
                        onAuthNotice = { msg -> notifySuccess(msg) },
                        onContinueExisting = {
                            errorMessage = null
                            successNotice = null
                            if (authEmail.isBlank() && !effectiveSignedInEmail.isNullOrBlank()) {
                                authEmail = effectiveSignedInEmail
                            }
                            if (adminEmail.isBlank()) adminEmail = authEmail
                            step = 2
                        }
                    )

                    2 -> Step2MessDetails(
                        messName = messName,
                        onMessNameChange = {
                            messName = it
                            errorMessage = null
                        },
                        messAddress = messAddress,
                        onMessAddressChange = {
                            messAddress = it
                            errorMessage = null
                        },
                        memberLimit = memberLimit,
                        onMemberLimitChange = { memberLimit = it },
                        openingFund = openingFund,
                        onOpeningFundChange = { openingFund = it },
                        onNext = {
                            if (messName.isBlank()) {
                                notifyError("Please enter Mess Name")
                            } else if (messAddress.isBlank()) {
                                notifyError("Please enter Mess Address / Location")
                            } else {
                                errorMessage = null
                                successNotice = null
                                step = 3
                            }
                        }
                    )

                    3 -> Step3AdminInfo(
                        adminName = adminName,
                        onAdminNameChange = {
                            adminName = it
                            errorMessage = null
                        },
                        adminPhone = adminPhone,
                        onAdminPhoneChange = {
                            adminPhone = it
                            errorMessage = null
                        },
                        adminCountryCode = adminCountryCode,
                        adminCountryFlag = adminCountryFlag,
                        onCountryCodeChange = { code, flag ->
                            adminCountryCode = code
                            adminCountryFlag = flag
                        },
                        idType = idType,
                        onIdTypeChange = { idType = it },
                        idNumber = idNumber,
                        onIdNumberChange = {
                            idNumber = it
                            errorMessage = null
                        },
                        selectedProfilePhotoUri = selectedProfilePhotoUri,
                        onProfilePhotoSelected = { selectedProfilePhotoUri = it },
                        selectedCoverPhotoUri = selectedCoverPhotoUri,
                        onCoverPhotoSelected = { selectedCoverPhotoUri = it },
                        isLoading = isLoading,
                        onCreateMess = {
                            if (adminName.isBlank()) {
                                notifyError("Please enter Admin Full Name")
                            } else if (adminPhone.isBlank() || adminPhone.length != 11) {
                                notifyError("Please enter a valid 11-digit Mobile Number")
                            } else if (idNumber.isBlank()) {
                                notifyError("Please enter your ID Document Number")
                            } else {
                                isLoading = true
                                errorMessage = null
                                val effectiveEmail = adminEmail.ifBlank { authEmail.ifBlank { "admin@mess.com" } }
                                val limit = memberLimit.toIntOrNull() ?: 20
                                val fund = openingFund.toDoubleOrNull() ?: 0.0
                                val fullPhone = "$adminCountryCode $adminPhone"
                                val activeUid = Firebase.auth.currentUser?.uid.orEmpty()
                                val persistedProfile = selectedProfilePhotoUri?.let {
                                    PhotoStorageHelper.persistProfileAvatarDataUri(context, it, activeUid)
                                }
                                selectedCoverPhotoUri?.let {
                                    val persistedCover = PhotoStorageHelper.persistPickedImage(
                                        context,
                                        it,
                                        "cover_${activeUid.ifBlank { "admin" }}_${System.currentTimeMillis()}.jpg"
                                    )
                                    if (activeUid.isNotBlank()) {
                                        sessionCache.saveCoverPhotoUrl(activeUid, persistedCover)
                                    }
                                }
                                onCreateMessSubmit(
                                    messName, messAddress, adminName, fullPhone, effectiveEmail, limit, fund,
                                    persistedProfile,
                                    { created ->
                                        isLoading = false
                                        generatedMess = created
                                        step = 4
                                    },
                                    { err ->
                                        isLoading = false
                                        notifyError("Mess creation failed: $err")
                                    }
                                )
                            }
                        }
                    )

                    4 -> Step4ActivationSuccess(
                        mess = generatedMess,
                        onEnterDashboard = {
                            generatedMess?.let { onComplete(it) }
                        }
                    )
                }
            }
        }
    }
}

// ==============================================================================
// STEP 1: Account Verification (Google Sign-In + Contact Email)
// ==============================================================================
@Composable
private fun Step1AccountAuth(
    email: String,
    isAuthenticated: Boolean,
    isSignInLoading: Boolean,
    googleAuthError: String?,
    onGoogleSignInClick: () -> Unit,
    onEmailAuthSuccess: (uid: String, email: String, passwordUsed: String) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthNotice: (String) -> Unit,
    onContinueExisting: () -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_step1_list")
    ) {
        item {
            Text(
                text = str("account_signup"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
        }

        // Dual Login Method: 1) Gmail + Password  OR  2) 1-Click Sign-up with Google
        item {
            UnifiedAuthCard(
                googleButtonTag = "onboarding_google_signin_button",
                emailFieldTag = "onboarding_email_auth_input",
                passwordFieldTag = "onboarding_password_auth_input",
                submitButtonTag = "onboarding_email_auth_submit",
                googleButtonText = str("sign_up_google"),
                submitButtonText = str("continue_gmail_pass"),
                isGoogleSignInLoading = isSignInLoading,
                initialEmail = email,
                externalError = googleAuthError,
                allowCreateAccountMode = true,
                onGoogleSignInClick = onGoogleSignInClick,
                onEmailAuthSuccess = onEmailAuthSuccess,
                onAuthError = onAuthError,
                onAuthNotice = onAuthNotice
            )
        }

        if (isAuthenticated && email.isNotBlank()) {
            item {
                OutlinedButton(
                    onClick = onContinueExisting,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("onboarding_step1_next_button")
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldGlowLight, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${str("continue_as")} $email",
                        color = EmeraldGlowLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = EmeraldGlowLight, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

// ==============================================================================
// STEP 2: Mess Details Page
// ==============================================================================
@Composable
private fun Step2MessDetails(
    messName: String,
    onMessNameChange: (String) -> Unit,
    messAddress: String,
    onMessAddressChange: (String) -> Unit,
    memberLimit: String,
    onMemberLimitChange: (String) -> Unit,
    openingFund: String,
    onOpeningFundChange: (String) -> Unit,
    onNext: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Text(
                text = str("mess_details"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
        }

        // Text box 1: Mess Name
        item {
            OutlinedTextField(
                value = messName,
                onValueChange = onMessNameChange,
                label = { Text(str("mess_name_label")) },
                placeholder = { Text("Uttara Premier Mess") },
                leadingIcon = {
                    Icon(Icons.Default.Home, contentDescription = null, tint = CyanGlow)
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_mess_name"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = Slate600
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Text box 2: Mess Address / Location
        item {
            OutlinedTextField(
                value = messAddress,
                onValueChange = onMessAddressChange,
                label = { Text(str("mess_address_label")) },
                placeholder = { Text("Uttara, Dhaka") },
                leadingIcon = {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = CyanGlow)
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_mess_address"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = Slate600
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Text box 3 & 4: Max Members & Opening Fund
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = memberLimit,
                    onValueChange = onMemberLimitChange,
                    label = { Text(str("member_limit_label")) },
                    leadingIcon = {
                        Icon(Icons.Default.Group, contentDescription = null, tint = CyanGlow)
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Right) }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_member_limit"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = openingFund,
                    onValueChange = onOpeningFundChange,
                    label = { Text(str("opening_fund_label")) },
                    leadingIcon = {
                        Icon(Icons.Default.AttachMoney, contentDescription = null, tint = CyanGlow)
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            onNext()
                        }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_opening_fund"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Next Button
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onNext()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_step2_next_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
            ) {
                Text(str("proceed_next"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ==============================================================================
// STEP 3: Admin Profile & Verification (No Gmail field needed)
// ==============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Step3AdminInfo(
    adminName: String,
    onAdminNameChange: (String) -> Unit,
    adminPhone: String,
    onAdminPhoneChange: (String) -> Unit,
    adminCountryCode: String,
    adminCountryFlag: String,
    onCountryCodeChange: (code: String, flag: String) -> Unit,
    idType: String,
    onIdTypeChange: (String) -> Unit,
    idNumber: String,
    onIdNumberChange: (String) -> Unit,
    selectedProfilePhotoUri: Uri?,
    onProfilePhotoSelected: (Uri?) -> Unit,
    selectedCoverPhotoUri: Uri?,
    onCoverPhotoSelected: (Uri?) -> Unit,
    isLoading: Boolean,
    onCreateMess: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var expandedDropdown by remember { mutableStateOf(false) }

    val docOptions = listOf(
        "National ID Card (NID)",
        "College / University ID",
        "Birth Certificate",
        "Passport / Driving License"
    )

    // Launchers for Profile & Cover Photo using zero-permission Photo Picker
    val profilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        onProfilePhotoSelected(uri)
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        onCoverPhotoSelected(uri)
    }

    val isPhoneError = adminPhone.isNotBlank() && adminPhone.length != 11

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Text(
                text = str("admin_details"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
        }

        // Text box 1: Admin Full Name
        item {
            OutlinedTextField(
                value = adminName,
                onValueChange = onAdminNameChange,
                label = { Text(str("full_name_label")) },
                placeholder = { Text("Tanvir Ahmed") },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null, tint = CyanGlow)
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_admin_name"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = Slate600
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Text box 2: Mobile Number with Country Code
        item {
            PhoneInputField(
                phone = adminPhone,
                onPhoneChange = onAdminPhoneChange,
                selectedCode = adminCountryCode,
                selectedFlag = adminCountryFlag,
                onCountryCodeChange = onCountryCodeChange,
                label = str("mobile_label"),
                placeholder = "017XXXXXXXX",
                isError = isPhoneError,
                errorMessage = str("mobile_label"),
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Down) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "input_admin_phone"
            )
        }

        // Dropdown: Identification Document Type
        item {
            ExposedDropdownMenuBox(
                expanded = expandedDropdown,
                onExpandedChange = { expandedDropdown = !expandedDropdown }
            ) {
                OutlinedTextField(
                    value = idType,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(str("id_doc_type_label")) },
                    leadingIcon = {
                        Icon(Icons.Default.Badge, contentDescription = null, tint = CyanGlow)
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = Slate600
                    )
                )
                ExposedDropdownMenu(
                    expanded = expandedDropdown,
                    onDismissRequest = { expandedDropdown = false }
                ) {
                    docOptions.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt) },
                            onClick = {
                                onIdTypeChange(opt)
                                expandedDropdown = false
                            }
                        )
                    }
                }
            }
        }

        // Text box 3: Document / ID Number
        item {
            OutlinedTextField(
                value = idNumber,
                onValueChange = onIdNumberChange,
                label = { Text(str("id_doc_number_label")) },
                placeholder = { Text("NID / Student ID") },
                leadingIcon = {
                    Icon(Icons.Default.Numbers, contentDescription = null, tint = CyanGlow)
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        onCreateMess()
                    }
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_admin_id_number"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = Slate600
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // DUAL COMPACT PHOTO UPLOAD CARDS (Side-by-Side)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // PHOTO CARD 1: Profile Photo
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(115.dp)
                        .clickable {
                            profilePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = Slate850,
                    border = BorderStroke(
                        1.dp,
                        if (selectedProfilePhotoUri != null) EmeraldGlow else Slate600
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (selectedProfilePhotoUri != null) {
                            AsyncImage(
                                model = selectedProfilePhotoUri,
                                contentDescription = "Profile Photo",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = str("profile_attached"),
                                color = EmeraldGlowLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(CyanGlow.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AccountCircle, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = str("profile_photo"),
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // PHOTO CARD 2: Cover Photo (Document)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(115.dp)
                        .clickable {
                            coverPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = Slate850,
                    border = BorderStroke(
                        1.dp,
                        if (selectedCoverPhotoUri != null) EmeraldGlow else Slate600
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (selectedCoverPhotoUri != null) {
                            AsyncImage(
                                model = selectedCoverPhotoUri,
                                contentDescription = "Cover Document Photo",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = str("cover_attached"),
                                color = EmeraldGlowLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CyanGlow.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = str("cover_photo"),
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Create Mess Submit Button
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onCreateMess()
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_create_mess_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.Black)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(str("create_mess_short"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

// ==============================================================================
// STEP 4: Activation Success Screen
// ==============================================================================
@Composable
private fun Step4ActivationSuccess(
    mess: Mess?,
    onEnterDashboard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier
                .size(90.dp)
                .clip(CircleShape)
                .background(EmeraldGlow.copy(alpha = 0.2f))
                .border(2.dp, EmeraldGlow, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = EmeraldGlow,
                modifier = Modifier.size(54.dp)
            )
        }

        Text(
            text = str("mess_created"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )

        if (!mess?.name.isNullOrBlank()) {
            Text(
                text = mess!!.name,
                style = MaterialTheme.typography.bodyLarge,
                color = CyanGlowLight,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        // Reveal Secret Key
        GlassCard(
            borderColor = EmeraldGlow.copy(alpha = 0.6f),
            backgroundColor = Slate850,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = str("secret_key").uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldGlowLight,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = mess?.secretKey ?: "MESS-XXXX-YYYY",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    letterSpacing = 2.sp
                )
            }
        }

        Button(
            onClick = onEnterDashboard,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_enter_dashboard_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
        ) {
            Text(str("open_admin_dashboard"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}
