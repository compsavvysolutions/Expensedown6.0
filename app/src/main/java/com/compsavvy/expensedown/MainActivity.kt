package com.compsavvy.expensedown

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import com.compsavvy.expensedown.ui.AppRoot
import com.compsavvy.expensedown.ui.AppViewModel
import com.compsavvy.expensedown.ui.theme.HeaderBrush

class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()
    private var locked by mutableStateOf(false)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        locked = vm.prefs.value.appLock && savedInstanceState == null
        if (savedInstanceState == null) handle(intent)
        setContent {
            Box(Modifier.fillMaxSize()) {
                AppRoot(vm)
                if (locked) LockOverlay { authenticate() }
            }
        }
        if (locked) authenticate()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt > 0 && vm.prefs.value.appLock && System.currentTimeMillis() - stoppedAt > 30_000) {
            locked = true
            authenticate()
        }
    }

    private fun authenticate() {
        val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            locked = false      // no lock configured on the device: do not trap the user
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { locked = false }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle("Unlock ExpenceDown").setAllowedAuthenticators(allowed).build()
        )
    }

    /** Share → app (Gemini text, images) and "Add to ExpenceDown" text selection. */
    private fun handle(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("image/") == true) {
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let {
                        vm.navigate("import"); vm.importImages(listOf(it))
                    }
                } else intent.getStringExtra(Intent.EXTRA_TEXT)?.let { vm.ingestText(it, "SHARE") }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (!uris.isNullOrEmpty()) { vm.navigate("import"); vm.importImages(uris.toList()) }
            }
            Intent.ACTION_PROCESS_TEXT ->
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.let { vm.ingestText(it, "SHARE") }
        }
    }
}

@androidx.compose.runtime.Composable
private fun LockOverlay(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(HeaderBrush).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("🔒", fontSize = 56.sp)
        Spacer(Modifier.height(12.dp))
        Text("ExpenceDown is locked", color = Color.White, fontSize = 20.sp)
        Spacer(Modifier.height(20.dp))
        Button(onUnlock, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF060F30))) { Text("Unlock") }
    }
}
