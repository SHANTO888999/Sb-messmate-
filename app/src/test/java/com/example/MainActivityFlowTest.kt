package com.example

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CachedSession
import com.example.data.local.SessionCache
import com.example.data.model.MealSlot
import com.example.data.model.Mess
import com.example.data.model.MessMember
import com.example.data.model.UserProfile
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.DepositsTab
import com.example.ui.screens.JoinMessScreen
import com.example.ui.screens.LoginExistingMessScreen
import com.example.ui.screens.MealsTab
import com.example.ui.screens.MemberDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.LanguageState
import com.example.util.LocalLanguage
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.auth
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("com.sb.messmate")
                    .setProjectId("sb-messmate-523be")
                    .setApiKey("fake-api-key-for-robolectric")
                    .build()
            )
        }
        Firebase.auth.signOut()
        SessionCache(context).clear()
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Firebase.auth.signOut()
        SessionCache(context).clear()
    }

    @Test
    fun onboarding_remainsAtStep1OnEntry_andBackNavigatesAcrossStepsCleanly() {
        var backedOut = false
        var tick by mutableIntStateOf(0)

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    OnboardingScreen(
                        onComplete = {},
                        onBack = { backedOut = true },
                        onGoogleSignInClick = { tick++ },
                        signInEventTick = tick,
                        isGoogleSignInLoading = false,
                        currentUserEmail = "admin@test.com",
                        currentUserName = "Admin User",
                        onCreateMessSubmit = { _, _, _, _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Even with pre-existing email props, Step 1 must stay visible on entry (no auto-jump to Step 2)
        composeRule.onNodeWithTag("onboarding_step1_list")
            .performScrollToNode(hasTestTag("onboarding_email_auth_input"))
        composeRule.onNodeWithTag("onboarding_email_auth_input").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_password_auth_input").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_step1_list")
            .performScrollToNode(hasTestTag("onboarding_email_auth_submit"))
        composeRule.onNodeWithTag("onboarding_email_auth_submit").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_step1_list")
            .performScrollToNode(hasTestTag("onboarding_google_signin_button"))
        composeRule.onNodeWithTag("onboarding_google_signin_button")
            .assertIsDisplayed()
            .assertTextContains("Sign-up with Google")
        composeRule.onNodeWithTag("input_auth_email").assertDoesNotExist()

        // Back from Step 1 invokes onBack() cleanly without finishing Activity
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        assertEquals(true, backedOut)
    }

    @Test
    fun joinMess_remainsAtStep1OnEntry_andBackNavigatesCleanly() {
        var backedOut = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    JoinMessScreen(
                        onBack = { backedOut = true },
                        onGoogleSignInClick = {},
                        signInEventTick = 0,
                        isGoogleSignInLoading = false,
                        currentUserEmail = "member@test.com",
                        currentUserName = "Resident User",
                        onSubmitJoinRequest = { _, _, _, _, _, _, _, _, _, _, _ -> },
                        onSuccessSubmitted = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("join_step1_list")
            .performScrollToNode(hasTestTag("join_email_auth_input"))
        composeRule.onNodeWithTag("join_email_auth_input").assertIsDisplayed()
        composeRule.onNodeWithTag("join_password_auth_input").assertIsDisplayed()
        composeRule.onNodeWithTag("join_step1_list")
            .performScrollToNode(hasTestTag("join_email_auth_submit"))
        composeRule.onNodeWithTag("join_email_auth_submit").assertIsDisplayed()
        composeRule.onNodeWithTag("join_step1_list")
            .performScrollToNode(hasTestTag("join_google_signin_button"))
        composeRule.onNodeWithTag("join_google_signin_button")
            .assertIsDisplayed()
            .assertTextContains("Sign-up with Google")
        composeRule.onNodeWithTag("input_join_auth_email").assertDoesNotExist()

        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        assertEquals(true, backedOut)
    }

    @Test
    fun adminDashboard_backFromAnyTabReturnsToHomeOverview_insteadOfExiting() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", address = "Dhaka", secretKey = "MESS-1234-ABCD")
        val sampleProfile = UserProfile(uid = "u1", fullName = "Admin", email = "a@test.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = sampleProfile,
                        summary = FinancialSummary(),
                        members = emptyList(),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { _, _, _ -> },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onCreateBackup = {},
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Tap Meal tab -> opens inline Meals tab (no old Add Meal dialog button)
        composeRule.onNodeWithTag("bottom_nav_meal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_meal_logging_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("open_add_meal_dialog_button").assertDoesNotExist()

        // Press system Back -> returns to Overview tab, NOT exiting
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)

        // Single back on Overview -> shows toast warning, does not finish activity
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun memberDashboard_backFromAnyTabReturnsToHomeOverview_insteadOfExiting() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", address = "Dhaka")
        val sampleMember = MessMember(uid = "u2", messId = "m1", name = "Resident", email = "r@test.com", role = "MEMBER", status = "ACTIVE")
        val sampleProfile = UserProfile(uid = "u2", fullName = "Resident", email = "r@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = sampleMember,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(sampleMember),
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Updated Member Bottom Bar: Deposit & Ledger tabs are removed; Meal, Expense, Home, Members, Notice exist
        composeRule.onNodeWithTag("bottom_nav_deposit").assertDoesNotExist()
        composeRule.onNodeWithTag("bottom_nav_ledger").assertDoesNotExist()
        composeRule.onNodeWithTag("bottom_nav_expense").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_meal").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_members").assertIsDisplayed()

        // Tap Expense tab -> shows Expenses list (read-only for Member)
        composeRule.onNodeWithTag("bottom_nav_expense").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expenses_screen").assertIsDisplayed()

        // System Back -> goes back to Home tab, does not finish
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_home_list").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun sessionCache_savesLoadsAndClearsAccuratelyByUid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = SessionCache(context)

        val session = CachedSession(
            uid = "uid-123",
            messId = "mess-abc",
            messName = "Green Mess",
            role = "ADMIN",
            status = "ACTIVE",
            fullName = "Sajid",
            email = "sajid@gmail.com",
            phone = "+8801700000000",
            photoUrl = null,
            rejectionReason = null
        )

        cache.save(session)
        val loaded = cache.loadForUid("uid-123")
        assertNotNull(loaded)
        assertEquals("mess-abc", loaded?.messId)
        assertEquals("ADMIN", loaded?.role)
        assertEquals("ACTIVE", loaded?.status)

        assertNull(cache.loadForUid("other-uid"))

        cache.clear()
        assertNull(cache.loadForUid("uid-123"))
    }

    @Test
    fun memberHomeOverview_hidesDailyMealToggleCard() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", address = "Dhaka")
        val sampleMember = MessMember(uid = "u2", messId = "m1", name = "Resident", email = "r@test.com", role = "MEMBER", status = "ACTIVE")
        val sampleProfile = UserProfile(uid = "u2", fullName = "Resident", email = "r@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = sampleMember,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(sampleMember),
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_home_list").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_meal_toggle_card").assertDoesNotExist()
    }

    @Test
    fun adminDrawer_hidesSecretKey_andOpensFacebookStyleAdminProfileWithLightbox() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = SessionCache(context)
        cache.savePasswordNote("u1", "myPass123")

        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", ownerEmail = "admin.star@gmail.com", address = "Dhaka", secretKey = "MESS-SECRET-9999")
        val sampleProfile = UserProfile(uid = "u1", fullName = "Tanvir Admin", email = "admin.star@gmail.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = sampleProfile,
                        summary = FinancialSummary(),
                        members = emptyList(),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { _, _, _ -> },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onCreateBackup = {},
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Open side menu drawer from top-left avatar
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()

        // Drawer profile card is displayed, and Secret Key is NOT inside the drawer profile card
        composeRule.onNodeWithTag("drawer_profile_card").assertIsDisplayed()
        composeRule.onNodeWithText("MESS-SECRET-9999").assertDoesNotExist()

        // Tap compact profile card -> navigates to Facebook-style Admin Profile Page
        composeRule.onNodeWithTag("drawer_profile_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_profile_screen").assertIsDisplayed()

        // Tap Cover Photo -> opens full-screen lightbox viewer and closes cleanly
        composeRule.onNodeWithTag("admin_cover_photo_box").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_photo_lightbox_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_photo_lightbox_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_photo_lightbox_dialog").assertDoesNotExist()

        // Tap Profile Photo -> opens full-screen lightbox viewer and closes cleanly
        composeRule.onNodeWithTag("admin_profile_photo_box").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_photo_lightbox_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_photo_lightbox_close").performClick()
        composeRule.waitForIdle()

        // Scroll to Edit Profile fields & verify Name + Mess Name + Phone inputs are displayed
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_name_input"))
        composeRule.onNodeWithTag("profile_edit_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_mess_name_input"))
        composeRule.onNodeWithTag("profile_edit_mess_name_input")
            .assertIsDisplayed()
            .assertTextContains("Star Mess")
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_save_button"))
        composeRule.onNodeWithTag("profile_edit_save_button").assertIsDisplayed()

        // Only Admin Gmail is locked (Mess Name is editable above)
        composeRule.onNodeWithTag("admin_profile_locked_mess_name").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("admin_profile_locked_gmail"))
        composeRule.onNodeWithTag("admin_profile_locked_gmail").assertTextContains("admin.star@gmail.com")

        // Scroll to password section & verify masked -> toggle reveals saved password
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("admin_profile_toggle_password_visibility"))
        composeRule.onNodeWithTag("admin_profile_password_value").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_profile_toggle_password_visibility").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_profile_password_value").assertTextContains("myPass123")
    }

    @Test
    fun memberDrawer_opensProfileEditPage_andSavesEditedNameAndPhone() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", ownerEmail = "admin@gmail.com", address = "Dhaka", secretKey = "MESS-SECRET-9999")
        val sampleMember = MessMember(uid = "u2", messId = "m1", name = "Rahim Uddin", email = "rahim@gmail.com", phone = "+88 01711111111", role = "MEMBER", status = "ACTIVE")
        val sampleProfile = UserProfile(uid = "u2", fullName = "Rahim Uddin", email = "rahim@gmail.com", phone = "+88 01711111111", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        var savedName: String? = null
        var savedPhone: String? = null
        var savedMessName: String? = "UNSET"

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = sampleMember,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(sampleMember),
                        onUpdateProfileDetails = { name, phone, messName, onSuccess, _ ->
                            savedName = name
                            savedPhone = phone
                            savedMessName = messName
                            onSuccess()
                        },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()

        // Drawer profile card has NO Secret Key, hides Residents/Ledger for Members, keeps Language & Settings, and opens Profile Edit Page
        composeRule.onNodeWithTag("drawer_profile_card").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_members_button").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_ledger_button").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_language_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_settings_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("MESS-SECRET-9999").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_profile_card").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_profile_screen").assertIsDisplayed()

        // Edit Name and Phone Number, then click Save
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_name_input"))
        composeRule.onNodeWithTag("profile_edit_name_input").performTextReplacement("Karim Hasan")
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_phone_input"))
        composeRule.onNodeWithTag("profile_edit_phone_input").performTextReplacement("01899999999")
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_save_button"))
        composeRule.onNodeWithTag("profile_edit_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals("Karim Hasan", savedName)
        assertEquals("+88 01899999999", savedPhone)
        assertNull(savedMessName)

        // System Back returns to Member Home instead of finishing Activity
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithTag("member_home_list").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_meal_toggle_card").assertDoesNotExist()
    }

    @Test
    fun dualModeLogin_showsGoogleAndEmailPasswordAcrossLoginScreens() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    LoginExistingMessScreen(
                        currentUserEmail = "previous@gmail.com",
                        hasActiveMess = false,
                        onBack = {},
                        onGoogleSignInClick = {},
                        onCheckMessSession = {},
                        onCreateNewMessClick = {},
                        onSignOutClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("login_existing_sync_button").assertIsDisplayed()
        composeRule.onNodeWithTag("login_existing_list")
            .performScrollToNode(hasTestTag("login_existing_email_input"))
        composeRule.onNodeWithTag("login_existing_email_input").assertIsDisplayed()
        composeRule.onNodeWithTag("login_existing_list")
            .performScrollToNode(hasTestTag("login_existing_password_input"))
        composeRule.onNodeWithTag("login_existing_password_input").assertIsDisplayed()
        composeRule.onNodeWithTag("login_existing_list")
            .performScrollToNode(hasTestTag("login_existing_email_submit"))
        composeRule.onNodeWithTag("login_existing_email_submit").assertIsDisplayed()
        composeRule.onNodeWithTag("login_existing_list")
            .performScrollToNode(hasTestTag("login_existing_google_button"))
        composeRule.onNodeWithTag("login_existing_google_button").assertIsDisplayed()
    }

    @Test
    fun sessionCache_savesCoverPhotoAndPasswordNotePerUid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = SessionCache(context)

        cache.saveCoverPhotoUrl("admin-1", "file:///data/user/0/com.sb.messmate/files/profile_media/cover.jpg")
        cache.savePasswordNote("admin-1", "secret999")

        assertEquals(
            "file:///data/user/0/com.sb.messmate/files/profile_media/cover.jpg",
            cache.loadCoverPhotoUrl("admin-1")
        )
        assertEquals("secret999", cache.loadPasswordNote("admin-1"))
        assertNull(cache.loadCoverPhotoUrl("admin-2"))
        assertNull(cache.loadPasswordNote("admin-2"))

        cache.saveCoverPhotoUrl("admin-1", null)
        cache.savePasswordNote("admin-1", null)
        assertNull(cache.loadCoverPhotoUrl("admin-1"))
        assertNull(cache.loadPasswordNote("admin-1"))
    }

    @Test
    fun adminProfile_allowsEditingMessName_whileKeepingGmailLocked() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", ownerEmail = "admin.star@gmail.com", address = "Dhaka")
        val sampleProfile = UserProfile(uid = "u1", fullName = "Tanvir Admin", email = "admin.star@gmail.com", phone = "+88 01711111111", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")

        var savedName: String? = null
        var savedMessName: String? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = sampleProfile,
                        summary = FinancialSummary(),
                        members = emptyList(),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        onUpdateProfileDetails = { name, _, messName, onSuccess, _ ->
                            savedName = name
                            savedMessName = messName
                            onSuccess()
                        },
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { _, _, _ -> },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onCreateBackup = {},
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_profile_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_mess_name_input"))
        composeRule.onNodeWithTag("profile_edit_mess_name_input").performTextReplacement("Moonlight Mess")
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_edit_save_button"))
        composeRule.onNodeWithTag("profile_edit_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals("Tanvir Admin", savedName)
        assertEquals("Moonlight Mess", savedMessName)
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("admin_profile_locked_gmail"))
        composeRule.onNodeWithTag("admin_profile_locked_gmail").assertTextContains("admin.star@gmail.com")
    }

    @Test
    fun dailyMealLoggingScreen_togglesInlineSlotsInMemberRow() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", address = "Dhaka")
        val sampleMember = MessMember(uid = "u2", messId = "m1", name = "Resident", email = "r@test.com", role = "MEMBER", status = "ACTIVE")
        val sampleProfile = UserProfile(uid = "u2", fullName = "Resident", email = "r@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        val toggledSlots = mutableListOf<Pair<MealSlot, Boolean>>()

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = sampleMember,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(sampleMember),
                        onToggleDailyMeal = { slot, optedIn, _ ->
                            toggledSlots.add(slot to optedIn)
                        },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bottom_nav_meal").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("daily_meal_logging_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("open_add_meal_dialog_button").assertDoesNotExist()
        composeRule.onNodeWithTag("meal_logger_live_board").assertDoesNotExist()

        composeRule.onNodeWithTag("meals_member_list")
            .performScrollToNode(hasTestTag("meal_member_row_u2"))
        composeRule.onNodeWithTag("meal_pill_BREAKFAST_u2", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meal_pill_LUNCH_u2", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meal_pill_DINNER_u2", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                MealSlot.BREAKFAST to true,
                MealSlot.LUNCH to true,
                MealSlot.DINNER to true
            ),
            toggledSlots
        )
    }

    @Test
    fun mealsTab_adminInlineRowLogs4MealsAndGuestCounts() {
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin", role = "ADMIN", status = "ACTIVE")
        val resident = MessMember(uid = "u2", messId = "m1", name = "Karim", role = "MEMBER", status = "ACTIVE")
        val recordedMeals = mutableListOf<List<Double>>()

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MealsTab(
                        members = listOf(adminMember, resident),
                        meals = emptyList(),
                        enabledSlots = listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM"),
                        customMealName = "Snacks",
                        isAdmin = true,
                        currentUid = "u1",
                        onAddMeal = { uid, _, _, b, l, d, s, _, onSuccess, _ ->
                            if (uid == "u2") {
                                recordedMeals.add(listOf(b, l, d, s))
                            }
                            onSuccess()
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_add_meal_dialog_button").assertDoesNotExist()
        composeRule.onNodeWithTag("meal_logger_live_board").assertDoesNotExist()

        composeRule.onNodeWithTag("meals_member_list")
            .performScrollToNode(hasTestTag("meal_member_row_u2"))
        composeRule.onNodeWithTag("meal_pill_CUSTOM_u2", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(listOf(0.0, 0.0, 0.0, 1.0)), recordedMeals)

        composeRule.onNodeWithTag("meal_expand_guest_u2", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meal_inc_LUNCH_u2", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(0.0, 1.0, 0.0, 0.0), recordedMeals.last())
    }

    @Test
    fun depositsTab_noTopButton_tapMemberOpensEntrySheet_andSoftDeleteShowsFadedRowZeroTotal() {
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin", role = "ADMIN", status = "ACTIVE")
        val resident = MessMember(uid = "u2", messId = "m1", name = "Rafiq", role = "MEMBER", status = "ACTIVE")
        val depositState = mutableStateListOf(
            com.example.data.model.Deposit(
                id = "d1",
                messId = "m1",
                memberUid = "u2",
                memberName = "Rafiq",
                amount = 800.0,
                date = com.example.util.MessDateHelper.currentMessDateIso(),
                description = "Advance"
            )
        )
        var addedAmount = 0.0
        var softDeletedId: String? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    DepositsTab(
                        deposits = depositState,
                        members = listOf(adminMember, resident),
                        isAdmin = true,
                        onAddDeposit = { _, _, amt, _, _, _, onSuccess, _ ->
                            addedAmount = amt
                            onSuccess()
                        },
                        onSoftDeleteDeposit = { id, onSuccess, _ ->
                            softDeletedId = id
                            val idx = depositState.indexOfFirst { it.id == id }
                            if (idx != -1) {
                                depositState[idx] = depositState[idx].copy(deleted = true)
                            }
                            onSuccess()
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_add_deposit_dialog_button").assertDoesNotExist()
        composeRule.onNodeWithTag("deposits_total_badge").assertTextContains("800.00", substring = true)

        // Tap member row -> Bottom sheet opens to add deposit
        composeRule.onNodeWithTag("deposits_member_list")
            .performScrollToNode(hasTestTag("deposit_member_row_u2"))
        composeRule.onNodeWithTag("deposit_member_row_u2").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deposit_entry_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("input_deposit_amount").performTextInput("500")
        composeRule.onNodeWithTag("save_deposit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(500.0, addedAmount, 0.01)

        // Tap 3-dot icon -> opens Deposit History bottom sheet and soft-deletes d1
        composeRule.onNodeWithTag("deposit_member_menu_u2", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deposit_history_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("soft_delete_deposit_d1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_soft_delete_deposit_button").performClick()
        composeRule.waitForIdle()

        assertEquals("d1", softDeletedId)
        composeRule.onNodeWithTag("deposit_history_row_d1").assertExists()
        composeRule.onNodeWithTag("deposit_deleted_badge_d1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("deposits_total_badge").assertTextContains("0.00", substring = true)
    }

    @Test
    fun noticeNotificationHelper_postsRealSystemNotification_andDeepLinksToNoticesTab() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowApp = org.robolectric.Shadows.shadowOf(context as android.app.Application)
        shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val notice = com.example.data.model.Notice(
            id = "notice-99",
            messId = "m1",
            title = "Bazar Turn",
            content = "Tomorrow morning Bazar by Karim",
            authorName = "Admin",
            authorUid = "u1"
        )
        val posted = com.example.util.NoticeNotificationHelper.showNoticeNotification(
            context = context,
            messName = "Star Mess",
            notice = notice
        )
        assertEquals(true, posted)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = org.robolectric.Shadows.shadowOf(nm)
        assertEquals(1, shadowNm.allNotifications.size)
        val notification = shadowNm.allNotifications.first()
        val pendingIntentShadow = org.robolectric.Shadows.shadowOf(notification.contentIntent)
        assertEquals(true, pendingIntentShadow.savedIntent.getBooleanExtra(com.example.util.NoticeNotificationHelper.EXTRA_OPEN_NOTICES, false))
    }

    @Test
    fun adminDrawer_isCompactWithVerifiedTick_noLogoutInDrawer_andSwitchesToBengali() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", ownerEmail = "a@test.com", secretKey = "MESS-9999")
        val sampleProfile = UserProfile(uid = "u1", fullName = "Tanvir Admin", email = "a@test.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = sampleProfile,
                        summary = FinancialSummary(),
                        members = emptyList(),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { _, _, _ -> },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dashboard_side_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_admin_verified_tick", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Mess Admin").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_members_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_ledger_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_meal_system_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_language_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_settings_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_logout_button").assertDoesNotExist()

        // Toggle language to Bengali
        composeRule.onNodeWithTag("drawer_language_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ভাষা").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("মেস ম্যানেজমেন্ট").performScrollTo().assertIsDisplayed()

        // Navigate to Members from drawer -> top profile bar disappears
        composeRule.onNodeWithTag("drawer_members_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("mess_capacity_card").assertIsDisplayed()
    }

    @Test
    fun membersTab_tapMemberCard_opensDetailModalWithDownloadButton() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", secretKey = "MESS-9999")
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin One", email = "a@test.com", phone = "+88 01700000001", role = "ADMIN", status = "ACTIVE")
        val resident = MessMember(uid = "u2", messId = "m1", name = "Rafiq Resident", email = "rafiq@gmail.com", phone = "+88 01812345678", address = "Uttara, Dhaka", role = "MEMBER", status = "ACTIVE")
        val profile = UserProfile(uid = "u1", fullName = "Admin One", email = "a@test.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = profile,
                        summary = FinancialSummary(),
                        members = listOf(adminMember, resident),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { _, _, _ -> },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_members_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mess_capacity_card").assertIsDisplayed()
        composeRule.onNodeWithTag("members_lazy_list")
            .performScrollToNode(hasTestTag("member_card_u2"))
        composeRule.onNodeWithTag("member_card_u2").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("member_detail_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("member_detail_download_photo_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("rafiq@gmail.com").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun adminLedger_personalTabShowsOnlyOwnTotals_andShowsPdfButtons() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1")
        val adminProfile = UserProfile(uid = "u1", fullName = "Admin Self", email = "a@test.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")
        val otherMember = MessMember(uid = "u2", messId = "m1", name = "Other Member", email = "o@test.com", role = "MEMBER", status = "ACTIVE")
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin Self", email = "a@test.com", role = "ADMIN", status = "ACTIVE")
        val nowIso = com.example.util.MessDateHelper.currentMessDateIso()
        val deposits = listOf(
            com.example.data.model.Deposit(id = "d1", messId = "m1", memberUid = "u2", memberName = "Other Member", amount = 5000.0, date = nowIso),
            com.example.data.model.Deposit(id = "d2", messId = "m1", memberUid = "u1", memberName = "Admin Self", amount = 1234.0, date = nowIso)
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = adminProfile,
                        summary = FinancialSummary(totalDeposits = 6234.0),
                        // Deliberately put otherMember FIRST to ensure no firstOrNull() bug!
                        members = listOf(otherMember, adminMember),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = deposits,
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { _, _, _ -> },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_ledger_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ledger_mess_list")
            .performScrollToNode(hasTestTag("ledger_download_mess_pdf_button"))
        composeRule.onNodeWithTag("ledger_download_mess_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger_tab_personal_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ledger_personal_list")
            .performScrollToNode(hasTestTag("ledger_download_personal_pdf_button"))
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("৳1234.00", substring = true).onFirst().assertExists()
        composeRule.onAllNodesWithText("৳5000.00", substring = true).assertCountEquals(0)
        composeRule.onNodeWithTag("ledger_download_personal_pdf_button").assertIsDisplayed()
    }

    @Test
    fun mealSystem_andSettingsAdminMaintain_workEndToEnd() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", secretKey = "MESS-9999")
        val adminProfile = UserProfile(uid = "u1", fullName = "Admin Self", email = "a@test.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin Self", email = "a@test.com", role = "ADMIN", status = "ACTIVE")
        val resident = MessMember(uid = "u2", messId = "m1", name = "Karim", email = "k@test.com", role = "MEMBER", status = "ACTIVE")

        var savedCount = 0
        var savedSlots = emptyList<String>()
        var savedCustomName = ""
        var savedCycleStart = ""
        var savedCycleEnd = ""
        var savedAllowSelfMeal = true
        var assignedRole: Pair<String, String>? = null
        var transferredTo: String? = null
        var signedOut = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = adminProfile,
                        summary = FinancialSummary(),
                        members = listOf(adminMember, resident),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { _, _, _ -> },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onUpdateMealSystem = { count, slots, custom, start, end, allowSelfMeal, onSuccess, _ ->
                            savedCount = count
                            savedSlots = slots
                            savedCustomName = custom
                            savedCycleStart = start
                            savedCycleEnd = end
                            savedAllowSelfMeal = allowSelfMeal
                            onSuccess()
                        },
                        onAssignMemberRole = { uid, role, onSuccess, _ ->
                            assignedRole = uid to role
                            onSuccess()
                        },
                        onTransferOwnership = { uid, onSuccess, _ ->
                            transferredTo = uid
                            onSuccess()
                        },
                        onSignOut = { signedOut = true }
                    )
                }
            }
        }

        // Open Mess Management & configure 4 meals + custom From/To month date range
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mess Management").assertExists()
        composeRule.onNodeWithTag("drawer_meal_system_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("meal_system_preset_4").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meal_system_screen")
            .performScrollToNode(hasTestTag("meal_system_custom_name_input"))
        composeRule.onNodeWithTag("meal_system_custom_name_input").performTextReplacement("Evening Tea")

        // Pick custom From day 10 and To day 9 of next month
        composeRule.onNodeWithTag("meal_system_screen")
            .performScrollToNode(hasTestTag("cycle_start_date_button"))
        composeRule.onNodeWithTag("cycle_start_date_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cycle_picker_day_10").performClick()
        composeRule.onNodeWithTag("cycle_picker_confirm").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("cycle_end_date_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cycle_picker_next_month").performClick()
        composeRule.onNodeWithTag("cycle_picker_day_9").performClick()
        composeRule.onNodeWithTag("cycle_picker_confirm").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("meal_system_screen")
            .performScrollToNode(hasTestTag("meal_system_allow_member_self_meal_switch"))
        composeRule.onNodeWithTag("meal_system_allow_member_self_meal_switch").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("meal_system_screen")
            .performScrollToNode(hasTestTag("meal_system_save_button"))
        composeRule.onNodeWithTag("meal_system_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals(4, savedCount)
        assertEquals(listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM"), savedSlots)
        assertEquals("Evening Tea", savedCustomName)
        assertEquals(true, savedCycleStart.endsWith("-10"))
        assertEquals(true, savedCycleEnd.endsWith("-09"))
        assertEquals(true, savedCycleEnd > savedCycleStart)
        assertEquals(false, savedAllowSelfMeal)

        // Open Settings -> Admin Maintain bottom sheet + Logout
        composeRule.activityRule.scenario.onActivity { act ->
            act.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_settings_screen")
            .performScrollToNode(hasTestTag("settings_admin_maintain_card"))
        composeRule.onNodeWithTag("settings_admin_maintain_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_maintain_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_maintain_list")
            .performScrollToNode(hasTestTag("admin_maintain_role_u2_CASHIER"))
        composeRule.onNodeWithTag("admin_maintain_role_u2_CASHIER").performClick()
        composeRule.waitForIdle()
        assertEquals("u2" to "CASHIER", assignedRole)

        composeRule.onNodeWithTag("admin_maintain_list")
            .performScrollToNode(hasTestTag("admin_maintain_transfer_u2"))
        composeRule.onNodeWithTag("admin_maintain_transfer_u2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_transfer_ownership_button").performClick()
        composeRule.waitForIdle()
        assertEquals("u2", transferredTo)

        // Logout button inside Settings works (transfer success already closes the bottom sheet)
        composeRule.onNodeWithTag("admin_settings_screen")
            .performScrollToNode(hasTestTag("settings_logout_button"))
        composeRule.onNodeWithTag("settings_logout_button").performClick()
        composeRule.waitForIdle()
        assertEquals(true, signedOut)
    }

    @Test
    fun messDateHelper_rollsOverAtFiveAmDaily_andBuildsSevenDayAndMonthRanges() {
        val calBeforeFiveAm = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 17, 4, 59, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val calAtFiveAm = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 17, 5, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        assertEquals("2026-11-16", com.example.util.MessDateHelper.currentMessDateIso(calBeforeFiveAm.timeInMillis))
        assertEquals("2026-11-17", com.example.util.MessDateHelper.currentMessDateIso(calAtFiveAm.timeInMillis))

        val week = com.example.util.MessDateHelper.lastSevenMessDays(calAtFiveAm.timeInMillis, isBengali = false)
        assertEquals(7, week.size)
        assertEquals("2026-11-11", week.first().isoDate)
        assertEquals("2026-11-17", week.last().isoDate)
        assertEquals(true, week.last().isToday)

        val monthDays = com.example.util.MessDateHelper.monthDatesUpToToday(calAtFiveAm.timeInMillis, isBengali = false)
        assertEquals(17, monthDays.size)
        assertEquals("01", monthDays.first().dayOfMonth)
        assertEquals("17", monthDays.last().dayOfMonth)
    }

    @Test
    fun mealsTab_hidesPageTitle_rendersSevenDayStrip_andOpensMonthlyMealSheet() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin One", role = "ADMIN", status = "ACTIVE")
        val resident = MessMember(uid = "u2", messId = "m1", name = "Hasan", role = "MEMBER", status = "ACTIVE")
        val mealEntry = com.example.data.model.MealEntry(
            id = "meal1",
            messId = "m1",
            date = messToday,
            memberUid = "u2",
            memberName = "Hasan",
            breakfast = 1.0,
            lunch = 1.0,
            dinner = 1.0
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MealsTab(
                        members = listOf(adminMember, resident),
                        meals = listOf(mealEntry),
                        isAdmin = true,
                        currentUid = "u1",
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // No page title heading at top
        composeRule.onNodeWithText("Meals").assertDoesNotExist()
        // 7-day strip displayed instead of Yesterday/Today/Tomorrow
        composeRule.onNodeWithTag("meal_week_calendar_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("meal_logger_date_yesterday").assertDoesNotExist()
        composeRule.onNodeWithTag("meal_week_day_$messToday").assertIsDisplayed()

        // Tap Monthly Log button -> opens Monthly Meal Register bottom sheet
        composeRule.onNodeWithTag("meals_monthly_register_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("monthly_meal_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("monthly_member_row_u2").assertIsDisplayed()
    }

    @Test
    fun noticesTab_hidesPageTitle_andAllowsSelectingAdminOrMembersOnlyNotificationTarget() {
        var publishedNotifyAdmin: Boolean? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    com.example.ui.screens.NoticesTab(
                        notices = emptyList(),
                        isAdmin = true,
                        onPublishNotice = { _, _, _, notifyAdmin, onSuccess, _ ->
                            publishedNotifyAdmin = notifyAdmin
                            onSuccess()
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Notices").assertDoesNotExist()

        composeRule.onNodeWithTag("open_new_notice_dialog_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_notice_title").performTextInput("Bazar Alert")
        composeRule.onNodeWithTag("input_notice_content").performTextInput("Tomorrow rice needed")
        composeRule.onNodeWithTag("notice_target_everyone").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("publish_notice_button").performClick()
        composeRule.waitForIdle()

        assertEquals(true, publishedNotifyAdmin)
    }

    @Test
    fun ledgerTab_allowsSelectingPreviousMonthCycle_andUpdatesReports() {
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1")
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin Self", email = "a@test.com", role = "ADMIN", status = "ACTIVE")
        val nowIso = com.example.util.MessDateHelper.currentMessDateIso()
        val prevCycle = com.example.util.MessDateHelper.availableLedgerCycles(
            mess = sampleMess,
            meals = emptyList(),
            expenses = emptyList(),
            deposits = emptyList()
        )[1]

        val deposits = listOf(
            com.example.data.model.Deposit(id = "d_now", messId = "m1", memberUid = "u1", memberName = "Admin Self", amount = 2500.0, date = nowIso),
            com.example.data.model.Deposit(id = "d_prev", messId = "m1", memberUid = "u1", memberName = "Admin Self", amount = 1800.0, date = prevCycle.startDate)
        )
        val expenses = listOf(
            com.example.data.model.MarketExpense(id = "e_now", messId = "m1", amount = 900.0, description = "Rice", date = nowIso),
            com.example.data.model.MarketExpense(id = "e_prev", messId = "m1", amount = 600.0, description = "Fish", date = prevCycle.startDate)
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    com.example.ui.screens.LedgerTab(
                        members = listOf(adminMember),
                        meals = emptyList(),
                        expenses = expenses,
                        deposits = deposits,
                        openingFund = 100.0,
                        currentUserId = "u1",
                        currentUserName = "Admin Self",
                        messName = "Star Mess",
                        isAdmin = true,
                        mess = sampleMess
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Current cycle totals shown first (2500 deposit, 900 expense)
        composeRule.onAllNodesWithText("৳2500.00", substring = true).onFirst().assertExists()
        composeRule.onAllNodesWithText("৳1800.00", substring = true).assertCountEquals(0)

        // Open top-left Month/Cycle selector and choose previous month
        composeRule.onNodeWithTag("ledger_cycle_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ledger_cycle_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger_cycle_option_${prevCycle.startDate}").performClick()
        composeRule.waitForIdle()

        // Previous cycle totals now shown (1800 deposit, 600 expense)
        composeRule.onAllNodesWithText("৳1800.00", substring = true).onFirst().assertExists()
        composeRule.onAllNodesWithText("৳600.00", substring = true).onFirst().assertExists()
        composeRule.onAllNodesWithText("৳2500.00", substring = true).assertCountEquals(0)
    }

    @Test
    fun messDateHelper_handlesCustomCrossMonthCycle_andPreviousCycles() {
        val customMess = Mess(
            id = "m1",
            name = "Custom Cycle Mess",
            cycleStartDate = "2026-11-10",
            cycleEndDate = "2026-12-09"
        )
        val calNov20 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 20, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        val active = com.example.util.MessDateHelper.activeCycleRange(customMess, calNov20.timeInMillis)
        assertEquals("2026-11-10", active.startDate)
        assertEquals("2026-12-09", active.endDate)
        assertEquals(30, com.example.util.MessDateHelper.daysInRangeCount(active.startDate, active.endDate))
        assertEquals(true, com.example.util.MessDateHelper.isDateInCycle("2026-11-15", active))
        assertEquals(false, com.example.util.MessDateHelper.isDateInCycle("2026-11-05", active))

        val cycles = com.example.util.MessDateHelper.availableLedgerCycles(
            mess = customMess,
            meals = emptyList(),
            expenses = emptyList(),
            deposits = emptyList(),
            nowMillis = calNov20.timeInMillis
        )
        assertEquals(6, cycles.size)
        assertEquals("2026-11-10", cycles[0].startDate)
        assertEquals("2026-10-10", cycles[1].startDate)
        assertEquals("2026-11-09", cycles[1].endDate)

        val cycleDays = com.example.util.MessDateHelper.cycleDatesUpToToday(active, calNov20.timeInMillis)
        assertEquals(11, cycleDays.size)
        assertEquals("2026-11-10", cycleDays.first().isoDate)
        assertEquals("2026-11-20", cycleDays.last().isoDate)
    }

    @Test
    fun memberDashboard_option2AndMonthlyMealHistoryTimeline_displaysDateCountAndStatus() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val activeCycle = com.example.util.MessDateHelper.activeCycleRange(null)
        val firstDayIso = activeCycle.startDate
        val sampleMess = Mess(id = "m1", name = "Star Mess", address = "Dhaka")
        val memberSelf = MessMember(uid = "u2", messId = "m1", name = "Nazmul", phone = "01711111111", role = "MEMBER", status = "ACTIVE")
        val memberOther = MessMember(
            uid = "u3",
            messId = "m1",
            name = "Hasan",
            phone = "01822222222",
            photoUrl = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
            role = "MEMBER",
            status = "ACTIVE"
        )
        val sampleProfile = UserProfile(uid = "u2", fullName = "Nazmul", email = "n@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        val meals = listOf(
            com.example.data.model.MealEntry(
                id = "m_today",
                messId = "m1",
                date = messToday,
                memberUid = "u2",
                memberName = "Nazmul",
                breakfast = 1.0,
                lunch = 1.0,
                dinner = 1.0,
                totalMeals = 3.0
            ),
            com.example.data.model.MealEntry(
                id = "m_other",
                messId = "m1",
                date = messToday,
                memberUid = "u3",
                memberName = "Hasan",
                breakfast = 0.0,
                lunch = 1.0,
                dinner = 0.0,
                totalMeals = 1.0
            )
        )
        val expenses = listOf(
            com.example.data.model.MarketExpense(
                id = "exp_1",
                messId = "m1",
                amount = 650.0,
                description = "Chicken & Rice",
                date = messToday,
                category = "CHICKEN",
                recordedBy = "Admin"
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = memberSelf,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = meals,
                        expenses = expenses,
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(memberSelf, memberOther),
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Updated Member bottom nav check: Meal • Expense • Home • Members • Notice
        composeRule.onNodeWithTag("bottom_nav_deposit").assertDoesNotExist()
        composeRule.onNodeWithTag("bottom_nav_ledger").assertDoesNotExist()
        composeRule.onNodeWithTag("bottom_nav_meal").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_expense").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_members").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_notice").assertIsDisplayed()

        // Tap Expense bottom tab -> live Admin market expenses visible in read-only mode
        composeRule.onNodeWithTag("bottom_nav_expense").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expenses_list").assertIsDisplayed()
        composeRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasText("Chicken & Rice"))
        composeRule.onNodeWithText("Chicken & Rice").assertIsDisplayed()
        composeRule.onNodeWithTag("add_expense_button").assertDoesNotExist()

        // Tap My Meal History card on Member Home -> opens Member Meal History Timeline
        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_home_list")
            .performScrollToNode(hasTestTag("member_home_meal_history_card"))
        composeRule.onNodeWithTag("member_home_meal_history_card").performClick()
        composeRule.waitForIdle()

        // Member Meal page top bar: NO Calendar button, NO selected-day count badge; HAS Daily | My History | Ledger
        composeRule.onNodeWithTag("meals_monthly_register_button").assertDoesNotExist()
        composeRule.onNodeWithTag("member_meals_mode_daily").assertIsDisplayed()
        composeRule.onNodeWithTag("member_meals_mode_history").assertIsDisplayed()
        composeRule.onNodeWithTag("member_meals_mode_ledger").assertIsDisplayed()

        composeRule.onNodeWithTag("member_meal_history_timeline").assertIsDisplayed()
        composeRule.onNodeWithTag("member_meal_history_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("meal_timeline_item_$messToday").assertIsDisplayed()
        composeRule.onNodeWithTag("meal_timeline_date_$messToday", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("meal_timeline_count_$messToday", useUnmergedTree = true)
            .assertTextContains("3 Meal", substring = true)
        composeRule.onNodeWithTag("meal_timeline_status_$messToday")
            .assertTextContains("Recorded", substring = true)

        if (firstDayIso != messToday) {
            composeRule.onNodeWithTag("member_meal_history_timeline_list")
                .performScrollToNode(hasTestTag("meal_timeline_item_$firstDayIso"))
            composeRule.onNodeWithTag("meal_timeline_status_$firstDayIso")
                .assertTextContains("No Meal", substring = true)
        }

        // Switch to Ledger inside Member Meal tab
        composeRule.onNodeWithTag("member_meals_mode_ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_meals_ledger_container").assertIsDisplayed()
        composeRule.onNodeWithTag("personal_ledger_summary_card").assertIsDisplayed()

        // Navigate to Members tab -> visit profile & inspect lightbox photo download
        composeRule.onNodeWithTag("bottom_nav_members").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_directory_list").assertIsDisplayed()
        composeRule.onNodeWithTag("member_directory_card_u3").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("member_detail_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("member_detail_download_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("member_detail_avatar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_photo_lightbox").assertIsDisplayed()
        composeRule.onNodeWithTag("member_lightbox_download_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun memberSelfMealLockedBanner_disablesSelfToggleWhileHistoricalCycleShowsLeftMembers() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val activeCal = com.example.util.MessDateHelper.parseIsoCalendar(
            com.example.util.MessDateHelper.activeCycleRange(null).startDate
        )!!
        activeCal.add(java.util.Calendar.MONTH, -1)
        val prevCycleStart = com.example.util.MessDateHelper.formatIso(activeCal)
        val prevMidCal = (activeCal.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.DAY_OF_MONTH, 15)
        }
        val prevMidDate = com.example.util.MessDateHelper.formatIso(prevMidCal)

        val lockedMess = Mess(id = "m1", name = "Star Mess", address = "Dhaka", allowMemberSelfMeal = false)
        val memberSelf = MessMember(uid = "u2", messId = "m1", name = "Nazmul", role = "MEMBER", status = "ACTIVE")
        val departedMember = MessMember(
            uid = "u_left",
            messId = "m1",
            name = "Tariq",
            role = "MEMBER",
            status = "LEFT",
            leftAt = System.currentTimeMillis()
        )
        val sampleProfile = UserProfile(uid = "u2", fullName = "Nazmul", email = "n@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        val meals = listOf(
            com.example.data.model.MealEntry(
                id = "${prevMidDate}_u2",
                messId = "m1",
                date = prevMidDate,
                memberUid = "u2",
                memberName = "Nazmul",
                lunch = 1.0,
                dinner = 1.0,
                totalMeals = 2.0
            ),
            com.example.data.model.MealEntry(
                id = "${prevMidDate}_u_left",
                messId = "m1",
                date = prevMidDate,
                memberUid = "u_left",
                memberName = "Tariq",
                breakfast = 1.0,
                lunch = 1.0,
                dinner = 1.0,
                totalMeals = 3.0
            ),
            com.example.data.model.MealEntry(
                id = "${prevMidDate}_u_deleted",
                messId = "m1",
                date = prevMidDate,
                memberUid = "u_deleted",
                memberName = "Kamal",
                lunch = 2.0,
                totalMeals = 2.0
            )
        )
        val deposits = listOf(
            com.example.data.model.Deposit(
                id = "dep_left_prev",
                messId = "m1",
                memberUid = "u_left",
                memberName = "Tariq",
                amount = 1500.0,
                date = prevMidDate,
                recordedBy = "Admin"
            )
        )
        val prevExpenses = listOf(
            com.example.data.model.MarketExpense(
                id = "exp_prev_1",
                messId = "m1",
                amount = 850.0,
                category = "FISH",
                description = "Previous Month Hilsha",
                date = prevMidDate,
                recordedBy = "Tariq (Former)",
                timestamp = System.currentTimeMillis()
            )
        )
        var toggleAttempted = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = memberSelf,
                        currentProfile = sampleProfile,
                        mess = lockedMess,
                        meals = meals,
                        expenses = prevExpenses,
                        deposits = deposits,
                        notices = emptyList(),
                        allMembers = listOf(memberSelf, departedMember),
                        onToggleDailyMeal = { _, _, _ -> toggleAttempted = true },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Open Meal tab -> locked banner visible & self-toggle disabled
        composeRule.onNodeWithTag("bottom_nav_meal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_self_meal_locked_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("meal_pill_LUNCH_u2").assertIsNotEnabled()
        composeRule.onNodeWithTag("meal_pill_LUNCH_u2").performClick()
        composeRule.waitForIdle()
        assertEquals(false, toggleAttempted)

        // Open Ledger inside Meal tab, switch to previous month and Mess view -> LEFT + deleted former members appear
        composeRule.onNodeWithTag("member_meals_mode_ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ledger_cycle_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ledger_cycle_option_$prevCycleStart").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ledger_tab_mess_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ledger_mess_list")
            .performScrollToNode(hasTestTag("ledger_member_card_u_left"))
        composeRule.onNodeWithTag("ledger_member_card_u_left").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger_member_status_u_left", useUnmergedTree = true)
            .assertTextContains("Left", substring = true)

        composeRule.onNodeWithTag("ledger_mess_list")
            .performScrollToNode(hasTestTag("ledger_member_card_u_deleted"))
        composeRule.onNodeWithTag("ledger_member_card_u_deleted").assertIsDisplayed()
        composeRule.onNodeWithText("Kamal").assertIsDisplayed()

        // Switch to Expense bottom tab and pick previous month -> past expenses recorded by former admin/member stay visible
        composeRule.onNodeWithTag("bottom_nav_expense").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expenses_cycle_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expenses_cycle_option_$prevCycleStart").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasText("Previous Month Hilsha"))
        composeRule.onNodeWithText("Previous Month Hilsha").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun memberHomeBalanceCard_showsToReceiveAndDueIndicatorsAccurately() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val sampleMess = Mess(id = "m1", name = "Star Mess", address = "Dhaka")
        val memberSelf = MessMember(uid = "u2", messId = "m1", name = "Nazmul", role = "MEMBER", status = "ACTIVE")
        val sampleProfile = UserProfile(uid = "u2", fullName = "Nazmul", email = "n@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        val meals = listOf(
            com.example.data.model.MealEntry(
                id = "${messToday}_u2",
                messId = "m1",
                date = messToday,
                memberUid = "u2",
                memberName = "Nazmul",
                lunch = 2.0,
                dinner = 2.0,
                totalMeals = 4.0
            )
        )
        // Total expense = 500 across 4 meals => rate 125.0, meal cost = 500.0
        val expenses = listOf(
            com.example.data.model.MarketExpense(
                id = "e_bal_1",
                messId = "m1",
                amount = 500.0,
                category = "GENERAL",
                description = "Monthly Bazaar",
                date = messToday,
                recordedBy = "Admin"
            )
        )
        val depositAmountState = mutableStateOf(800.0)

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = memberSelf,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = meals,
                        expenses = expenses,
                        deposits = listOf(
                            com.example.data.model.Deposit(
                                id = "d_bal_1",
                                messId = "m1",
                                memberUid = "u2",
                                memberName = "Nazmul",
                                amount = depositAmountState.value,
                                date = messToday,
                                recordedBy = "Admin"
                            )
                        ),
                        notices = emptyList(),
                        allMembers = listOf(memberSelf),
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Deposit 800 - Cost 500 = +300 Advance -> To Receive ৳300.00, Due ৳0.00
        composeRule.onNodeWithTag("member_balance_to_receive_card").assertIsDisplayed()
        composeRule.onNodeWithTag("member_balance_due_card").assertIsDisplayed()
        composeRule.onNodeWithTag("member_balance_to_receive_amount", useUnmergedTree = true)
            .assertTextContains("300.00", substring = true)
        composeRule.onNodeWithTag("member_balance_due_amount", useUnmergedTree = true)
            .assertTextContains("0.00", substring = true)

        // Update Deposit to 350 -> 350 - 500 = -150 -> To Receive ৳0.00, Due ৳150.00
        depositAmountState.value = 350.0
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("member_balance_to_receive_amount", useUnmergedTree = true)
            .assertTextContains("0.00", substring = true)
        composeRule.onNodeWithTag("member_balance_due_amount", useUnmergedTree = true)
            .assertTextContains("150.00", substring = true)
    }

    @Test
    fun mealReminderEvaluator_sendsBanglaWarningsAt10And11And12_andCancelsWhenCompletedBeforeOrAt10() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowApp = org.robolectric.Shadows.shadowOf(context as android.app.Application)
        shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = org.robolectric.Shadows.shadowOf(nm)
        nm.cancelAll()

        val cache = SessionCache(context)
        val mess = Mess(id = "mess_rem_1", name = "Star Mess", ownerUid = "u1")
        val members = listOf(
            MessMember(uid = "u1", messId = "mess_rem_1", name = "Admin", role = "ADMIN", status = "ACTIVE"),
            MessMember(uid = "u2", messId = "mess_rem_1", name = "Karim", role = "MEMBER", status = "ACTIVE")
        )

        fun tsAt(dayOfMonth: Int, hour: Int, minute: Int): Long = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, dayOfMonth, hour, minute, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Missing entries at 10:05 PM -> fires Bangla 10 PM warning once
        val r10 = com.example.work.MealReminderEvaluator.evaluateAndDispatch(
            context = context,
            cache = cache,
            uid = "u1",
            role = "ADMIN",
            mess = mess,
            members = members,
            meals = emptyList(),
            mealOffRequests = emptyList(),
            nowMillis = tsAt(20, 22, 5)
        )
        assertEquals(22, r10.notifiedSlotHour)
        assertEquals(2, r10.missingCount)
        assertEquals(1, shadowNm.allNotifications.size)
        val n10 = shadowNm.allNotifications.firstOrNull {
            it.extras.getString(android.app.Notification.EXTRA_TITLE)?.contains("রাত ১০:০০") == true
        }
        assertNotNull(n10)
        val extras10 = n10!!.extras
        assertEquals(true, extras10.getString(android.app.Notification.EXTRA_TEXT)?.contains("মিল এন্ট্রি এখনো বাকি আছে"))
        val intentShadow = org.robolectric.Shadows.shadowOf(n10.contentIntent)
        assertEquals(true, intentShadow.savedIntent.getBooleanExtra(com.example.util.NoticeNotificationHelper.EXTRA_OPEN_MEALS, false))

        // 11:05 PM still missing -> fires Bangla 11 PM warning
        val r11 = com.example.work.MealReminderEvaluator.evaluateAndDispatch(
            context = context,
            cache = cache,
            uid = "u1",
            role = "ADMIN",
            mess = mess,
            members = members,
            meals = emptyList(),
            mealOffRequests = emptyList(),
            nowMillis = tsAt(20, 23, 5)
        )
        assertEquals(23, r11.notifiedSlotHour)
        assertEquals(2, shadowNm.allNotifications.size)
        assertEquals(
            true,
            shadowNm.allNotifications.any {
                it.extras.getString(android.app.Notification.EXTRA_TITLE)?.contains("রাত ১১:০০") == true
            }
        )

        // 12:05 AM still missing -> fires Bangla 12 AM warning
        val r12 = com.example.work.MealReminderEvaluator.evaluateAndDispatch(
            context = context,
            cache = cache,
            uid = "u1",
            role = "ADMIN",
            mess = mess,
            members = members,
            meals = emptyList(),
            mealOffRequests = emptyList(),
            nowMillis = tsAt(21, 0, 5)
        )
        assertEquals(0, r12.notifiedSlotHour)
        assertEquals(3, shadowNm.allNotifications.size)
        assertEquals(
            true,
            shadowNm.allNotifications.any {
                it.extras.getString(android.app.Notification.EXTRA_TITLE)?.contains("রাত ১২:০০") == true
            }
        )

        // New day where all members' meals are entered at 10:00 PM -> stops 11 PM & 12 AM warnings for that cycle
        nm.cancelAll()
        val fullMealsDay22 = listOf(
            com.example.data.model.MealEntry(id = "2026-11-22_u1", messId = "mess_rem_1", date = "2026-11-22", memberUid = "u1", lunch = 1.0, totalMeals = 1.0),
            com.example.data.model.MealEntry(id = "2026-11-22_u2", messId = "mess_rem_1", date = "2026-11-22", memberUid = "u2", lunch = 1.0, totalMeals = 1.0)
        )
        val completedAt10 = com.example.work.MealReminderEvaluator.evaluateAndDispatch(
            context = context,
            cache = cache,
            uid = "u1",
            role = "ADMIN",
            mess = mess,
            members = members,
            meals = fullMealsDay22,
            mealOffRequests = emptyList(),
            nowMillis = tsAt(22, 22, 0)
        )
        assertEquals(true, completedAt10.cycleCompleted)
        assertNull(completedAt10.notifiedSlotHour)
        assertEquals(0, shadowNm.allNotifications.size)

        // Even if checked again at 11:00 PM or 12:00 AM after cycle completion, 0 notifications fire
        val at11 = com.example.work.MealReminderEvaluator.evaluateAndDispatch(
            context = context,
            cache = cache,
            uid = "u1",
            role = "ADMIN",
            mess = mess,
            members = members,
            meals = emptyList(),
            mealOffRequests = emptyList(),
            nowMillis = tsAt(22, 23, 0)
        )
        val at12 = com.example.work.MealReminderEvaluator.evaluateAndDispatch(
            context = context,
            cache = cache,
            uid = "u1",
            role = "ADMIN",
            mess = mess,
            members = members,
            meals = emptyList(),
            mealOffRequests = emptyList(),
            nowMillis = tsAt(23, 0, 0)
        )
        assertEquals(true, at11.cycleCompleted)
        assertNull(at11.notifiedSlotHour)
        assertEquals(true, at12.cycleCompleted)
        assertNull(at12.notifiedSlotHour)
        assertEquals(0, shadowNm.allNotifications.size)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun memberMealOffRequestSheet_andAdminApprovalLockFlow_workEndToEnd() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", address = "Dhaka")
        val memberSelf = MessMember(uid = "u2", messId = "m1", name = "Karim", role = "MEMBER", status = "ACTIVE")
        val sampleProfile = UserProfile(uid = "u2", fullName = "Karim", email = "k@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        var submittedReason: String? = null
        var submittedStart = ""
        var submittedAllSlots = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = memberSelf,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(memberSelf),
                        mealOffRequests = listOf(
                            com.example.data.model.MealOffRequest(
                                id = "mor_approved",
                                messId = "m1",
                                memberUid = "u2",
                                memberName = "Karim",
                                startDate = messToday,
                                endDate = messToday,
                                slots = listOf("LUNCH", "DINNER"),
                                allSlots = false,
                                status = "APPROVED"
                            )
                        ),
                        onSubmitMealOffRequest = { startDate, _, _, allSlots, reason, onSuccess, _ ->
                            submittedStart = startDate
                            submittedAllSlots = allSlots
                            submittedReason = reason
                            onSuccess()
                        },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Open side drawer -> tap Meal Off Request button (while Residents & Ledger remain hidden for Member)
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_members_button").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_ledger_button").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_meal_off_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("meal_off_request_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("meal_off_reason_input").performScrollTo().performTextInput("Family function")
        composeRule.onNodeWithTag("submit_meal_off_request_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(messToday, submittedStart)
        assertEquals(true, submittedAllSlots)
        assertEquals("Family function", submittedReason)

        // Dismiss sheet & open Profile Page -> confirm profile_meal_off_request_button is present
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_profile_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_profile_screen")
            .performScrollToNode(hasTestTag("profile_meal_off_request_button"))
        composeRule.onNodeWithTag("profile_meal_off_request_button").assertIsDisplayed()

        // Navigate back to Home -> Meal tab -> approved-off slots show OFF and are locked against self toggle
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bottom_nav_meal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meal_off_approved_badge_u2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("meal_pill_LUNCH_u2").assertIsNotEnabled()
        composeRule.onNodeWithTag("meal_pill_LUNCH_u2").assertTextContains("OFF", substring = true)
    }

    @Test
    fun mealsTab_adminApprovesPendingMealOffRequest() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin", role = "ADMIN", status = "ACTIVE")
        val resident = MessMember(uid = "u2", messId = "m1", name = "Karim", role = "MEMBER", status = "ACTIVE")
        var reviewedPair: Pair<String, Boolean>? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MealsTab(
                        members = listOf(adminMember, resident),
                        meals = emptyList(),
                        isAdmin = true,
                        currentUid = "u1",
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        mealOffRequests = listOf(
                            com.example.data.model.MealOffRequest(
                                id = "mor_pending_1",
                                messId = "m1",
                                memberUid = "u2",
                                memberName = "Karim",
                                startDate = messToday,
                                endDate = messToday,
                                slots = listOf("BREAKFAST", "LUNCH", "DINNER"),
                                allSlots = true,
                                reason = "Going home",
                                status = "PENDING"
                            )
                        ),
                        onReviewMealOffRequest = { reqId, approved, _, onSuccess, _ ->
                            reviewedPair = reqId to approved
                            onSuccess()
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_meal_off_requests_card").assertIsDisplayed()
        composeRule.onNodeWithTag("approve_meal_off_mor_pending_1").performClick()
        composeRule.waitForIdle()
        assertEquals("mor_pending_1" to true, reviewedPair)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun adminSidebarRequestsHub_switchesMemberMealLeaveTabsAndApproves() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", address = "Dhaka")
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin", role = "ADMIN", status = "ACTIVE")
        val pendingApplicant = MessMember(uid = "u_new", messId = "m1", name = "Hasan", email = "h@test.com", phone = "01711000011", role = "MEMBER", status = "PENDING", address = "Room 3")
        val adminProfile = UserProfile(uid = "u1", fullName = "Admin", email = "a@test.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")

        var approvedMemberUid: String? = null
        var approvedMealReqId: String? = null
        var approvedLeaveReqId: String? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = adminProfile,
                        summary = com.example.ui.viewmodel.FinancialSummary(
                            totalActiveMembers = 1,
                            pendingJoinRequests = 1
                        ),
                        members = listOf(adminMember, pendingApplicant),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        mealOffRequests = listOf(
                            com.example.data.model.MealOffRequest(
                                id = "mor_extra_1",
                                messId = "m1",
                                memberUid = "u2",
                                memberName = "Karim",
                                startDate = messToday,
                                endDate = messToday,
                                slots = listOf("LUNCH"),
                                allSlots = false,
                                requestType = "EXTRA",
                                dayPlansJson = """[{"date":"$messToday","slots":{"BREAKFAST":1,"LUNCH":2,"DINNER":1}}]""",
                                reason = "Guest lunch",
                                status = "PENDING"
                            )
                        ),
                        leaveRequests = listOf(
                            com.example.data.model.LeaveRequest(
                                id = "lr_pending_1",
                                messId = "m1",
                                memberUid = "u3",
                                memberName = "Rahim",
                                memberPhone = "01811223344",
                                netBalance = 150.0,
                                reason = "Job transfer",
                                status = "PENDING"
                            )
                        ),
                        onAddMeal = { _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteMeal = { _, _, _, _ -> },
                        onAddExpense = { _, _, _, _, _, _, _ -> },
                        onDeleteExpense = { _, _, _, _ -> },
                        onAddDeposit = { _, _, _, _, _, _, _, _ -> },
                        onPublishNotice = { _, _, _, _, _, _ -> },
                        onApproveMember = { uid, onSuccess, _ ->
                            approvedMemberUid = uid
                            onSuccess()
                        },
                        onRejectMember = { _, _, _, _ -> },
                        onSuspendMember = { _, _, _, _ -> },
                        onReactivateMember = { _, _, _ -> },
                        onRemoveMember = { _, _, _, _ -> },
                        onRegenerateKey = { _, _ -> },
                        onToggleKey = { _, _, _ -> },
                        onReviewMealOffRequest = { id, approved, _, onSuccess, _ ->
                            if (approved) approvedMealReqId = id
                            onSuccess()
                        },
                        onReviewLeaveRequest = { id, approved, _, onSuccess, _ ->
                            if (approved) approvedLeaveReqId = id
                            onSuccess()
                        },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Open Admin sidebar and navigate to Requests hub
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_requests_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_requests_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("approve_request_member_u_new").performClick()
        composeRule.waitForIdle()
        assertEquals("u_new", approvedMemberUid)

        // Switch to Meal tab and approve Extra meal request
        composeRule.onNodeWithTag("admin_requests_tab_meal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("approve_request_meal_mor_extra_1").performClick()
        composeRule.waitForIdle()
        assertEquals("mor_extra_1", approvedMealReqId)

        // Switch to Leave tab and approve Leave request
        composeRule.onNodeWithTag("admin_requests_tab_leave").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("approve_request_leave_lr_pending_1").performClick()
        composeRule.waitForIdle()
        assertEquals("lr_pending_1", approvedLeaveReqId)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun memberMultiDayMealRequestAndLeaveRequest_submitCleanly() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val calTomorrow = com.example.util.MessDateHelper.parseIsoCalendar(messToday)!!.apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        val messTomorrow = com.example.util.MessDateHelper.formatIso(calTomorrow)

        val sampleMess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1", address = "Dhaka")
        val memberSelf = MessMember(uid = "u2", messId = "m1", name = "Karim", role = "MEMBER", status = "ACTIVE")
        val sampleProfile = UserProfile(uid = "u2", fullName = "Karim", email = "k@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")

        var capturedPlans: List<com.example.data.model.MealDayPlan> = emptyList()
        var capturedMealReason: String? = null
        var capturedLeaveReason: String? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = memberSelf,
                        currentProfile = sampleProfile,
                        mess = sampleMess,
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(memberSelf),
                        onSubmitMealRequest = { plans, reason, onSuccess, _ ->
                            capturedPlans = plans
                            capturedMealReason = reason
                            onSuccess()
                        },
                        onSubmitLeaveRequest = { reason, _, onSuccess, _ ->
                            capturedLeaveReason = reason
                            onSuccess()
                        },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_meal_off_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Add tomorrow alongside today, and increment today's LUNCH to 2 (Extra)
        composeRule.onNodeWithTag("meal_request_day_chip_$messTomorrow").performScrollTo().performClick()
        composeRule.onNodeWithTag("meal_request_slot_inc_${messToday}_LUNCH").performScrollTo().performClick()
        composeRule.onNodeWithTag("meal_request_slot_inc_${messToday}_LUNCH").performScrollTo().performClick()
        composeRule.onNodeWithTag("meal_off_reason_input").performScrollTo().performTextInput("Guest + trip")
        composeRule.onNodeWithTag("submit_meal_off_request_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(2, capturedPlans.size)
        assertEquals(2, capturedPlans.first { it.date == messToday }.slots["LUNCH"])
        assertEquals(0, capturedPlans.first { it.date == messToday }.slots["DINNER"])
        assertEquals(0, capturedPlans.first { it.date == messTomorrow }.slots["LUNCH"])
        assertEquals("Guest + trip", capturedMealReason)

        // Open Settings -> Leave Mess -> submit reason
        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submit_leave_request_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("leave_request_reason_input").performTextInput("Graduating")
        composeRule.onNodeWithTag("confirm_leave_request_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Graduating", capturedLeaveReason)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun adminManualOfflineMember_lowFundBanner_andBazarRoster_workEndToEnd() {
        val todayIso = com.example.util.MessDateHelper.currentMessDateIso()
        val sampleMess = Mess(
            id = "m1",
            name = "Star Mess",
            ownerUid = "u1",
            address = "Dhaka",
            lowFundAlertEnabled = true,
            lowFundThreshold = 1000.0
        )
        val adminMember = MessMember(uid = "u1", messId = "m1", name = "Admin", role = "ADMIN", status = "ACTIVE")
        val offlineMember = MessMember(
            uid = "offline_1",
            messId = "m1",
            name = "Rony Bhai",
            email = "",
            phone = "01799001122",
            role = "MEMBER",
            status = "ACTIVE",
            isOffline = true
        )
        val adminProfile = UserProfile(uid = "u1", fullName = "Admin", email = "a@test.com", role = "ADMIN", status = "ACTIVE", currentMessId = "m1")

        var capturedManualName = ""
        var capturedOpeningDep = 0.0
        var autoAssignedDays = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    AdminDashboardScreen(
                        mess = sampleMess,
                        currentProfile = adminProfile,
                        summary = com.example.ui.viewmodel.FinancialSummary(
                            totalActiveMembers = 2,
                            fundBalance = 400.0
                        ),
                        members = listOf(adminMember, offlineMember),
                        meals = emptyList(),
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        auditLogs = emptyList(),
                        backups = emptyList(),
                        bazarRoster = listOf(
                            com.example.data.model.BazarDuty(
                                id = todayIso,
                                messId = "m1",
                                date = todayIso,
                                memberUid = "offline_1",
                                memberName = "Rony Bhai",
                                note = "Buy rice",
                                completed = false
                            )
                        ),
                        onAddManualMember = { name, _, _, _, _, _, openingDep, onSuccess, _ ->
                            capturedManualName = name
                            capturedOpeningDep = openingDep
                            onSuccess()
                        },
                        onAutoAssignBazar = { _, days, onSuccess, _ ->
                            autoAssignedDays = days
                            onSuccess(days)
                        },
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Low fund alert banner & Bazar duty card displayed on Admin Overview
        composeRule.onNodeWithTag("admin_low_fund_alert_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("bazar_duty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bazar_done_toggle_$todayIso").assertIsDisplayed()

        // Open Bazar Manage sheet -> tap Auto 7 Days
        composeRule.onNodeWithTag("bazar_manage_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bazar_manage_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("bazar_auto_assign_button").performClick()
        composeRule.waitForIdle()
        assertEquals(7, autoAssignedDays)

        // Open Residents -> verify offline member badge + create another manual offline member
        composeRule.onNodeWithTag("dashboard_top_left_profile_avatar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_members_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("offline_member_badge_offline_1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("add_manual_member_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_manual_member_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_member_name_input").performScrollTo().performTextInput("Kader Mia")
        composeRule.onNodeWithTag("manual_member_phone_input").performScrollTo().performTextInput("01712340000")
        composeRule.onNodeWithTag("manual_member_deposit_input").performScrollTo().performTextInput("1200")
        composeRule.onNodeWithTag("save_manual_member_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Kader Mia", capturedManualName)
        assertEquals(1200.0, capturedOpeningDep, 0.001)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun cookHeadcount_cutoffLock_ledgerCarryForward_andCloseMonthPreview_renderAndWork() {
        val messToday = com.example.util.MessDateHelper.currentMessDateIso()
        val calPast = com.example.util.MessDateHelper.parseIsoCalendar(messToday)!!.apply {
            add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayIso = com.example.util.MessDateHelper.formatIso(calPast)
        val activeCycle = com.example.util.MessDateHelper.activeCycleRange(null)

        val messWithCutoff = Mess(
            id = "m1",
            name = "Star Mess",
            ownerUid = "u1",
            mealCutoffEnabled = true,
            breakfastCutoffHour = 7,
            lunchCutoffHour = 11,
            dinnerCutoffHour = 17
        )
        val resident = MessMember(uid = "u2", messId = "m1", name = "Karim", role = "MEMBER", status = "ACTIVE")
        val residentProfile = UserProfile(uid = "u2", fullName = "Karim", email = "k@test.com", role = "MEMBER", status = "ACTIVE", currentMessId = "m1")
        val meals = listOf(
            com.example.data.model.MealEntry(
                id = "${messToday}_u2",
                messId = "m1",
                date = messToday,
                memberUid = "u2",
                memberName = "Karim",
                breakfast = 1.0,
                lunch = 2.0,
                dinner = 1.0,
                totalMeals = 4.0
            )
        )
        val carryAdjustment = com.example.data.model.CycleAdjustment(
            id = "${activeCycle.startDate}_u2",
            messId = "m1",
            cycleStartDate = activeCycle.startDate,
            memberUid = "u2",
            memberName = "Karim",
            amount = 250.0
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    MemberDashboardScreen(
                        currentMember = resident,
                        currentProfile = residentProfile,
                        mess = messWithCutoff,
                        meals = meals,
                        expenses = emptyList(),
                        deposits = emptyList(),
                        notices = emptyList(),
                        allMembers = listOf(resident),
                        cycleAdjustments = listOf(carryAdjustment),
                        onSignOut = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Carry forward 250 reflected on Member Home Balance Card -> To Receive ৳250.00
        composeRule.onNodeWithTag("member_balance_to_receive_amount", useUnmergedTree = true)
            .assertTextContains("250.00", substring = true)

        // Open Meals tab -> cook headcount summary card & share button + cutoff schedule banner visible
        composeRule.onNodeWithTag("bottom_nav_meal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cook_headcount_card").assertIsDisplayed()
        composeRule.onNodeWithTag("meals_share_text_button").assertIsDisplayed()
        composeRule.onNodeWithTag("member_cutoff_schedule_banner").assertIsDisplayed()

        // Selecting yesterday locks past slots when mealCutoffEnabled=true
        composeRule.onNodeWithTag("meal_week_day_$yesterdayIso").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meal_pill_LUNCH_u2").assertIsNotEnabled()

        // Switch to Ledger sub-tab inside Meal -> Share Text button is visible & carry-forward shows
        composeRule.onNodeWithTag("member_meals_mode_ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ledger_personal_list")
            .performScrollToNode(hasTestTag("ledger_share_text_button"))
        composeRule.onNodeWithTag("ledger_share_text_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun closeMonthPreviewSheet_opensAndTriggersCloseCycleCallback() {
        val activeCycle = com.example.util.MessDateHelper.activeCycleRange(null)
        val mess = Mess(id = "m1", name = "Star Mess", ownerUid = "u1")
        val resident = MessMember(uid = "u2", messId = "m1", name = "Karim", role = "MEMBER", status = "ACTIVE")
        val carryAdjustment = com.example.data.model.CycleAdjustment(
            id = "${activeCycle.startDate}_u2",
            messId = "m1",
            cycleStartDate = activeCycle.startDate,
            memberUid = "u2",
            memberName = "Karim",
            amount = 250.0
        )
        var closedNextPair: Pair<String, String>? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLanguage provides LanguageState()) {
                MyApplicationTheme {
                    com.example.ui.screens.MealSystemScreen(
                        mess = mess,
                        onSaveMealSystem = { _, _, _, _, _, _, onSuccess, _ -> onSuccess() },
                        summary = com.example.ui.viewmodel.FinancialSummary(
                            totalActiveMembers = 1,
                            fundBalance = 250.0
                        ),
                        members = listOf(resident),
                        meals = emptyList(),
                        deposits = emptyList(),
                        cycleAdjustments = listOf(carryAdjustment),
                        onCloseCycle = { nextStart, nextEnd, onSuccess, _ ->
                            closedNextPair = nextStart to nextEnd
                            onSuccess(1)
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meal_system_screen")
            .performScrollToNode(hasTestTag("close_month_open_sheet_button"))
        composeRule.onNodeWithTag("close_month_open_sheet_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("close_month_preview_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("close_month_confirm_button").performClick()
        composeRule.waitForIdle()
        assertNotNull(closedNextPair)
    }
}
