package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.theme.ChessLabTheme
import com.example.viewmodel.AuthOutcome
import com.example.viewmodel.AuthValidator
import com.example.viewmodel.ChessAuthBackend
import com.google.firebase.auth.FirebaseAuthException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeChessAuthBackend : ChessAuthBackend {
    private val accounts = mutableMapOf<String, Triple<String, String, Boolean>>() // email -> (password, name, verified)
    var resetRequests = mutableListOf<String>()
    var verificationResends = 0
    var activeSignedInEmail: String? = null

    fun seedAccount(email: String, password: String, name: String = "Scholar", verified: Boolean = true) {
        accounts[email.lowercase()] = Triple(password, name, verified)
    }

    fun markVerified(email: String) {
        val key = email.lowercase()
        accounts[key]?.let { (pw, name, _) ->
            accounts[key] = Triple(pw, name, true)
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): AuthOutcome {
        val key = email.trim().lowercase()
        val rec = accounts[key]
            ?: return AuthOutcome.Error("No account found with this email. Tap Create Account to register.")
        if (rec.first != password) {
            return AuthOutcome.Error("Incorrect email or password. Double-check your details or tap Forgot Password.")
        }
        activeSignedInEmail = key
        return AuthOutcome.SignedIn(
            uid = "uid_${key.hashCode()}",
            email = key,
            emailVerified = rec.third,
        )
    }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
    ): AuthOutcome {
        val key = email.trim().lowercase()
        if (accounts.containsKey(key)) {
            return AuthOutcome.Error("An account already exists with this email. Switch to Log In or reset your password.")
        }
        val name = displayName.trim().ifBlank { "Chess Scholar" }
        accounts[key] = Triple(password, name, false)
        activeSignedInEmail = key
        return AuthOutcome.SignedIn(
            uid = "uid_${key.hashCode()}",
            email = key,
            emailVerified = false,
            infoMessage = "Verification email sent to $key. Please verify your inbox to continue.",
        )
    }

    override suspend fun sendPasswordReset(email: String): Result<String> {
        val clean = email.trim().lowercase()
        resetRequests.add(clean)
        return Result.success("Password reset link sent to $clean. Check your inbox and spam folder.")
    }

    override suspend fun resendVerificationEmail(): Result<String> {
        verificationResends++
        return Result.success("Verification email resent to ${activeSignedInEmail ?: "user@example.com"}.")
    }

    override suspend fun reloadAndCheckVerified(): Result<Boolean> {
        val key = activeSignedInEmail ?: return Result.success(false)
        return Result.success(accounts[key]?.third == true)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `auth validator enforces email format, password rules, and matching confirmation`() {
        assertNotNull(AuthValidator.validateEmail(""))
        assertNotNull(AuthValidator.validateEmail("invalid-email"))
        assertNull(AuthValidator.validateEmail("player@chesslab.app"))

        assertNotNull(AuthValidator.validateLogin("player@chesslab.app", ""))
        assertNull(AuthValidator.validateLogin("player@chesslab.app", "Chess123"))

        assertNotNull(AuthValidator.validateRegistration("Tal", "player@chesslab.app", "short", "short"))
        assertNotNull(AuthValidator.validateRegistration("Tal", "player@chesslab.app", "onlyletters", "onlyletters"))
        assertNotNull(AuthValidator.validateRegistration("Tal", "player@chesslab.app", "Chess123", "Chess999"))
        assertNull(AuthValidator.validateRegistration("Mikhail Tal", "player@chesslab.app", "Chess123", "Chess123"))
    }

    @Test
    fun `firebase auth error codes map to actionable messages`() {
        val notFound = FirebaseAuthException("ERROR_USER_NOT_FOUND", "no user")
        val collision = FirebaseAuthException("ERROR_EMAIL_ALREADY_IN_USE", "exists")
        val disabledProvider = FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "disabled")

        assertTrue(AuthValidator.mapFirebaseAuthError(notFound).contains("Create Account"))
        assertTrue(AuthValidator.mapFirebaseAuthError(collision).contains("already exists"))
        assertTrue(AuthValidator.mapFirebaseAuthError(disabledProvider).contains("Firebase Console"))
    }

    @Test
    fun `registration flow creates account and triggers verification callback`() {
        val fakeBackend = FakeChessAuthBackend()
        var authSuccessCount = 0

        composeRule.setContent {
            ChessLabTheme {
                AuthScreen(
                    onAuthSuccess = { authSuccessCount++ },
                    authBackend = fakeBackend,
                    enableGoogleAutoSignIn = false,
                )
            }
        }
        composeRule.waitForIdle()

        // Switch to Create Account mode
        composeRule.onNodeWithTag("auth_tab_signup").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Enter registration details
        composeRule.onNodeWithTag("auth_name_input").performScrollTo().performTextInput("Pranav Scholar")
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("newuser@chesslab.app")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("Gambit2026")
        composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().performTextInput("Gambit2026")

        composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, authSuccessCount)
        assertEquals("newuser@chesslab.app", fakeBackend.activeSignedInEmail)
    }

    @Test
    fun `login flow handles invalid credentials and succeeds for existing user`() {
        val fakeBackend = FakeChessAuthBackend().apply {
            seedAccount("grandmaster@chesslab.app", "Sicilian1", verified = true)
        }
        var authSuccessCount = 0

        composeRule.setContent {
            ChessLabTheme {
                AuthScreen(
                    onAuthSuccess = { authSuccessCount++ },
                    authBackend = fakeBackend,
                    enableGoogleAutoSignIn = false,
                )
            }
        }
        composeRule.waitForIdle()

        // Attempt unknown email -> displays clear error banner without signing in
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("missing@chesslab.app")
        composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("Sicilian1")
        composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()
        assertEquals(0, authSuccessCount)

        // Log in with valid seeded account
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("grandmaster@chesslab.app")
        composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, authSuccessCount)
    }

    @Test
    fun `forgot password dialog sends reset link and displays confirmation`() {
        val fakeBackend = FakeChessAuthBackend()

        composeRule.setContent {
            ChessLabTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    authBackend = fakeBackend,
                    enableGoogleAutoSignIn = false,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("forgot_password_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reset_email_input").performTextInput("recover@chesslab.app")
        composeRule.onNodeWithTag("reset_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("recover@chesslab.app"), fakeBackend.resetRequests)
        composeRule.onNodeWithTag("auth_info_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("recover@chesslab.app", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `email verification gate blocks until verified and unlocks upon reload confirmation`() {
        val fakeBackend = FakeChessAuthBackend().apply {
            seedAccount("verify@chesslab.app", "Endgame99", verified = false)
            activeSignedInEmail = "verify@chesslab.app"
        }
        var verifiedCallbackCount = 0

        composeRule.setContent {
            ChessLabTheme {
                EmailVerificationScreen(
                    email = "verify@chesslab.app",
                    onVerifiedConfirmed = { verifiedCallbackCount++ },
                    onSignOut = {},
                    authBackend = fakeBackend,
                )
            }
        }
        composeRule.waitForIdle()

        // Resend verification email
        composeRule.onNodeWithTag("resend_verification_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, fakeBackend.verificationResends)

        // Check before user clicks link -> remains on verification screen with clear status
        composeRule.onNodeWithTag("verify_check_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, verifiedCallbackCount)
        composeRule.onNodeWithTag("verification_status_text")
            .assertTextContains("not verified yet", substring = true)

        // Mark verified and re-check -> unlocks app
        fakeBackend.markVerified("verify@chesslab.app")
        composeRule.onNodeWithTag("verify_check_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, verifiedCallbackCount)
    }
}
