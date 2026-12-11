package com.example.ui.components

import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.ui.theme.*
import com.example.util.AppLanguage
import com.example.util.LocalLanguage
import com.example.util.PhotoStorageHelper
import com.example.util.str

private val VerifiedBlue = Color(0xFF38BDF8)

enum class DashboardBottomNavItem(
    val labelKey: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val testTag: String
) {
    DEPOSIT("nav_deposit", Icons.Outlined.Savings, Icons.Filled.Savings, "bottom_nav_deposit"),
    EXPENSE("nav_expense", Icons.Outlined.ShoppingBag, Icons.Filled.ShoppingBag, "bottom_nav_expense"),
    HOME("nav_home", Icons.Outlined.Home, Icons.Filled.Home, "bottom_nav_home"),
    MEAL("nav_meal", Icons.Outlined.Restaurant, Icons.Filled.Restaurant, "bottom_nav_meal"),
    NOTICE("nav_notice", Icons.Outlined.Notifications, Icons.Filled.Notifications, "bottom_nav_notice"),
    LEDGER("nav_ledger", Icons.Outlined.Assessment, Icons.Filled.Assessment, "bottom_nav_ledger"),
    MEMBERS("nav_members", Icons.Outlined.People, Icons.Filled.People, "bottom_nav_members")
}

val ADMIN_BOTTOM_NAV_ITEMS = listOf(
    DashboardBottomNavItem.DEPOSIT,
    DashboardBottomNavItem.EXPENSE,
    DashboardBottomNavItem.HOME,
    DashboardBottomNavItem.MEAL,
    DashboardBottomNavItem.NOTICE
)

val MEMBER_BOTTOM_NAV_ITEMS = listOf(
    DashboardBottomNavItem.MEAL,
    DashboardBottomNavItem.EXPENSE,
    DashboardBottomNavItem.HOME,
    DashboardBottomNavItem.MEMBERS,
    DashboardBottomNavItem.NOTICE
)

private val NavBarBgTop = Color(0xF5111827)
private val NavBarBgBottom = Color(0xFA0B111C)
private val LensFillTop = Color(0x3038BDF8)
private val LensFillMid = Color(0x220EA5E9)
private val LensFillBottom = Color(0x180EA5E9)

@Composable
fun DarkNeonLensBottomBar(
    selectedItem: DashboardBottomNavItem?,
    onSelectItem: (DashboardBottomNavItem) -> Unit,
    noticeCount: Int = 0,
    items: List<DashboardBottomNavItem> = ADMIN_BOTTOM_NAV_ITEMS,
    modifier: Modifier = Modifier
) {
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
                .height(68.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(listOf(NavBarBgTop, NavBarBgBottom))
                )
                .border(
                    width = 0.75.dp,
                    color = Slate700.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val slotWidth = maxWidth / items.size

                if (selectedIndex >= 0) {
                    val lensOffsetX by animateDpAsState(
                        targetValue = slotWidth * selectedIndex,
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "dark_neon_lens_offset"
                    )

                    Box(
                        modifier = Modifier
                            .offset(x = lensOffsetX)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(LensFillTop, LensFillMid, LensFillBottom)
                                )
                            )
                            .border(
                                width = 0.75.dp,
                                color = CyanGlowLight.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(22.dp)
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val isSelected = selectedItem == item
                        val labelText = str(item.labelKey)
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
                                        contentDescription = labelText,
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
                                    text = labelText,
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
    val langState = LocalLanguage.current
    val initials = remember(userName) {
        userName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { if (isAdmin) "AD" else "MB" }
    }

    Surface(
        color = Slate900,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_top_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onProfileClick)
                    .padding(horizontal = 16.dp, vertical = 11.dp)
                    .testTag("dashboard_top_left_profile_avatar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // TOP-LEFT: Profile Photo Avatar
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Slate800)
                            .border(1.dp, Slate700.copy(alpha = 0.8f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = PhotoStorageHelper.resolveImageModel(photoUrl),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val displaySub = if (isAdmin) {
                        userName.ifBlank { langState.translateRole("ADMIN") }
                    } else {
                        "${langState.translateRole(userRoleLabel)} • ${userName.ifBlank { langState.translateRole("MEMBER") }}"
                    }
                    Text(
                        text = displaySub,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlowLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isAdmin) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = str("verified"),
                            tint = VerifiedBlue,
                            modifier = Modifier
                                .size(14.dp)
                                .testTag("topbar_admin_verified_tick")
                        )
                    }
                }
            }
            }
            HorizontalDivider(color = Slate700.copy(alpha = 0.35f), thickness = 0.6.dp)
        }
    }
}

/**
 * Half-width compact Side Menu Drawer Sheet.
 * Admin has: Profile Card (name + blue verified tick, NO role text), Members, Ledger, Meal System, Language, Settings.
 * Logout is cleanly placed in Settings rather than in the sidebar.
 */
