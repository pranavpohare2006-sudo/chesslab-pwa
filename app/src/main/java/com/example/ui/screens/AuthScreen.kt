package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.ChessCard
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CardSurfaceHigh
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LimeContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnLime
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceBorder
import com.example.viewmodel.AuthHelper
import com.example.viewmodel.AuthOutcome
import com.example.viewmodel.AuthValidator
import com.example.viewmodel.ChessAuthBackend
import com.example.viewmodel.FirebaseChessAuthBackend
import kotlinx.coroutines.launch

enum class AuthMode {
    LOGIN,
    SIGN_UP,
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    authBackend: ChessAuthBackend = remember { FirebaseChessAuthBackend() },
    enableGoogleAutoSignIn: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(enableGoogleAutoSignIn) {
        if (enableGoogleAutoSignIn) CredentialManager.create(context) else null
    }

    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    var showForgotDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetLoading by remember { mutableStateOf(false) }
    var resetError by remember { mutableStateOf<String?>(null) }

    if (enableGoogleAutoSignIn && credentialManager != null) {
        LaunchedEffect(Unit) {
            AuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
            )
        }
    }

    fun submitEmailAuth() {
        errorMessage = null
        infoMessage = null
        val validationError = if (authMode == AuthMode.LOGIN) {
            AuthValidator.validateLogin(email, password)
        } else {
            AuthValidator.validateRegistration(displayName, email, password, confirmPassword)
        }
        if (validationError != null) {
            errorMessage = validationError
            return
        }

        isLoading = true
        scope.launch {
            val outcome = if (authMode == AuthMode.LOGIN) {
                authBackend.signInWithEmail(email, password)
            } else {
                authBackend.registerWithEmail(displayName, email, password)
            }
            isLoading = false
            when (outcome) {
                is AuthOutcome.SignedIn -> {
                    outcome.infoMessage?.let { infoMessage = it }
                    onAuthSuccess()
                }
                is AuthOutcome.Error -> {
                    errorMessage = outcome.message
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_academy_hero),
                    contentDescription = "ChessLab 2.0 dark study desk",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.94f))
                            )
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Column {
                        Surface(
                            color = LimeContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ElectricLime.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                "CHESSLAB 2.0",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricLime,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Every Chess Book. Every Position. Your Personal Academy.",
                            style = MaterialTheme.typography.headlineSmall,
                            color = IvoryText,
                        )
                    }
                }
            }

            // Authentication Card (Email/Password + Create Account + Forgot Password + Google)
            ChessCard(highlightBorder = true) {
                // Mode Segmented Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardSurfaceHigh)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModeTabButton(
                        title = "Log In",
                        selected = authMode == AuthMode.LOGIN,
                        onClick = {
                            authMode = AuthMode.LOGIN
                            errorMessage = null
                        },
                        modifier = Modifier.weight(1f).testTag("auth_tab_login"),
                    )
                    ModeTabButton(
                        title = "Create Account",
                        selected = authMode == AuthMode.SIGN_UP,
                        onClick = {
                            authMode = AuthMode.SIGN_UP
                            errorMessage = null
                        },
                        modifier = Modifier.weight(1f).testTag("auth_tab_signup"),
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (authMode == AuthMode.SIGN_UP) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it
                            errorMessage = null
                        },
                        label = { Text("Display Name") },
                        placeholder = { Text("e.g. Magnus Scholar") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = SlateMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("auth_name_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text("Email Address") },
                    placeholder = { Text("player@example.com") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = SlateMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = SlateMuted) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = SlateMuted,
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (authMode == AuthMode.LOGIN) ImeAction.Done else ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (authMode == AuthMode.LOGIN && !isLoading) submitEmailAuth() }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
                )

                if (authMode == AuthMode.SIGN_UP) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMessage = null
                        },
                        label = { Text("Confirm Password") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = SlateMuted) },
                        trailingIcon = {
                            IconButton(onClick = { confirmVisible = !confirmVisible }) {
                                Icon(
                                    if (confirmVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (confirmVisible) "Hide confirm password" else "Show confirm password",
                                    tint = SlateMuted,
                                )
                            }
                        },
                        visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (!isLoading) submitEmailAuth() }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("auth_confirm_password_input"),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Use at least 6 characters including a letter and a number. You'll receive a verification link by email.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                resetEmail = email
                                resetError = null
                                showForgotDialog = true
                            },
                            modifier = Modifier.testTag("forgot_password_button"),
                        ) {
                            Text("Forgot Password?", color = SkyInfo, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = CrimsonError.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().testTag("auth_error_banner"),
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = CrimsonError,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                if (infoMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().testTag("auth_info_banner"),
                    ) {
                        Text(
                            text = infoMessage ?: "",
                            color = EmeraldSuccess,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { submitEmailAuth() },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("auth_submit_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricLime,
                        contentColor = OnLime,
                    ),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = OnLime,
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Text(
                            text = if (authMode == AuthMode.LOGIN) "Log In" else "Create Account",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (authMode == AuthMode.LOGIN) "Don't have an account?" else "Already have an account?",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                    )
                    TextButton(
                        onClick = {
                            authMode = if (authMode == AuthMode.LOGIN) AuthMode.SIGN_UP else AuthMode.LOGIN
                            errorMessage = null
                        },
                        modifier = Modifier.testTag("switch_auth_mode_button"),
                    ) {
                        Text(
                            text = if (authMode == AuthMode.LOGIN) "Create Account" else "Log In",
                            color = ElectricLime,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = SurfaceBorder)
                    Text("OR", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = SurfaceBorder)
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        errorMessage = null
                        infoMessage = null
                        val cm = credentialManager ?: CredentialManager.create(context)
                        isLoading = true
                        AuthHelper.onGoogleSignInClicked(
                            context = context,
                            credentialManager = cm,
                            scope = scope,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            onAuthCancelled = {
                                isLoading = false
                            },
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SurfaceBorder),
                ) {
                    Text(
                        "Continue with Google",
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryText,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Feature Highlights
            ChessCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeatureRow(
                        Icons.AutoMirrored.Filled.MenuBook,
                        "PDF-to-Interactive Library",
                        "Upload physical or digital chess PDFs with OCR diagram & move extraction.",
                    )
                    FeatureRow(
                        Icons.Filled.Psychology,
                        "Verified Legal Puzzle Arena",
                        "Solve multi-move book variations with spaced repetition & engine comparison.",
                    )
                    FeatureRow(
                        Icons.Filled.AutoAwesome,
                        "Grounded AI Book Coach",
                        "Ask strategic questions with exact chapter & page references from your books.",
                    )
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { if (!resetLoading) showForgotDialog = false },
            containerColor = CardSurface,
            title = { Text("Reset Password", color = IvoryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the email address associated with your ChessLab account and we'll send a password reset link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = {
                            resetEmail = it
                            resetError = null
                        },
                        label = { Text("Email Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("reset_email_input"),
                    )
                    if (resetError != null) {
                        Text(
                            text = resetError ?: "",
                            color = CrimsonError,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("reset_error_text"),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val validation = AuthValidator.validateEmail(resetEmail)
                        if (validation != null) {
                            resetError = validation
                            return@Button
                        }
                        resetLoading = true
                        scope.launch {
                            val res = authBackend.sendPasswordReset(resetEmail)
                            resetLoading = false
                            res.onSuccess { msg ->
                                infoMessage = msg
                                errorMessage = null
                                showForgotDialog = false
                            }.onFailure { err ->
                                resetError = err.localizedMessage ?: "Failed to send reset link."
                            }
                        }
                    },
                    enabled = !resetLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                    modifier = Modifier.testTag("reset_submit_button"),
                ) {
                    Text(if (resetLoading) "Sending..." else "Send Reset Link", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showForgotDialog = false },
                    enabled = !resetLoading,
                ) {
                    Text("Cancel", color = SlateMuted)
                }
            },
        )
    }
}

@Composable
fun EmailVerificationScreen(
    email: String,
    onVerifiedConfirmed: () -> Unit,
    onSignOut: () -> Unit,
    authBackend: ChessAuthBackend = remember { FirebaseChessAuthBackend() },
) {
    val scope = rememberCoroutineScope()
    var isBusy by remember { mutableStateOf(false) }
    var statusText by remember {
        mutableStateOf("We sent a verification link to $email. Click the link in your inbox, then tap below to enter ChessLab 2.0.")
    }
    var isError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("email_verification_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ChessCard(highlightBorder = true) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LimeContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Verify Your Email",
                    style = MaterialTheme.typography.headlineSmall,
                    color = IvoryText,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = email,
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricLime,
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = if (isError) CrimsonError.copy(alpha = 0.14f) else CardSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isError) CrimsonError.copy(alpha = 0.5f) else SurfaceBorder),
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) CrimsonError else IvoryText,
                        modifier = Modifier.padding(12.dp).testTag("verification_status_text"),
                    )
                }
                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        isBusy = true
                        isError = false
                        scope.launch {
                            val res = authBackend.reloadAndCheckVerified()
                            isBusy = false
                            res.onSuccess { verified ->
                                if (verified) {
                                    onVerifiedConfirmed()
                                } else {
                                    isError = true
                                    statusText = "Your email is not verified yet. Check your inbox or spam folder, or resend the email."
                                }
                            }.onFailure { err ->
                                isError = true
                                statusText = err.localizedMessage ?: "Unable to check verification status."
                            }
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_check_button"),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("I've Verified My Email", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        isBusy = true
                        isError = false
                        scope.launch {
                            val res = authBackend.resendVerificationEmail()
                            isBusy = false
                            res.onSuccess { msg ->
                                isError = false
                                statusText = msg
                            }.onFailure { err ->
                                isError = true
                                statusText = err.localizedMessage ?: "Could not resend verification email."
                            }
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resend_verification_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = SkyInfo)
                    Spacer(Modifier.width(8.dp))
                    Text("Resend Verification Email", color = SkyInfo)
                }

                Spacer(Modifier.height(8.dp))

                TextButton(
                    onClick = onSignOut,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("verification_sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use Another Account", color = SlateMuted)
                }
            }
        }
    }
}

@Composable
private fun ModeTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) ElectricLime else Color.Transparent,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) OnLime else SlateMuted,
            )
        }
    }
}

@Composable
private fun FeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LimeContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(18.dp))
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = IvoryText)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        }
    }
}
