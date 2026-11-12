package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.Mess
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    onComplete: (Mess) -> Unit,
    onBack: () -> Unit,
    onGoogleSignInClick: () -> Unit = {},
    onCreateMessSubmit: (name: String, address: String, adminName: String, phone: String, email: String, limit: Int, fund: Double, (Mess) -> Unit, (String) -> Unit) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var step by remember { mutableIntStateOf(1) }

    // Account credentials (Step 1)
    var authEmail by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }

    // Mess details (Step 2)
    var messName by remember { mutableStateOf("") }
    var messAddress by remember { mutableStateOf("") }
    var memberLimit by remember { mutableStateOf("20") }
    var openingFund by remember { mutableStateOf("0") }

    // Admin details & verification (Step 3)
    var adminName by remember { mutableStateOf("") }
    var adminPhone by remember { mutableStateOf("") }
    var adminEmail by remember { mutableStateOf("") }
    var idType by remember { mutableStateOf("National ID Card (NID)") }
    var idNumber by remember { mutableStateOf("") }
    var selectedProfilePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedCoverPhotoUri by remember { mutableStateOf<Uri?>(null) }

    var generatedMess by remember { mutableStateOf<Mess?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun notifyNotice(msg: String) {
        errorMessage = msg
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                message = msg,
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Active AuthStateListener so Google Sign-In automatically advances to Step 2
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            if (user != null) {
                user.email?.let { email ->
                    if (authEmail.isBlank()) authEmail = email
                    if (adminEmail.isBlank()) adminEmail = email
                }
                user.displayName?.let { name ->
                    if (adminName.isBlank()) adminName = name
                }
                if (step == 1) {
                    step = 2
                    notifyNotice("✔ Authenticated as ${user.email ?: "Google User"}")
                }
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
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
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }

                Text(
                    text = "Create Mess (Step ${step}/3)",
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
                        onEmailChange = {
                            authEmail = it
                            if (adminEmail.isBlank()) adminEmail = it
                            errorMessage = null
                        },
                        password = authPassword,
                        onPasswordChange = {
                            authPassword = it
                            errorMessage = null
                        },
                        onGoogleSignInClick = onGoogleSignInClick,
                        onNext = {
                            if (authEmail.isBlank()) {
                                notifyNotice("⚠ Please enter your Gmail address")
                            } else if (!authEmail.contains("@") || !authEmail.contains(".")) {
                                notifyNotice("⚠ Please enter a valid Gmail address (e.g. user@gmail.com)")
                            } else if (authPassword.isNotBlank() && authPassword.length < 6) {
                                notifyNotice("⚠ Password must be at least 6 characters long")
                            } else {
                                errorMessage = null
                                if (adminEmail.isBlank()) adminEmail = authEmail
                                step = 2
                            }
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
                                notifyNotice("⚠ Please enter Mess Name")
                            } else if (messAddress.isBlank()) {
                                notifyNotice("⚠ Please enter Mess Address / Location")
                            } else {
                                errorMessage = null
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
                                notifyNotice("⚠ Please enter Admin Full Name")
                            } else if (adminPhone.isBlank() || adminPhone.length < 10) {
                                notifyNotice("⚠ Please enter a valid 11-digit Mobile Number")
                            } else if (idNumber.isBlank()) {
                                notifyNotice("⚠ Please enter your ID Document Number")
                            } else {
                                isLoading = true
                                errorMessage = null
                                val effectiveEmail = adminEmail.ifBlank { authEmail.ifBlank { "admin@mess.com" } }
                                val limit = memberLimit.toIntOrNull() ?: 20
                                val fund = openingFund.toDoubleOrNull() ?: 0.0
                                onCreateMessSubmit(
                                    messName, messAddress, adminName, adminPhone, effectiveEmail, limit, fund,
                                    { created ->
                                        isLoading = false
                                        generatedMess = created
                                        step = 4
                                    },
                                    { err ->
                                        isLoading = false
                                        notifyNotice("❌ Mess creation failed: $err")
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

        // Snackbar Host for immediate feedback
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

// ==============================================================================
// STEP 1: Account / Sign In Page (Gmail + Password & Google Sign-In)
// ==============================================================================
@Composable
private fun Step1AccountAuth(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    onGoogleSignInClick: () -> Unit,
    onNext: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var isPasswordVisible by remember { mutableStateOf(false) }

    val isEmailError = email.isNotBlank() && (!email.contains("@") || !email.contains("."))
    val isPasswordError = password.isNotBlank() && password.length < 6

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Text(
                text = "Step 1: Admin Account",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
            Text(
                text = "Sign in or enter your Gmail credentials to create a new mess",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Gmail Text Box with real-time validation
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    label = { Text("Gmail Address") },
                    placeholder = { Text("your.email@gmail.com") },
                    leadingIcon = {
                        Icon(Icons.Default.Email, contentDescription = null, tint = if (isEmailError) RoseGlow else CyanGlow)
                    },
                    isError = isEmailError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_auth_email"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isEmailError) RoseGlow else CyanGlow,
                        unfocusedBorderColor = if (isEmailError) RoseGlow else Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                if (isEmailError) {
                    Text(
                        text = "Enter a valid Gmail address (e.g. user@gmail.com)",
                        color = RoseGlow,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        // Password Text Box with real-time validation
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = { Text("Password") },
                    placeholder = { Text("••••••••") },
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = if (isPasswordError) RoseGlow else CyanGlow)
                    },
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle password",
                                tint = TextSecondary
                            )
                        }
                    },
                    isError = isPasswordError,
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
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
                        .fillMaxWidth()
                        .testTag("input_auth_password"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isPasswordError) RoseGlow else CyanGlow,
                        unfocusedBorderColor = if (isPasswordError) RoseGlow else Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                if (isPasswordError) {
                    Text(
                        text = "Password must be at least 6 characters",
                        color = RoseGlow,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        // Proceed to Mess Details Button
        item {
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onNext()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_step1_next_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
            ) {
                Text("Proceed to Mess Details", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        // Divider OR
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Slate700)
                Text(
                    text = "OR",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = Slate700)
            }
        }

        // Google Sign-In Button
        item {
            Surface(
                onClick = onGoogleSignInClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_google_signin_button"),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape,
                        color = Color(0xFF4285F4)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("G", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Continue with Google Account",
                        color = Color(0xFF1E293B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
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
                text = "Step 2: Mess Details",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
            Text(
                text = "Enter foundational details for your mess community",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Text box 1: Mess Name
        item {
            OutlinedTextField(
                value = messName,
                onValueChange = onMessNameChange,
                label = { Text("Mess Name") },
                placeholder = { Text("e.g. Uttara Premier Bachelor Mess") },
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
                label = { Text("Mess Address / Location") },
                placeholder = { Text("e.g. House 42, Road 11, Sector 4, Uttara, Dhaka") },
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
                    label = { Text("Max Member Slots") },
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
                    label = { Text("Initial Fund (৳)") },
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
                Text("Proceed to Admin Info", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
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

    // Launchers for Profile & Cover Photo
    val profilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        onProfilePhotoSelected(uri)
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        onCoverPhotoSelected(uri)
    }

    val isPhoneError = adminPhone.isNotBlank() && adminPhone.length < 10

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Text(
                text = "Step 3: Admin & Verification Profile",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
            Text(
                text = "Enter admin details, profile photo, and NID/document photo",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Text box 1: Admin Full Name
        item {
            OutlinedTextField(
                value = adminName,
                onValueChange = onAdminNameChange,
                label = { Text("Admin Full Name") },
                placeholder = { Text("e.g. Tanvir Ahmed") },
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

        // Text box 2: Mobile Number
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = adminPhone,
                    onValueChange = onAdminPhoneChange,
                    label = { Text("Mobile Number (WhatsApp)") },
                    placeholder = { Text("017XXXXXXXX") },
                    leadingIcon = {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = if (isPhoneError) RoseGlow else CyanGlow)
                    },
                    isError = isPhoneError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_admin_phone"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isPhoneError) RoseGlow else CyanGlow,
                        unfocusedBorderColor = if (isPhoneError) RoseGlow else Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                if (isPhoneError) {
                    Text(
                        text = "Enter a valid 11-digit mobile number",
                        color = RoseGlow,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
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
                    label = { Text("ID Document Type") },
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
                label = { Text("Document ID Number / Student ID") },
                placeholder = { Text("e.g. NID or Student Registration No.") },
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
                        .clickable { profilePickerLauncher.launch("image/*") },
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
                                text = "Profile Attached",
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
                                text = "1. Profile Photo",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Personal Photo",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                // PHOTO CARD 2: Cover Photo (Document)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(115.dp)
                        .clickable { coverPickerLauncher.launch("image/*") },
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
                                text = "Cover Attached",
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
                                text = "2. Cover Photo",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "NID / ID Document",
                                color = TextSecondary,
                                fontSize = 10.sp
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
                    Text("Create Mess", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
            text = "Mess Created Successfully!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Your mess '${mess?.name ?: ""}' is now live on sb-messmate.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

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
                    text = "MESS SECRET KEY",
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
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Share this key exclusively with your members so they can join.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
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
            Text("Open Admin Dashboard", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}
