package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.LocalLanguage

enum class DashboardBottomNavItem(
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val testTag: String
) {
    DEPOSIT("Deposit", Icons.Outlined.Savings, Icons.Filled.Savings, "bottom_nav_deposit"),
    EXPENSE("Expense", Icons.Outlined.ShoppingBag, Icons.Filled.ShoppingBag, "bottom_nav_expense"),
    HOME("Home", Icons.Outlined.Home, Icons.Filled.Home, "bottom_nav_home"),
    MEAL("Meal", Icons.Outlined.Restaurant, Icons.Filled.Restaurant, "bottom_nav_meal"),
    NOTICE("Notice", Icons.Outlined.Notifications, Icons.Filled.Notifications, "bottom_nav_notice")
}

private val NavBarBgTop = Color(0xF20D232A)
private val NavBarBgBottom = Color(0xF7071419)
private val LensFillTop = Color(0x5522D3EE)
private val LensFillMid = Color(0x380E7490)
private val LensFillBottom = Color(0x2206B6D4)

/**
 * Design 2 · DARK NEON LENS Bottom Navigation Bar
 * Features a dark teal-glass floating capsule with a glowing neon cyan lens
 * that glides smoothly to whichever of the 5 tabs (Deposit, Expense, Home, Meal, Notice) is active.
 */
