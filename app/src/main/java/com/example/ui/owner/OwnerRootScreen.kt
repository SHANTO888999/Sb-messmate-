package com.example.ui.owner

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.BackendService
import com.example.data.network.OwnerService
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate800
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun OwnerRootScreen(
    onExitOwnerPanel: () -> Unit,
    onGoogleSignInClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val ownerService = remember { OwnerService(context) }
    val backendService = remember { BackendService(context) }

    var currentRoute by remember { mutableStateOf(OwnerScreenRoute.LOGIN) }
    var isAuthorized by remember { mutableStateOf(false) }

    val currentUser = Firebase.auth.currentUser

    // Check if current logged-in user is the owner
    LaunchedEffect(currentUser) {
        if (currentUser != null && currentUser.uid == OwnerService.TARGET_OWNER_UID) {
            val res = ownerService.verifyOwnerIdentity()
            if (res.authorized) {
                isAuthorized = true
                if (currentRoute == OwnerScreenRoute.LOGIN) {
                    currentRoute = OwnerScreenRoute.DASHBOARD
                }
            }
        } else {
            isAuthorized = false
            currentRoute = OwnerScreenRoute.LOGIN
        }
    }

    BackHandler {
        if (currentRoute != OwnerScreenRoute.DASHBOARD && currentRoute != OwnerScreenRoute.LOGIN) {
            currentRoute = OwnerScreenRoute.DASHBOARD
        } else {
            onExitOwnerPanel()
        }
    }

    Scaffold(
        containerColor = Color(0xFF030712),
        topBar = {
            if (currentRoute != OwnerScreenRoute.LOGIN) {
                Surface(
                    color = Color(0xFF0B1329),
                    border = BorderStroke(1.dp, Color(0xFF1E293B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (currentRoute == OwnerScreenRoute.DASHBOARD) {
                                        onExitOwnerPanel()
                                    } else {
                                        currentRoute = OwnerScreenRoute.DASHBOARD
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Slate400
                                )
                            }

                            Column {
                                Text(
                                    text = "OWNER CONTROL PANEL",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8),
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = currentRoute.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Active status dot
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Text(
                                text = "AUTH VERIFIED",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF10B981)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    Firebase.auth.signOut()
                                    isAuthorized = false
                                    currentRoute = OwnerScreenRoute.LOGIN
                                    onExitOwnerPanel()
                                },
                                modifier = Modifier.testTag("owner_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign Out",
                                    tint = Slate400,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (currentRoute != OwnerScreenRoute.LOGIN) {
                NavigationBar(
                    containerColor = Color(0xFF0F172A),
                    tonalElevation = 8.dp,
                    modifier = Modifier.border(BorderStroke(1.dp, Color(0xFF1E293B)))
                ) {
                    NavigationBarItem(
                        selected = currentRoute == OwnerScreenRoute.DASHBOARD,
                        onClick = { currentRoute = OwnerScreenRoute.DASHBOARD },
                        icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                        label = { Text("Overview", fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF38BDF8),
                            selectedTextColor = Color(0xFF38BDF8),
                            indicatorColor = Color(0xFF0284C7).copy(alpha = 0.25f),
                            unselectedIconColor = Slate400,
                            unselectedTextColor = Slate400
                        )
                    )

                    NavigationBarItem(
                        selected = currentRoute == OwnerScreenRoute.EMAIL_SETTINGS,
                        onClick = { currentRoute = OwnerScreenRoute.EMAIL_SETTINGS },
                        icon = { Icon(Icons.Default.Email, contentDescription = null) },
                        label = { Text("Email", fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF06B6D4),
                            selectedTextColor = Color(0xFF06B6D4),
                            indicatorColor = Color(0xFF06B6D4).copy(alpha = 0.25f),
                            unselectedIconColor = Slate400,
                            unselectedTextColor = Slate400
                        )
                    )

                    NavigationBarItem(
                        selected = currentRoute == OwnerScreenRoute.BACKEND_SETTINGS,
                        onClick = { currentRoute = OwnerScreenRoute.BACKEND_SETTINGS },
                        icon = { Icon(Icons.Default.CloudQueue, contentDescription = null) },
                        label = { Text("Backend", fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF3B82F6),
                            selectedTextColor = Color(0xFF3B82F6),
                            indicatorColor = Color(0xFF3B82F6).copy(alpha = 0.25f),
                            unselectedIconColor = Slate400,
                            unselectedTextColor = Slate400
                        )
                    )

                    NavigationBarItem(
                        selected = currentRoute == OwnerScreenRoute.FIREBASE_SETTINGS,
                        onClick = { currentRoute = OwnerScreenRoute.FIREBASE_SETTINGS },
                        icon = { Icon(Icons.Default.Storage, contentDescription = null) },
                        label = { Text("Firebase", fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFFF59E0B),
                            selectedTextColor = Color(0xFFF59E0B),
                            indicatorColor = Color(0xFFF59E0B).copy(alpha = 0.25f),
                            unselectedIconColor = Slate400,
                            unselectedTextColor = Slate400
                        )
                    )

                    NavigationBarItem(
                        selected = currentRoute == OwnerScreenRoute.SYSTEM_MONITOR,
                        onClick = { currentRoute = OwnerScreenRoute.SYSTEM_MONITOR },
                        icon = { Icon(Icons.Default.Analytics, contentDescription = null) },
                        label = { Text("Monitor", fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF10B981),
                            selectedTextColor = Color(0xFF10B981),
                            indicatorColor = Color(0xFF10B981).copy(alpha = 0.25f),
                            unselectedIconColor = Slate400,
                            unselectedTextColor = Slate400
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentRoute) {
                OwnerScreenRoute.LOGIN -> {
                    OwnerLoginScreen(
                        ownerService = ownerService,
                        onLoginSuccess = {
                            isAuthorized = true
                            currentRoute = OwnerScreenRoute.DASHBOARD
                        },
                        onGoogleSignInClick = onGoogleSignInClick,
                        onBackToApp = onExitOwnerPanel
                    )
                }

                OwnerScreenRoute.DASHBOARD -> {
                    OwnerDashboardScreen(
                        ownerService = ownerService,
                        onNavigateToRoute = { currentRoute = it }
                    )
                }

                OwnerScreenRoute.FIREBASE_SETTINGS -> {
                    OwnerFirebaseSettingsScreen(ownerService = ownerService)
                }

                OwnerScreenRoute.EMAIL_SETTINGS -> {
                    OwnerEmailSettingsScreen(ownerService = ownerService)
                }

                OwnerScreenRoute.BACKEND_SETTINGS -> {
                    OwnerBackendSettingsScreen(
                        backendService = backendService,
                        ownerService = ownerService
                    )
                }

                OwnerScreenRoute.SYSTEM_MONITOR -> {
                    OwnerSystemMonitorScreen(ownerService = ownerService)
                }
            }
        }
    }
}
