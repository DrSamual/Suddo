package com.example.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.admin.auth.AdminAuthScreen
import com.example.admin.auth.signOutAdmin
import com.example.admin.data.AdminRepository
import com.example.admin.theme.AdminRed
import com.example.admin.theme.ShuddhoAdminTheme
import com.example.admin.ui.AdminAccessState
import com.example.admin.ui.AdminDashboardScreen
import com.example.admin.ui.AdminViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val firebaseReady = try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this) != null
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
        enableEdgeToEdge()
        setContent {
            ShuddhoAdminTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (firebaseReady && FirebaseApp.getApps(this).isNotEmpty()) {
                        ShuddhoAdminRoot()
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                            Text(
                                text = "Firebase কনফিগারেশন পাওয়া যায়নি। অনুগ্রহ করে admin/google-services.json যাচাই করে আবার বিল্ড করুন।",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShuddhoAdminRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AdminAuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedAdminApp(uid = user.uid, email = user.email)
        }
    }
}

@Composable
private fun AuthenticatedAdminApp(uid: String, email: String?) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val clipboardManager = LocalClipboardManager.current

    val viewModel: AdminViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(
                    appContext.getString(R.string.firestore_database_id)
                )
                AdminViewModel(
                    repository = AdminRepository(db),
                    currentUid = uid,
                    currentEmail = email
                )
            }
        }
    )

    val accessState by viewModel.accessState.collectAsStateWithLifecycle()

    when (val state = accessState) {
        is AdminAccessState.Checking -> {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("এডমিন অনুমতি যাচাই হচ্ছে...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is AdminAccessState.Denied -> {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = AdminRed)
                    Text(
                        text = "এডমিন অনুমতি নেই (Access Denied)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AdminRed,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${state.email ?: "Unknown"} অ্যাকাউন্টটি এডমিন তালিকায় নেই। নিচের UID কপি করে প্রধান এডমিনকে দিন অথবা অনুমোদিত গুগল অ্যাকাউন্ট দিয়ে সাইন-ইন করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "UID: ${state.uid}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Button(
                        onClick = { clipboardManager.setText(AnnotatedString(state.uid)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("UID কপি করুন")
                    }
                    OutlinedButton(
                        onClick = { signOutAdmin(credentialManager, scope) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("সাইন-আউট করুন")
                    }
                }
            }
        }

        is AdminAccessState.Authorized -> {
            AdminDashboardScreen(
                viewModel = viewModel,
                onSignOut = { signOutAdmin(credentialManager, scope) }
            )
        }
    }
}
