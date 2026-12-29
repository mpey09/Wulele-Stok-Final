package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppContainer
import com.example.data.remote.CloudSyncRepository
import com.example.ui.PosViewModel
import com.example.ui.WuleleStockApp
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutFromCloud
import com.example.ui.components.BootSplashScreen
import com.example.ui.theme.WuleleStockTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WuleleRootNavigation()
        }
    }
}

@Composable
private fun WuleleRootNavigation() {
    var showBootScreen by rememberSaveable { mutableStateOf(true) }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    Crossfade(
        targetState = showBootScreen,
        animationSpec = tween(durationMillis = 380),
        label = "boot_screen_crossfade"
    ) { isBooting ->
        if (isBooting) {
            WuleleStockTheme(darkTheme = false) {
                BootSplashScreen(onFinished = { showBootScreen = false })
            }
        } else {
            val user = currentUser
            if (user == null) {
                WuleleStockTheme {
                    AuthScreen(
                        onAuthSuccess = { /* authStateFlow updates currentUser automatically */ }
                    )
                }
            } else {
                val uid = user.uid
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }

                key(uid) {
                    val viewModel: PosViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                val container = AppContainer.getInstance(app)
                                val databaseId = app.getString(R.string.firestore_database_id)
                                val firestore = FirebaseFirestore.getInstance(databaseId)
                                PosViewModel(
                                    repository = container.repository,
                                    preferences = container.preferences,
                                    cloudSync = CloudSyncRepository(firestore),
                                    currentUserId = uid,
                                    currentUserName = user.displayName ?: "Owner Toko",
                                    currentUserEmail = user.email ?: ""
                                )
                            }
                        }
                    )
                    WuleleStockApp(
                        viewModel = viewModel,
                        onSignOut = {
                            signOutFromCloud(credentialManager = credentialManager, scope = scope)
                        }
                    )
                }
            }
        }
    }
}
