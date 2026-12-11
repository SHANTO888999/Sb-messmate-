package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.*
import kotlinx.coroutines.delay

enum class TopNotificationType {
    SUCCESS,
    ERROR,
    WARNING,
    INFO
}

@Immutable
data class TopNotificationData(
    val id: Long,
    val message: String,
    val type: TopNotificationType = TopNotificationType.INFO,
    val durationMs: Long = 3000L
)

@Stable
class TopNotificationController {
    var currentNotification by mutableStateOf<TopNotificationData?>(null)
        private set

    private var nextId = 1L

    fun show(
        message: String,
        type: TopNotificationType = TopNotificationType.INFO,
        durationMs: Long = when (type) {
            TopNotificationType.ERROR -> 4200L
            TopNotificationType.WARNING -> 3600L
            else -> 2800L
        }
    ) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        currentNotification = TopNotificationData(
            id = nextId++,
            message = clean,
            type = type,
            durationMs = durationMs
        )
    }

    fun showSuccess(message: String) = show(message, TopNotificationType.SUCCESS)
    fun showError(message: String) = show(message, TopNotificationType.ERROR)
    fun showWarning(message: String) = show(message, TopNotificationType.WARNING)
    fun showInfo(message: String) = show(message, TopNotificationType.INFO)

    fun dismiss() {
        currentNotification = null
    }
}

val LocalTopNotification = staticCompositionLocalOf { TopNotificationController() }

@Composable
fun TopNotificationHost(
    controller: TopNotificationController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val active = controller.currentNotification

    LaunchedEffect(active?.id) {
        if (active != null) {
            delay(active.durationMs)
            if (controller.currentNotification?.id == active.id) {
                controller.dismiss()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        content()

        AnimatedVisibility(
            visible = active != null,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { -it - 48 }
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { -it - 48 }
            ) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .zIndex(999f)
        ) {
            if (active != null) {
                AnimatedContent(
                    targetState = active,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "top_notification_banner_swap"
                ) { item ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        TopNotificationCard(
                            message = item.message,
                            type = item.type,
                            onDismiss = { controller.dismiss() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp)
                                .pointerInput(item.id) {
                                    var totalDragY = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { totalDragY = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            totalDragY += dragAmount
                                            if (totalDragY < -24f) {
                                                controller.dismiss()
                                            }
                                        }
                                    )
                                }
                                .testTag("top_notification_banner")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModalTopNotificationBanner(
    message: String?,
    type: TopNotificationType = TopNotificationType.ERROR,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it / 2 }) + fadeOut(),
        modifier = modifier
    ) {
        if (!message.isNullOrBlank()) {
            TopNotificationCard(
                message = message,
                type = type,
                onDismiss = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("modal_top_notification_banner")
            )
        }
    }
}

@Composable
private fun TopNotificationCard(
    message: String,
    type: TopNotificationType,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val accent: Color
    val container: Color
    val icon: ImageVector
    when (type) {
        TopNotificationType.SUCCESS -> {
            accent = EmeraldGlowLight
            container = Color(0xF50F1E22)
            icon = Icons.Default.CheckCircle
        }
        TopNotificationType.ERROR -> {
            accent = RoseGlowLight
            container = Color(0xF521121A)
            icon = Icons.Default.ErrorOutline
        }
        TopNotificationType.WARNING -> {
            accent = AmberGlowLight
            container = Color(0xF51F1A11)
            icon = Icons.Default.WarningAmber
        }
        TopNotificationType.INFO -> {
            accent = CyanGlowLight
            container = Color(0xF50F1926)
            icon = Icons.Default.Info
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shadowElevation = 10.dp,
        modifier = modifier.shadow(
            elevation = 8.dp,
            shape = RoundedCornerShape(14.dp),
            ambientColor = Color.Black.copy(alpha = 0.45f),
            spotColor = Color.Black.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = if (onDismiss != null) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = message,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
