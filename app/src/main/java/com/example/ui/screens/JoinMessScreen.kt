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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinMessScreen(
    onBack: () -> Unit,
    onGoogleSignInClick: () -> Unit = {},
    onSubmitJoinRequest: (identifier: String, secretKey: String, name: String, email: String, phone: String, address: String, idType: String, idNumber: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) -> Unit,
    onSuccessSubmitted: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var step by remember { mutableIntStateOf(1) }

    // Step 1: User Credentials
    var authEmail by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }

    // Step 2: Mess Detection
    var identifier by remember { mutableStateOf("") }
    var secretKey by remember { mutableStateOf("") }

    // Step 3: User Details & Documents
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var idType by remember { mutableStateOf("National ID Card (NID)") }
    var idNumber by remember { mutableStateOf("") }
    var profilePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var documentPhotoUri by remember { mutableStateOf<Uri?>(null) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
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

    // Active AuthStateListener for Google Sign-In auto transition to Step 2
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            if (user != null) {
                user.email?.let { email ->
                    if (authEmail.isBlank()) authEmail = email
                }
                user.displayName?.let { dispName ->
                    if (name.isBlank()) name = dispName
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
            .background(Brush.verticalGradient(listOf(Slate950, Slate900, Slate950)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        if (step > 1) step-- else onBack()
                    },
                    modifier = Modifier.testTag("join_mess_back_button")
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }

                Text(
                    text = "Join Mess (Step ${step}/3)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Box(modifier = Modifier.size(48.dp))
            }

            // Step Progress Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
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
                        .padding(bottom = 12.dp)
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

            if (successMessage != null) {
                GlassCard(
                    borderColor = EmeraldGlow,
                    backgroundColor = Slate850,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(48.dp))
                        Text(
                            text = successMessage!!,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onSuccessSubmitted,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("view_status_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black)
                        ) {
                            Text("View Request Status", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                AnimatedContent(targetState = step, label = "JoinMessStep") { currentStep ->
                    when (currentStep) {
                        1 -> JoinStep1AccountAuth(
                            email = authEmail,
                            onEmailChange = {
                                authEmail = it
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
                                    step = 2
                                }
                            }
                        )

                        2 -> JoinStep2MessDetect(
                            identifier = identifier,
                            onIdentifierChange = {
                                identifier = it
                                errorMessage = null
                            },
                            secretKey = secretKey,
                            onSecretKeyChange = {
                                secretKey = it
                                errorMessage = null
                            },
                            onNext = {
                                if (identifier.isBlank()) {
                                    notifyNotice("⚠ Please enter Mess Name or Admin Gmail")
                                } else if (secretKey.isBlank()) {
                                    notifyNotice("⚠ Please enter Mess Secret Key")
                                } else if (secretKey.trim().length < 5 || !secretKey.contains("-")) {
                                    notifyNotice("⚠ Invalid Secret Key format. Check format (e.g. MESS-XXXX-YYYY)")
                                } else {
                                    errorMessage = null
                                    step = 3
                                }
                            }
                        )

                        3 -> JoinStep3UserInfo(
                            name = name,
                            onNameChange = {
                                name = it
                                errorMessage = null
                            },
                            phone = phone,
                            onPhoneChange = {
                                phone = it
                                errorMessage = null
                            },
                            address = address,
                            onAddressChange = {
                                address = it
                                errorMessage = null
                            },
                            idType = idType,
                            onIdTypeChange = { idType = it },
                            idNumber = idNumber,
                            onIdNumberChange = {
                                idNumber = it
                                errorMessage = null
                            },
                            profilePhotoUri = profilePhotoUri,
                            onProfilePhotoSelected = { profilePhotoUri = it },
                            documentPhotoUri = documentPhotoUri,
                            onDocumentPhotoSelected = { documentPhotoUri = it },
                            isLoading = isLoading,
                            onSubmit = {
                                if (name.isBlank()) {
                                    notifyNotice("⚠ Please enter your Full Name")
                                } else if (phone.isBlank() || phone.length < 10) {
                                    notifyNotice("⚠ Please enter a valid 11-digit Mobile Number")
                                } else if (address.isBlank()) {
                                    notifyNotice("⚠ Please enter your Permanent Address")
                                } else if (idNumber.isBlank()) {
                                    notifyNotice("⚠ Please enter your ID Document Number")
                                } else {
                                    isLoading = true
                                    errorMessage = null
                                    onSubmitJoinRequest(
                                        identifier, secretKey, name, authEmail, phone, address, idType, idNumber,
                                        { msg ->
                                            isLoading = false
                                            successMessage = msg
                                        },
                                        { err ->
                                            isLoading = false
                                            notifyNotice("❌ Join request failed: $err")
                                        }
                                    )
                                }
                            }
                        )
                    }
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
// JOIN MESS - STEP 1: Account / Sign In (Gmail + Password & Google Sign-In)
// ==============================================================================
@Composable
private fun JoinStep1AccountAuth(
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
                text = "Step 1: User Account",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
            Text(
                text = "Sign in or enter your Gmail credentials to join a mess",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Gmail Text Box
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
                        .testTag("input_join_auth_email"),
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

        // Password Text Box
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
                        .testTag("input_join_auth_password"),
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

        // Next Button
        item {
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onNext()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("join_step1_next_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
            ) {
                Text("Proceed to Mess Detection", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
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
                    .testTag("join_google_signin_button"),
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
// JOIN MESS - STEP 2: Mess Detection System (Mess/Admin Gmail + Secret Key)
// ==============================================================================
@Composable
private fun JoinStep2MessDetect(
    identifier: String,
    onIdentifierChange: (String) -> Unit,
    secretKey: String,
    onSecretKeyChange: (String) -> Unit,
    onNext: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    val isKeyError = secretKey.isNotBlank() && (secretKey.length < 5 || !secretKey.contains("-"))

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Text(
                text = "Step 2: Mess Detection System",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
            Text(
                text = "Identify your mess using Mess Name or Admin Gmail, and Secret Key",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Text Box 1: Mess Name or Admin Gmail
        item {
            OutlinedTextField(
                value = identifier,
                onValueChange = onIdentifierChange,
                label = { Text("Mess Name or Admin Gmail") },
                placeholder = { Text("e.g. Uttara Premier Mess or manager@gmail.com") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = CyanGlow)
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
                    .testTag("input_join_mess_identifier"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = Slate600
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Text Box 2: Mess Secret Key
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = secretKey,
                    onValueChange = onSecretKeyChange,
                    label = { Text("Mess Secret Key (e.g. MESS-XXXX-YYYY)") },
                    placeholder = { Text("Enter secret key given by mess manager") },
                    leadingIcon = {
                        Icon(Icons.Default.VpnKey, contentDescription = null, tint = if (isKeyError) RoseGlow else CyanGlow)
                    },
                    isError = isKeyError,
                    keyboardOptions = KeyboardOptions(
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
                        .testTag("input_join_secret_key"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isKeyError) RoseGlow else CyanGlow,
                        unfocusedBorderColor = if (isKeyError) RoseGlow else Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                if (isKeyError) {
                    Text(
                        text = "Secret Key format should look like MESS-XXXX-YYYY",
                        color = RoseGlow,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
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
                    .testTag("join_step2_next_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
            ) {
                Text("Proceed to User Information", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ==============================================================================
// JOIN MESS - STEP 3: User Profile & Photos (Full Name, Phone, Address, ID, Photos)
// ==============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JoinStep3UserInfo(
    name: String,
    onNameChange: (String) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    idType: String,
    onIdTypeChange: (String) -> Unit,
    idNumber: String,
    onIdNumberChange: (String) -> Unit,
    profilePhotoUri: Uri?,
    onProfilePhotoSelected: (Uri?) -> Unit,
    documentPhotoUri: Uri?,
    onDocumentPhotoSelected: (Uri?) -> Unit,
    isLoading: Boolean,
    onSubmit: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var expandedDropdown by remember { mutableStateOf(false) }

    val docOptions = listOf(
        "National ID Card (NID)",
        "College / University ID",
        "Birth Certificate",
        "Passport / Driving License"
    )

    // Image Launchers
    val profilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        onProfilePhotoSelected(uri)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        onDocumentPhotoSelected(uri)
    }

    val isPhoneError = phone.isNotBlank() && phone.length < 10

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Text(
                text = "Step 3: User Information & Documents",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CyanGlow
            )
            Text(
                text = "Enter your profile details and upload verification photos",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Text box 1: Full Name
        item {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text("Your Full Name") },
                placeholder = { Text("e.g. Rafiqul Islam") },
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
                    .testTag("input_member_full_name"),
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
                    value = phone,
                    onValueChange = onPhoneChange,
                    label = { Text("Mobile Number") },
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
                        .testTag("input_member_phone"),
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

        // Text box 3: Permanent Address
        item {
            OutlinedTextField(
                value = address,
                onValueChange = onAddressChange,
                label = { Text("Permanent / Home Address") },
                placeholder = { Text("Village, Upazila, District") },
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
                    .testTag("input_member_address"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = Slate600
                ),
                shape = RoundedCornerShape(12.dp)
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

        // Text box 4: Document ID Number
        item {
            OutlinedTextField(
                value = idNumber,
                onValueChange = onIdNumberChange,
                label = { Text("Document ID / Registration Number") },
                placeholder = { Text("e.g. Student ID or NID Number") },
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
                        onSubmit()
                    }
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_member_id_doc"),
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
                        if (profilePhotoUri != null) EmeraldGlow else Slate600
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (profilePhotoUri != null) {
                            AsyncImage(
                                model = profilePhotoUri,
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
                        .clickable { documentPickerLauncher.launch("image/*") },
                    shape = RoundedCornerShape(14.dp),
                    color = Slate850,
                    border = BorderStroke(
                        1.dp,
                        if (documentPhotoUri != null) EmeraldGlow else Slate600
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (documentPhotoUri != null) {
                            AsyncImage(
                                model = documentPhotoUri,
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

        // Submit Button
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSubmit()
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_join_request_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Color.Black)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.Black)
                } else {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Submit Join Request", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
