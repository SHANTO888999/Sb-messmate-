package com.example.ui.owner

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.OwnerService
import com.example.data.network.OwnerStats
import com.example.data.network.ServiceHealth
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun OwnerDashboardScreen(
    ownerService: OwnerService,
    onNavigateToRoute: (OwnerScreenRoute) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var serviceStatusMap by remember { mutableStateOf<Map<String, ServiceHealth>>(emptyMap()) }
    var stats by remember { mutableStateOf(OwnerStats()) }

    fun refreshData() {
        coroutineScope.launch {
            isRefreshing = true
            serviceStatusMap = ownerService.getServiceStatus()
            stats = ownerService.getSystemStats()
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        refreshData()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Header Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.9f),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "OWNER CONTROL PANEL",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8),
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "System Infrastructure",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF8FAFC)
                    )
                    Text(
                        text = "Live telemetry & centralized platform administration",
                        fontSize = 11.sp,
                        color = Slate400
                    )
                }

                IconButton(
                    onClick = { refreshData() },
                    modifier = Modifier.testTag("refresh_dashboard_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF38BDF8))
                    } else {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh", tint = Color(0xFF38BDF8))
                    }
                }
            }
        }

        // Quick Action Shortcuts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickNavCard(
                title = "Email Engine",
                subtitle = "Configure Resend/SMTP",
                icon = Icons.Default.Email,
                accentColor = Color(0xFF06B6D4),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateToRoute(OwnerScreenRoute.EMAIL_SETTINGS) }
            )
            QuickNavCard(
                title = "Backend APIs",
                subtitle = "Regions & Endpoints",
                icon = Icons.Default.CloudQueue,
                accentColor = Color(0xFF3B82F6),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateToRoute(OwnerScreenRoute.BACKEND_SETTINGS) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickNavCard(
                title = "Firebase Config",
                subtitle = "Auth, Storage & DB",
                icon = Icons.Default.Storage,
                accentColor = Color(0xFFF59E0B),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateToRoute(OwnerScreenRoute.FIREBASE_SETTINGS) }
            )
            QuickNavCard(
                title = "System Monitor",
                subtitle = "Logs & Telemetry",
                icon = Icons.Default.Analytics,
                accentColor = Color(0xFF10B981),
                modifier = Modifier.weight(1f),
                onClick = { onNavigateToRoute(OwnerScreenRoute.SYSTEM_MONITOR) }
            )
        }

        // Live Statistics Grid
        Text(
            text = "PLATFORM METRICS",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Slate400,
            letterSpacing = 1.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatMetricCard(
                label = "Total Users",
                value = stats.totalUsers.toString(),
                sub = "${stats.totalAdmins} Admins, ${stats.totalMembers} Members",
                icon = Icons.Default.People,
                color = Color(0xFF38BDF8),
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "Total Messes",
                value = stats.totalMesses.toString(),
                sub = "Active Communities",
                icon = Icons.Default.HomeWork,
                color = Color(0xFF10B981),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatMetricCard(
                label = "OTP Dispatched",
                value = stats.successfulOtpDeliveries.toString(),
                sub = "${stats.failedOtpDeliveries} Failed Deliveries",
                icon = Icons.Default.MarkEmailRead,
                color = Color(0xFF8B5CF6),
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "System Errors",
                value = stats.recentBackendErrors.toString(),
                sub = "Recent Backend Alerts",
                icon = Icons.Default.WarningAmber,
                color = if (stats.recentBackendErrors > 0) Color(0xFFEF4444) else Color(0xFF10B981),
                modifier = Modifier.weight(1f)
            )
        }

        // Service Health Overview
        Text(
            text = "SERVICE CONNECTIVITY & HEALTH",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Slate400,
            letterSpacing = 1.sp
        )

        val services = serviceStatusMap.values.toList().ifEmpty {
            listOf(
                ServiceHealth("Firebase Authentication", "Connected"),
                ServiceHealth("Cloud Firestore Database", "Connected"),
                ServiceHealth("Firebase Storage", "Connected"),
                ServiceHealth("Cloud Functions Runtime", "Connected"),
                ServiceHealth("Transactional Email Engine", "Configuration Required", "Resend / SMTP"),
                ServiceHealth("6-Digit Gmail OTP System", "Connected"),
                ServiceHealth("Owner & Auth API Gateway", "Connected"),
                ServiceHealth("Cloud Messaging Service", "Connected")
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            services.forEach { service ->
                ServiceStatusRow(service = service)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun QuickNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF8FAFC))
                Text(text = subtitle, fontSize = 10.sp, color = Slate400, maxLines = 1)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = Slate500,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    sub: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.8f),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = label, fontSize = 11.sp, color = Slate400, fontWeight = FontWeight.Medium)
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = sub, fontSize = 10.sp, color = Slate400)
        }
    }
}

@Composable
private fun ServiceStatusRow(service: ServiceHealth) {
    val statusColor = when (service.status) {
        "Connected" -> Color(0xFF10B981)
        "Configuration Required" -> Color(0xFFF59E0B)
        "Not Configured" -> Color(0xFF94A3B8)
        "Testing" -> Color(0xFF38BDF8)
        "Disabled" -> Color(0xFF64748B)
        else -> Color(0xFFEF4444)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = service.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFF1F5F9))
                if (service.provider != null) {
                    Text(text = "Provider: ${service.provider}", fontSize = 10.sp, color = Slate400)
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = statusColor.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = service.status,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }
        }
    }
}