@Composable
fun DarkNeonLensBottomBar(
    selectedItem: DashboardBottomNavItem?,
    onSelectItem: (DashboardBottomNavItem) -> Unit,
    noticeCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val items = DashboardBottomNavItem.entries
    val selectedIndex = items.indexOf(selectedItem)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .height(74.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(37.dp),
                    ambientColor = CyanGlow.copy(alpha = 0.25f),
                    spotColor = CyanGlow.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(37.dp))
                .background(
                    Brush.verticalGradient(listOf(NavBarBgTop, NavBarBgBottom))
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            CyanGlow.copy(alpha = 0.35f),
                            CyanGlow.copy(alpha = 0.12f)
                        )
                    ),
                    shape = RoundedCornerShape(37.dp)
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val slotWidth = maxWidth / items.size

                if (selectedIndex >= 0) {
                    val lensOffsetX by animateDpAsState(
                        targetValue = slotWidth * selectedIndex,
                        animationSpec = spring(
                            dampingRatio = 0.74f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "dark_neon_lens_offset"
                    )

                    // Glowing Dark Neon Lens Pill
                    Box(
                        modifier = Modifier
                            .offset(x = lensOffsetX)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp, vertical = 1.dp)
                            .shadow(
                                elevation = 14.dp,
                                shape = RoundedCornerShape(30.dp),
                                ambientColor = CyanGlow,
                                spotColor = CyanGlow
                            )
                            .clip(RoundedCornerShape(30.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(LensFillTop, LensFillMid, LensFillBottom)
                                )
                            )
                            .border(
                                width = 1.4.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        CyanGlowLight.copy(alpha = 0.95f),
                                        CyanGlow.copy(alpha = 0.45f),
                                        CyanGlowLight.copy(alpha = 0.85f)
                                    )
                                ),
                                shape = RoundedCornerShape(30.dp)
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val isSelected = selectedItem == item
                        val tintColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else Slate300.copy(alpha = 0.78f),
                            label = "nav_item_tint"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(30.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true, color = CyanGlow),
                                    onClick = { onSelectItem(item) }
                                )
                                .testTag(item.testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        imageVector = if (isSelected) item.filledIcon else item.outlinedIcon,
                                        contentDescription = item.label,
                                        tint = tintColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    if (item == DashboardBottomNavItem.NOTICE && noticeCount > 0 && !isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .offset(x = 3.dp, y = (-2).dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(CyanGlowLight)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = item.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = tintColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean Top App Bar with the Admin / User Profile Photo at the far Top-Left.
 * Tapping the Profile opens the Side Menu Drawer containing Members, Ledger, Settings, Language & Logout.
 */
@Composable
fun DashboardTopBar(
    messName: String,
    userName: String,
    userRoleLabel: String,
    photoUrl: String?,
    isAdmin: Boolean = false,
    pendingRequestsCount: Int = 0,
    onProfileClick: () -> Unit
) {
    val initials = remember(userName) {
        userName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { if (isAdmin) "AD" else "MB" }
    }

    Surface(
        color = Color(0xEB0B1726),
        border = BorderStroke(0.6.dp, CyanGlow.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onProfileClick)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("dashboard_top_left_profile_avatar"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // TOP-LEFT: Profile Photo Avatar
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (isAdmin) listOf(CyanGlow, EmeraldGlow)
                                else listOf(CyanGlowLight, PurpleGlow)
                            )
                        )
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Slate850),
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "$userName Profile Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = initials,
                            color = CyanGlowLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                }

                // Active / Notification indicator dot
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Slate950)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(if (pendingRequestsCount > 0) AmberGlow else EmeraldGlow)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = messName.ifBlank { "SB-MessMate" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$userRoleLabel • ${userName.ifBlank { if (isAdmin) "Admin" else "Member" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanGlowLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Side Menu Drawer Sheet opened by clicking the top-left Profile Photo.
 * Features an extra-large Profile Header row at the top, plus Members, Ledger, Settings, Language, and Logout.
 */
@Composable
fun DashboardSideMenuSheet(
    messName: String,
    userName: String,
    userRoleLabel: String,
    userEmail: String,
    userPhone: String,
    photoUrl: String?,
    secretKey: String? = null,
    isAdmin: Boolean = false,
    pendingJoinRequests: Int = 0,
    onUpdateProfilePhoto: (String) -> Unit,
    onOpenMembers: () -> Unit,
    onOpenLedger: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onSignOut: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val langState = LocalLanguage.current
    val isBengali = langState.currentLanguage == AppLanguage.BENGALI

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            onUpdateProfilePhoto(it.toString())
            Toast.makeText(context, "Profile photo updated!", Toast.LENGTH_SHORT).show()
        }
    }

    val initials = remember(userName) {
        userName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { if (isAdmin) "AD" else "MB" }
    }

    ModalDrawerSheet(
        drawerContainerColor = Color(0xFF0A1422),
        drawerContentColor = TextPrimary,
        modifier = Modifier.widthIn(min = 285.dp, max = 330.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. LARGE PROFILE ROW / HERO CARD (Extra tall & prominent as requested)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF0F2033),
                border = BorderStroke(1.2.dp, CyanGlow.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    CyanGlow.copy(alpha = 0.14f),
                                    Color(0xFF0D1B2A)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Larger Profile Avatar (76.dp) with camera edit badge
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("drawer_profile_photo_picker"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            if (isAdmin) listOf(CyanGlow, EmeraldGlow)
                                            else listOf(CyanGlowLight, PurpleGlow)
                                        )
                                    )
                                    .padding(2.5.dp)
                                    .clip(CircleShape)
                                    .background(Slate850),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = "Profile Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Text(
                                        text = initials,
                                        color = CyanGlowLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Slate950)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(CyanGlow),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Change Profile Photo",
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = userName.ifBlank { if (isAdmin) "Mess Admin" else "Mess Resident" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CyanGlow.copy(alpha = 0.18f),
                                border = BorderStroke(0.8.dp, CyanGlow.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = userRoleLabel,
                                    color = CyanGlowLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Profile Metadata details inside the enlarged profile row
                    HorizontalDivider(color = CyanGlow.copy(alpha = 0.18f))

                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.HomeWork, contentDescription = null, tint = EmeraldGlowLight, modifier = Modifier.size(15.dp))
                            Text(
                                text = messName.ifBlank { "SB-MessMate" },
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (userEmail.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(15.dp))
                                Text(
                                    text = userEmail,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (userPhone.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(15.dp))
                                Text(
                                    text = userPhone,
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    if (isAdmin && !secretKey.isNullOrBlank()) {
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(secretKey))
                                Toast.makeText(context, "Secret Key Copied: $secretKey", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Slate950.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "Key: $secretKey",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Key", tint = CyanGlowLight, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "MESS MANAGEMENT & CONTROLS",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            // 2. Members Button
            SideMenuRowItem(
                title = if (isAdmin) "Members" else "Residents Directory",
                subtitle = if (isAdmin) "Approvals & resident roster" else "View active mess members",
                icon = Icons.Default.People,
                accentColor = CyanGlow,
                badgeCount = if (isAdmin) pendingJoinRequests else 0,
                testTag = "drawer_members_button",
                onClick = {
                    onCloseDrawer()
                    onOpenMembers()
                }
            )

            // 3. Ledger Button (Admin)
            if (onOpenLedger != null) {
                SideMenuRowItem(
                    title = "Ledger",
                    subtitle = "Balances, meal rates & accounts",
                    icon = Icons.Default.Assessment,
                    accentColor = EmeraldGlow,
                    testTag = "drawer_ledger_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenLedger()
                    }
                )
            }

            // 4. Settings Button (Admin)
            if (onOpenSettings != null) {
                SideMenuRowItem(
                    title = "Settings",
                    subtitle = "Mess keys, audit log & backup",
                    icon = Icons.Default.Settings,
                    accentColor = PurpleGlow,
                    testTag = "drawer_settings_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenSettings()
                    }
                )
            }

            // 5. Language Switch Button
            Surface(
                onClick = { langState.toggle() },
                shape = RoundedCornerShape(14.dp),
                color = Slate850.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, Slate700),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("drawer_language_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmberGlow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "Language",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (isBengali) "বাংলা সক্রিয়" else "English Active",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CyanGlow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (isBengali) "বাংলা" else "EN",
                            color = CyanGlowLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = Slate700.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))

            // 6. Logout Button
            Surface(
                onClick = {
                    onCloseDrawer()
                    onSignOut()
                },
                shape = RoundedCornerShape(14.dp),
                color = RoseGlow.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, RoseGlow.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag(if (isAdmin) "admin_sign_out_button" else "member_sign_out_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RoseGlow.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Logout",
                            tint = RoseGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Logout",
                            color = RoseGlow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Sign out from this device",
                            color = RoseGlow.copy(alpha = 0.78f),
                            fontSize = 11.sp
                        )
                    }
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = RoseGlow
                    )
                }
            }
        }
    }
}

@Composable
private fun SideMenuRowItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    badgeCount: Int = 0,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Slate850.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, Slate700),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }

            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(AmberGlow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
