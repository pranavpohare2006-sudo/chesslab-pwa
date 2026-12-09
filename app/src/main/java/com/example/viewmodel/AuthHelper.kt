package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface AuthOutcome {
    data class SignedIn(
        val uid: String,
        val email: String,
        val emailVerified: Boolean,
        val infoMessage: String? = null,
    ) : AuthOutcome

    data class Error(val message: String) : AuthOutcome
}

interface ChessAuthBackend {
    suspend fun signInWithEmail(email: String, password: String): AuthOutcome
    suspend fun registerWithEmail(displayName: String, email: String, password: String): AuthOutcome
    suspend fun sendPasswordReset(email: String): Result<String>
    suspend fun resendVerificationEmail(): Result<String>
    suspend fun reloadAndCheckVerified(): Result<Boolean>
}

object AuthValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && EMAIL_REGEX.matches(trimmed)
    }

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Please enter your email address."
            !isValidEmail(trimmed) -> "Please enter a valid email address (for example, player@example.com)."
            else -> null
        }
    }

    fun validateLogin(email: String, password: String): String? {
        validateEmail(email)?.let { return it }
        if (password.isEmpty()) return "Please enter your password."
        return null
    }

    fun validateRegistration(
        displayName: String,
        email: String,
        password: String,
        confirmPassword: String,
    ): String? {
        val cleanName = displayName.trim()
        if (cleanName.isNotEmpty() && cleanName.length < 2) {
            return "Display name must be at least 2 characters."
        }
        if (cleanName.length > 80) {
            return "Display name must be 80 characters or fewer."
        }
        validateEmail(email)?.let { return it }
        if (password.length < 6) {
            return "Password must be at least 6 characters long."
        }
        if (!password.any { it.isLetter() } || !password.any { it.isDigit() }) {
            return "Password must include at least one letter and one number."
        }
        if (password != confirmPassword) {
            return "Passwords do not match. Please re-enter them."
        }
        return null
    }

    fun mapFirebaseAuthError(error: Throwable): String {
        if (error is FirebaseNetworkException) {
            return "Network connection error. Please check your internet and try again."
        }
        val code = (error as? FirebaseAuthException)?.errorCode
        return when {
            code == "ERROR_INVALID_EMAIL" ->
                "Please enter a valid email address."
            code == "ERROR_USER_NOT_FOUND" || error is FirebaseAuthInvalidUserException ->
                "No account found with this email. Tap Create Account to register."
            code == "ERROR_WRONG_PASSWORD" || code == "ERROR_INVALID_CREDENTIAL" || error is FirebaseAuthInvalidCredentialsException ->
                "Incorrect email or password. Double-check your details or tap Forgot Password."
            code == "ERROR_EMAIL_ALREADY_IN_USE" || error is FirebaseAuthUserCollisionException ->
                "An account already exists with this email. Switch to Log In or reset your password."
            code == "ERROR_WEAK_PASSWORD" || error is FirebaseAuthWeakPasswordException ->
                "Password is too weak. Use at least 6 characters with letters and numbers."
            code == "ERROR_USER_DISABLED" ->
                "This account has been disabled. Contact support for assistance."
            code == "ERROR_TOO_MANY_REQUESTS" ->
                "Too many attempts in a short time. Please wait a moment and try again."
            code == "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email/Password sign-in is disabled in Firebase Console. Enable Email/Password under Authentication → Sign-in method."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Authentication failed. Please try again."
        }
    }
}

class FirebaseChessAuthBackend(
    private val auth: FirebaseAuth = Firebase.auth,
) : ChessAuthBackend {

    override suspend fun signInWithEmail(email: String, password: String): AuthOutcome {
        val cleanEmail = email.trim()
        AuthValidator.validateLogin(cleanEmail, password)?.let { return AuthOutcome.Error(it) }
        return try {
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: return AuthOutcome.Error("Unable to retrieve signed-in account.")
            AuthOutcome.SignedIn(
                uid = user.uid,
                email = user.email ?: cleanEmail,
                emailVerified = user.isEmailVerified,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email sign-in failed", e)
            AuthOutcome.Error(AuthValidator.mapFirebaseAuthError(e))
        }
    }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
    ): AuthOutcome {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().ifBlank { "Chess Scholar" }
        return try {
            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: return AuthOutcome.Error("Account creation did not return a user.")

            try {
                val profileUpdate = userProfileChangeRequest {
                    this.displayName = cleanName
                }
                user.updateProfile(profileUpdate).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Auth", "Display name update failed after signup", e)
            }

            var verificationInfo = "Verification email sent to $cleanEmail. Please verify your inbox to continue."
            try {
                user.sendEmailVerification().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Auth", "Initial sendEmailVerification failed", e)
                verificationInfo = "Account created! Tap 'Resend Verification Email' if you didn't receive the link."
            }

            AuthOutcome.SignedIn(
                uid = user.uid,
                email = user.email ?: cleanEmail,
                emailVerified = user.isEmailVerified,
                infoMessage = verificationInfo,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email registration failed", e)
            AuthOutcome.Error(AuthValidator.mapFirebaseAuthError(e))
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<String> {
        val cleanEmail = email.trim()
        AuthValidator.validateEmail(cleanEmail)?.let { return Result.failure(IllegalArgumentException(it)) }
        return try {
            auth.sendPasswordResetEmail(cleanEmail).await()
            Result.success("Password reset link sent to $cleanEmail. Check your inbox and spam folder.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Password reset failed", e)
            Result.failure(IllegalStateException(AuthValidator.mapFirebaseAuthError(e)))
        }
    }

    override suspend fun resendVerificationEmail(): Result<String> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("You are signed out. Please log in again."))
        return try {
            user.sendEmailVerification().await()
            Result.success("Verification email resent to ${user.email ?: "your email"}. Check your inbox.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Resend verification email failed", e)
            Result.failure(IllegalStateException(AuthValidator.mapFirebaseAuthError(e)))
        }
    }

    override suspend fun reloadAndCheckVerified(): Result<Boolean> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("You are signed out. Please log in again."))
        return try {
            user.reload().await()
            val refreshed = auth.currentUser?.isEmailVerified == true
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Reload user failed", e)
            Result.failure(IllegalStateException(AuthValidator.mapFirebaseAuthError(e)))
        }
    }
}

object AuthHelper {
    private const val TAG = "Auth"

    fun requiresEmailVerification(user: FirebaseUser?): Boolean {
        if (user == null) return false
        val usesPasswordProvider = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
        return usesPasswordProvider && !user.isEmailVerified
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val result = credentialManager.getCredential(context, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit,
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val activity = context as? Activity
                val result = if (activity != null) {
                    credentialManager.getCredential(activity, request)
                } else {
                    credentialManager.getCredential(context, request)
                }
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type returned.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Google Sign-In failed.")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {},
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}