@Composable
fun DashboardSideMenuSheet(
    messName: String,
    userName: String,
    userRoleLabel: String,
    userEmail: String,
    userPhone: String,
    photoUrl: String?,
    isAdmin: Boolean = false,
    uid: String = "",
    pendingJoinRequests: Int = 0,
    onUpdateProfilePhoto: (String) -> Unit,
    onOpenProfile: (() -> Unit)? = null,
    onOpenMembers: (() -> Unit)? = null,
    onOpenLedger: (() -> Unit)? = null,
    onOpenMealSystem: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onCloseDrawer: () -> Unit,
    onOpenMealOffRequest: (() -> Unit)? = null,
    pendingMealOffCount: Int = 0,
    onOpenRequests: (() -> Unit)? = null,
    pendingTotalRequests: Int = 0
) {
    val context = LocalContext.current
    val langState = LocalLanguage.current
    val topNotification = LocalTopNotification.current
    val isBn = langState.currentLanguage == AppLanguage.BENGALI

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            val persisted = PhotoStorageHelper.persistProfileAvatarDataUri(context, it, uid)
            onUpdateProfilePhoto(persisted)
            topNotification.showSuccess(langState.t("photo_saved"))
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
        drawerContainerColor = Slate900,
        drawerContentColor = TextPrimary,
        modifier = Modifier
            .fillMaxWidth(0.56f)
            .widthIn(min = 186.dp, max = 236.dp)
            .testTag("dashboard_side_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. COMPACT PROFILE CARD
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Slate850,
                border = BorderStroke(0.75.dp, Slate700.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (onOpenProfile != null) {
                            onCloseDrawer()
                            onOpenProfile()
                        } else {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    }
                    .testTag("drawer_profile_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    CyanGlow.copy(alpha = 0.14f),
                                    Color(0xFF0D1B2A)
                                )
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.size(34.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        if (isAdmin) listOf(CyanGlow, EmeraldGlow)
                                        else listOf(CyanGlowLight, PurpleGlow)
                                    )
                                )
                                .padding(1.5.dp)
                                .clip(CircleShape)
                                .background(Slate850),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = PhotoStorageHelper.resolveImageModel(photoUrl),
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
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = userName.ifBlank { langState.translateRole(if (isAdmin) "ADMIN" else "MEMBER") },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isAdmin) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = str("verified"),
                                    tint = VerifiedBlue,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .testTag("drawer_admin_verified_tick")
                                )
                            }
                        }
                        if (!isAdmin) {
                            Text(
                                text = langState.translateRole(userRoleLabel),
                                color = CyanGlowLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = str("edit_profile"),
                        tint = CyanGlowLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 2. Members Button (Admin only; members access Residents via Bottom Nav)
            if (isAdmin && onOpenMembers != null) {
                SideMenuRowItem(
                    title = str("tab_members"),
                    icon = Icons.Default.People,
                    accentColor = CyanGlow,
                    badgeCount = pendingJoinRequests,
                    testTag = "drawer_members_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenMembers()
                    }
                )
            }

            // 3. Ledger Button (Admin only; members access Ledger inside Meal tab)
            if (isAdmin && onOpenLedger != null) {
                SideMenuRowItem(
                    title = str("tab_ledger"),
                    icon = Icons.Default.Assessment,
                    accentColor = EmeraldGlow,
                    testTag = "drawer_ledger_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenLedger()
                    }
                )
            }

            // 4. Meal System Button (immediately after Ledger)
            if (onOpenMealSystem != null) {
                SideMenuRowItem(
                    title = str("tab_meal_system"),
                    icon = Icons.Default.RestaurantMenu,
                    accentColor = AmberGlow,
                    testTag = "drawer_meal_system_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenMealSystem()
                    }
                )
            }

            // 4.2. Requests Hub Button (Admin only: Member Requests, Meal Requests, Leave Requests)
            if (isAdmin && onOpenRequests != null) {
                SideMenuRowItem(
                    title = str("tab_requests"),
                    icon = Icons.Default.Inbox,
                    accentColor = CyanGlowLight,
                    badgeCount = pendingTotalRequests,
                    testTag = "drawer_requests_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenRequests()
                    }
                )
            }

            // 4.5. Meal Request Button (Member only)
            if (!isAdmin && onOpenMealOffRequest != null) {
                SideMenuRowItem(
                    title = str("meal_off_request"),
                    icon = Icons.Default.EditCalendar,
                    accentColor = AmberGlow,
                    badgeCount = pendingMealOffCount,
                    testTag = "drawer_meal_off_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenMealOffRequest()
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 5. Language Switch Button
            Surface(
                onClick = { langState.toggle() },
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("drawer_language_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(AmberGlow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(15.dp))
                        }
                        Text(
                            text = str("language"),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CyanGlow.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (isBn) "বাংলা" else "EN",
                            color = CyanGlowLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // 6. Settings Button (contains Mess Key, Admin Maintain & Logout)
            if (onOpenSettings != null) {
                SideMenuRowItem(
                    title = str("tab_settings"),
                    icon = Icons.Default.Settings,
                    accentColor = PurpleGlow,
                    testTag = "drawer_settings_button",
                    onClick = {
                        onCloseDrawer()
                        onOpenSettings()
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "SB-MessMate v${BuildConfig.VERSION_NAME}",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 8.dp)
                    .testTag("drawer_version_label")
            )
        }
    }
}

@Composable
private fun SideMenuRowItem(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    badgeCount: Int = 0,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
            }

            Text(
                text = title,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(AmberGlow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = Color.Black,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

data class HomeQuickActionItem(
    val label: String,
    val icon: ImageVector,
    val accentColor: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun HomeQuickActionsBar(
    items: List<HomeQuickActionItem>,
    modifier: Modifier = Modifier,
    sectionLabel: String = str("quick_actions"),
    containerTestTag: String = "home_quick_actions_row"
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(containerTestTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = sectionLabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                Surface(
                    onClick = item.onClick,
                    shape = RoundedCornerShape(14.dp),
                    color = Slate850,
                    border = BorderStroke(0.65.dp, Slate700.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 76.dp)
                        .testTag(item.testTag)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(item.accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = item.accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = item.label,
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            lineHeight = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

