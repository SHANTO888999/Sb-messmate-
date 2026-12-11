package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassCard
import com.example.ui.theme.*
import com.example.util.str

@Composable
fun PendingApprovalScreen(
    onCheckStatus: () -> Unit,
    onBackToLanding: () -> Unit
) {
    BaseStatusScreen(
        icon = Icons.Default.HourglassTop,
        iconColor = AmberGlow,
        title = str("approval_pending"),
        description = str("waiting_admin_approval"),
        buttonText = str("refresh_status"),
        onPrimaryClick = onCheckStatus,
        secondaryButtonText = str("back"),
        onSecondaryClick = onBackToLanding,
        testTag = "pending_approval_screen"
    )
}

@Composable
fun RejectionStatusScreen(
    reason: String?,
    onBackToLanding: () -> Unit
) {
    BaseStatusScreen(
        icon = Icons.Default.Cancel,
        iconColor = RoseGlow,
        title = str("request_declined"),
        description = reason ?: str("request_declined"),
        buttonText = str("back"),
        onPrimaryClick = onBackToLanding,
        secondaryButtonText = null,
        onSecondaryClick = null,
        testTag = "rejected_status_screen"
    )
}

@Composable
fun SuspendedStatusScreen(
    reason: String?,
    onBackToLanding: () -> Unit
) {
    BaseStatusScreen(
        icon = Icons.Default.Block,
        iconColor = RoseGlow,
        title = str("account_suspended"),
        description = reason ?: str("account_suspended"),
        buttonText = str("back"),
        onPrimaryClick = onBackToLanding,
        secondaryButtonText = null,
        onSecondaryClick = null,
        testTag = "suspended_status_screen"
    )
}

@Composable
private fun BaseStatusScreen(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    title: String,
    description: String,
    buttonText: String,
    onPrimaryClick: () -> Unit,
    secondaryButtonText: String?,
    onSecondaryClick: (() -> Unit)?,
    testTag: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Slate950, Slate900, Slate950)))
            .padding(24.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = iconColor.copy(alpha = 0.5f),
            backgroundColor = Slate850
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(iconColor.copy(alpha = 0.15f))
                        .border(2.dp, iconColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onPrimaryClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                ) {
                    Text(buttonText, fontWeight = FontWeight.Bold)
                }

                if (secondaryButtonText != null && onSecondaryClick != null) {
                    TextButton(onClick = onSecondaryClick) {
                        Text(secondaryButtonText, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun SessionRestoringScreen(
    email: String?,
    errorMessage: String?,
    onRetry: () -> Unit,
    onContinueToLanding: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Slate950, Slate900, Slate950)))
            .padding(24.dp)
            .testTag("session_restoring_screen"),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = CyanGlow.copy(alpha = 0.45f),
            backgroundColor = Slate850
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (errorMessage.isNullOrBlank()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(48.dp),
                        color = CyanGlow,
                        strokeWidth = 3.5.dp
                    )
                    Text(
                        text = str("loading"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (!email.isNullOrBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = AmberGlow,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = str("connection_failed"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("session_restore_retry_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
                    ) {
                        Text(str("retry"), fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = onContinueToLanding,
                        modifier = Modifier.testTag("session_restore_landing_button")
                    ) {
                        Text(str("home"), color = TextSecondary)
                    }
                }
            }
        }
    }
}
