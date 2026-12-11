package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SessionCache
import com.example.ui.theme.*
import com.example.util.str
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun UnifiedAuthCard(
    googleButtonTag: String,
    emailFieldTag: String = "unified_auth_email_input",
    passwordFieldTag: String = "unified_auth_password_input",
    submitButtonTag: String = "unified_auth_submit_button",
    googleButtonText: String = "Sign-up with Google",
    submitButtonText: String = "Continue with Gmail & Password",
    isGoogleSignInLoading: Boolean = false,
    initialEmail: String = "",
    externalError: String? = null,
    allowCreateAccountMode: Boolean = true,
    onGoogleSignInClick: () -> Unit,
    onEmailAuthSuccess: (uid: String, email: String, passwordUsed: String) -> Unit,
    onAuthError: (String) -> Unit = {},
    onAuthNotice: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    var emailInput by rememberSaveable { mutableStateOf(initialEmail) }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialEmail) {
        if (emailInput.isBlank() && initialEmail.isNotBlank()) {
            emailInput = initialEmail
        }
    }

    val effectiveError = inlineError ?: externalError

    fun submitEmailPassword() {
        val cleanEmail = emailInput.trim()
        val cleanPassword = passwordInput
        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            val msg = "Enter a valid email address"
            inlineError = msg
            onAuthError(msg)
            return
        }
        if (cleanPassword.length < 6) {
            val msg = "Minimum 6 characters required"
            inlineError = msg
            onAuthError(msg)
            return
        }
        focusManager.clearFocus()
        inlineError = null
        coroutineScope.launch {
            isEmailLoading = true
            try {
                val result = if (allowCreateAccountMode) {
                    try {
                        Firebase.auth.createUserWithEmailAndPassword(cleanEmail, cleanPassword).await()
                    } catch (_: FirebaseAuthUserCollisionException) {
                        Firebase.auth.signInWithEmailAndPassword(cleanEmail, cleanPassword).await()
                    }
                } else {
                    Firebase.auth.signInWithEmailAndPassword(cleanEmail, cleanPassword).await()
                }
                val user = result.user
                if (user != null) {
                    SessionCache(context).savePasswordNote(user.uid, cleanPassword)
                    onEmailAuthSuccess(user.uid, user.email ?: cleanEmail, cleanPassword)
                } else {
                    val msg = "Unable to start session"
                    inlineError = msg
                    onAuthError(msg)
                }
            } catch (_: FirebaseAuthInvalidUserException) {
                val msg = "No account found for this email"
                inlineError = msg
                onAuthError(msg)
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                val msg = "Incorrect email or password"
                inlineError = msg
                onAuthError(msg)
            } catch (e: FirebaseAuthException) {
                val msg = when (e.errorCode) {
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                        "Use $googleButtonText"
                    "ERROR_INVALID_EMAIL" ->
                        "Invalid email address"
                    "ERROR_TOO_MANY_REQUESTS" ->
                        "Too many attempts. Try again later."
                    else -> e.localizedMessage ?: "Authentication failed"
                }
                inlineError = msg
                onAuthError(msg)
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Authentication failed"
                inlineError = msg
                onAuthError(msg)
            } finally {
                isEmailLoading = false
            }
        }
    }

    fun sendResetEmail() {
        val cleanEmail = emailInput.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            val msg = "Enter your email above first"
            inlineError = msg
            onAuthError(msg)
            return
        }
        coroutineScope.launch {
            isEmailLoading = true
            try {
                Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
                inlineError = null
                onAuthNotice("Password reset link sent to $cleanEmail")
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Unable to send reset email"
                inlineError = msg
                onAuthError(msg)
            } finally {
                isEmailLoading = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Method 1: Gmail + Password Form
        GlassCard(
            borderColor = CyanGlow.copy(alpha = 0.35f),
            backgroundColor = Slate850,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        inlineError = null
                    },
                    label = { Text(str("gmail_label")) },
                    placeholder = { Text("example@gmail.com") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = CyanGlow) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(emailFieldTag),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        inlineError = null
                    },
                    label = { Text(str("password_label")) },
                    placeholder = { Text(str("min_6_chars")) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = CyanGlow) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = TextSecondary
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitEmailPassword() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(passwordFieldTag),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = Slate600
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                if (!effectiveError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RoseGlow.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, RoseGlow.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = effectiveError,
                            color = RoseGlowLight,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = { submitEmailPassword() },
                    enabled = !isEmailLoading && !isGoogleSignInLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(submitButtonTag)
                ) {
                    if (isEmailLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(str("authenticating"), fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = submitButtonText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                TextButton(
                    onClick = { sendResetEmail() },
                    enabled = !isEmailLoading && !isGoogleSignInLoading,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                ) {
                    Text(str("forgot_password"), color = CyanGlowLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Divider with "OR"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = Slate700)
            Text(
                text = str("or_divider"),
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = Slate700)
        }

        // Method 2: 1-Click Google Button ("Sign-up with Google" / "Sign-in with Google")
        Surface(
            onClick = {
                if (!isGoogleSignInLoading && !isEmailLoading) {
                    inlineError = null
                    onGoogleSignInClick()
                }
            },
            enabled = !isGoogleSignInLoading && !isEmailLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag(googleButtonTag),
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isGoogleSignInLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = Color(0xFF4285F4)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = str("connecting_google"),
                        color = Color(0xFF1E293B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                } else {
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
                        text = googleButtonText,
                        color = Color(0xFF1E293B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}
