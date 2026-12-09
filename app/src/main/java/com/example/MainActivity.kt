package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ChessAiService
import com.example.ai.configureAppCheck
import com.example.data.ChessLabRepository
import com.example.ui.navigation.ChessLabNavHost
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.theme.ChessLabTheme
import com.example.viewmodel.AuthHelper
import com.example.viewmodel.ChessLabViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Install Firebase App Check before any ViewModel or Firebase AI / Firestore initialization
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            ChessLabTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var verificationCheckTick by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            verificationCheckTick++
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    val needsEmailVerification = remember(user, verificationCheckTick) {
        AuthHelper.requiresEmailVerification(user)
    }

    when {
        user == null -> {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    verificationCheckTick++
                },
            )
        }

        needsEmailVerification -> {
            EmailVerificationScreen(
                email = user.email ?: "your email",
                onVerifiedConfirmed = {
                    currentUser = Firebase.auth.currentUser
                    verificationCheckTick++
                },
                onSignOut = {
                    AuthHelper.signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                    )
                },
            )
        }

        else -> {
            val uid = user.uid
            val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Chess Scholar"
            val userEmail = user.email ?: ""

            key(uid) {
                val viewModel: ChessLabViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            val repository = ChessLabRepository(db)
                            val aiService = ChessAiService()
                            ChessLabViewModel(
                                repository = repository,
                                aiService = aiService,
                                currentUserId = uid,
                                currentUserDisplayName = displayName,
                            )
                        }
                    },
                )

                ChessLabNavHost(
                    viewModel = viewModel,
                    userEmail = userEmail,
                    onSignOut = {
                        AuthHelper.signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                        )
                    },
                )
            }
        }
    }
}
