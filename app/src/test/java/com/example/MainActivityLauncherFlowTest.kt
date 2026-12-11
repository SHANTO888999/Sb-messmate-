package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionCache
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.auth
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLauncherFlowTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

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
    fun mainActivity_createJoinAlready_andBackNavigation_staysInsideApp() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("option_create_mess_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("option_join_mess_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("option_already_created_mess_card").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("owner_portal_trigger").assertDoesNotExist()
            composeRule.onAllNodes(androidx.compose.ui.test.hasText("Owner Portal", substring = true, ignoreCase = true))
                .fetchSemanticsNodes().also { nodes -> org.junit.Assert.assertTrue(nodes.isEmpty()) }

            // Create Mess -> Step 1 -> Back -> Landing
            composeRule.onNodeWithTag("option_create_mess_card").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("onboarding_step1_list")
                .performScrollToNode(hasTestTag("onboarding_google_signin_button"))
            composeRule.onNodeWithTag("onboarding_google_signin_button").assertIsDisplayed()

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            scenario.onActivity { assertFalse(it.isFinishing) }
            composeRule.onNodeWithTag("option_create_mess_card").performScrollTo().assertIsDisplayed()

            // Join Mess -> Step 1 -> Back -> Landing
            composeRule.onNodeWithTag("option_join_mess_card").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("join_step1_list")
                .performScrollToNode(hasTestTag("join_google_signin_button"))
            composeRule.onNodeWithTag("join_google_signin_button").assertIsDisplayed()

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            scenario.onActivity { assertFalse(it.isFinishing) }
            composeRule.onNodeWithTag("option_already_created_mess_card").performScrollTo().assertIsDisplayed()

            // Already Have a Mess -> LoginExistingMessScreen -> Back -> Landing
            composeRule.onNodeWithTag("option_already_created_mess_card").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("login_existing_list")
                .performScrollToNode(hasTestTag("login_existing_google_button"))
            composeRule.onNodeWithTag("login_existing_google_button").assertIsDisplayed()

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            scenario.onActivity { assertFalse(it.isFinishing) }
            composeRule.onNodeWithTag("option_create_mess_card").performScrollTo().assertIsDisplayed()

            // Single Back on Landing shows double-back toast without finishing
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            scenario.onActivity { assertFalse(it.isFinishing) }
        }
    }

    @Test
    fun rootBackHandler_popsMultiHopBackStackBeforeLanding() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitForIdle()

            // Landing -> Already Have a Mess -> Create New Mess
            composeRule.onNodeWithTag("option_already_created_mess_card").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("login_existing_list")
                .performScrollToNode(hasTestTag("login_existing_create_redirect"))
            composeRule.onNodeWithTag("login_existing_create_redirect").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("onboarding_email_auth_input").assertIsDisplayed()

            // First Back pops from Onboarding -> Already Have a Mess (NOT Landing, NOT exiting)
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            scenario.onActivity { assertFalse(it.isFinishing) }
            composeRule.onNodeWithTag("login_existing_list")
                .performScrollToNode(hasTestTag("login_existing_google_button"))
            composeRule.onNodeWithTag("login_existing_google_button").assertIsDisplayed()

            // Second Back pops from Already Have a Mess -> Landing
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            scenario.onActivity { assertFalse(it.isFinishing) }
            composeRule.onNodeWithTag("option_create_mess_card").performScrollTo().assertIsDisplayed()
        }
    }
}
