package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.UnifiedAuthCard
import com.example.ui.theme.*
import com.example.util.str

@Composable
fun LoginExistingMessScreen(
    currentUserEmail: String?,
    hasActiveMess: Boolean,
    isSyncing: Boolean = false,
    isGoogleSignInLoading: Boolean = false,
    syncErrorMessage: String? = null,
    noMessFoundNotice: String? = null,
    googleAuthError: String? = null,
    onBack: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onEmailAuthSuccess: (uid: String, email: String, passwordUsed: String) -> Unit = { _, _, _ -> },
    onCheckMessSession: () -> Unit,
    onCreateNewMessClick: () -> Unit,
    onJoinExistingMessClick: () -> Unit = {},
    onSignOutClick: () -> Unit
) {
    val topNotification = LocalTopNotification.current

    BackHandler {
        onBack()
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
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("login_existing_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = str("back"),
                        tint = TextPrimary
                    )
                }

                Text(
                    text = str("access_existing_mess"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Box(modifier = Modifier.size(48.dp))
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_existing_list")
            ) {
                item {
                    Text(
                        text = str("sign_in"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow
                    )
                }

                // Compact active-session bar when an account is already connected (never hides the login form below)
                if (currentUserEmail != null) {
                    item {
                        GlassCard(
                            borderColor = EmeraldGlow.copy(alpha = 0.5f),
                            backgroundColor = Slate850,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = EmeraldGlowLight
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = str("active_session_detected"),
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = currentUserEmail,
                                            color = CyanGlowLight,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = onSignOutClick,
                                        enabled = !isSyncing && !isGoogleSignInLoading,
                                        modifier = Modifier.testTag("login_existing_switch_account_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = str("sign_out"),
                                            tint = RoseGlow
                                        )
                                    }
                                }

                                Button(
                                    onClick = onCheckMessSession,
                                    enabled = !isSyncing && !isGoogleSignInLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("login_existing_sync_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldGlow,
                                        contentColor = Color.Black
                                    )
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.5.dp, color = Color.Black)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(str("restoring_mess"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    } else {
                                        Text(
                                            text = if (hasActiveMess) str("open_my_mess_dashboard") else "${str("restore_mess_for")} $currentUserEmail",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (!syncErrorMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = RoseGlow.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, RoseGlow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Error, contentDescription = null, tint = RoseGlow)
                                Text(
                                    text = syncErrorMessage,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (!noMessFoundNotice.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AmberGlow.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AmberGlow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = AmberGlow)
                                Text(
                                    text = noMessFoundNotice,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Always-visible Unified Dual Login System: Gmail + Password OR 1-Click Sign-in with Google
                item {
                    UnifiedAuthCard(
                        googleButtonTag = "login_existing_google_button",
                        emailFieldTag = "login_existing_email_input",
                        passwordFieldTag = "login_existing_password_input",
                        submitButtonTag = "login_existing_email_submit",
                        googleButtonText = str("sign_in_google"),
                        submitButtonText = str("login_gmail_pass"),
                        isGoogleSignInLoading = isGoogleSignInLoading || isSyncing,
                        externalError = googleAuthError,
                        allowCreateAccountMode = false,
                        onGoogleSignInClick = onGoogleSignInClick,
                        onEmailAuthSuccess = onEmailAuthSuccess,
                        onAuthNotice = { msg ->
                            topNotification.showInfo(msg)
                        }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onJoinExistingMessClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("login_existing_join_redirect"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.6f))
                        ) {
                            Text(str("join_mess"), color = EmeraldGlowLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = onCreateNewMessClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("login_existing_create_redirect"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f))
                        ) {
                            Text(str("create_mess_short"), color = CyanGlowLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
