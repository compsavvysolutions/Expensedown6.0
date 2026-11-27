@file:OptIn(ExperimentalMaterial3Api::class)

package com.compsavvy.expensedown.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(vm: AppViewModel, go: (String) -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val all by vm.txns.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.savePhoto(uri) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).background(HeaderBrush)) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Avatar(s.photoPath, s.name, 112.dp)
                    Box(Modifier.align(Alignment.BottomEnd).size(36.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PhotoCamera, "Change photo", tint = Blue, modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(s.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                if (s.occupation.isNotBlank() || s.city.isNotBlank())
                    Text(listOf(s.occupation, s.city).filter { it.isNotBlank() }.joinToString(" • "), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            }
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Your details", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    TextButton({ editing = true }) { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Edit") }
                }
                InfoRow(Icons.Rounded.Email, s.email)
                InfoRow(Icons.Rounded.Phone, "+91 ${s.phone}")
                InfoRow(Icons.Rounded.ReceiptLong, "${all.size} entries tracked")
            }
            MenuRow(Icons.Rounded.Speed, "Spending limits", "Daily, weekly, monthly, yearly – optional") { go("limits") }
            MenuRow(Icons.Rounded.Repeat, "Recurring expenses", "Rent, subscriptions, EMIs") { go("recurring") }
            MenuRow(Icons.Rounded.FactCheck, "Review queue", "Approve imported entries") { go("review") }
            MenuRow(Icons.Rounded.Settings, "Settings", "Theme, auto-capture, Gemini, security") { go("settings") }
            Text("ExpenceDown 1.0 • by Compsavvy – where technology meets business", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }

    if (editing) {
        var name by remember { mutableStateOf(s.name) }
        var phone by remember { mutableStateOf(s.phone) }
        var email by remember { mutableStateOf(s.email) }
        var occ by remember { mutableStateOf(s.occupation) }
        var city by remember { mutableStateOf(s.city) }
        AlertDialog(
            onDismissRequest = { editing = false }, title = { Text("Edit profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(phone, { phone = it.filter(Char::isDigit).take(10) }, label = { Text("Mobile") }, singleLine = true)
                    OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(occ, { occ = it }, label = { Text("Occupation") }, singleLine = true)
                    OutlinedTextField(city, { city = it }, label = { Text("City") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton({
                    if (name.trim().length >= 2) {
                        vm.updateSettings { it.copy(name = name.trim(), phone = phone, email = email.trim(), occupation = occ.trim(), city = city.trim()) }
                        editing = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton({ editing = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text.ifBlank { "—" })
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun listenerEnabled() = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    var listener by remember { mutableStateOf(listenerEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { listener = listenerEnabled() }
    var wipe by remember { mutableStateOf(false) }
    var key by remember(s.geminiKey) { mutableStateOf(s.geminiKey) }
    var model by remember(s.geminiModel) { mutableStateOf(s.geminiModel) }

    val smsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.updateSettings { it.copy(smsCapture = ok) }
        if (!ok) vm.toast("SMS permission denied")
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Settings", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AppCard {
                Text("Appearance", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("System", "Light", "Dark").forEachIndexed { i, l ->
                        SegmentedButton(s.theme == i, { vm.updateSettings { it.copy(theme = i) } }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(l) }
                    }
                }
            }
            AppCard {
                Text("Automatic capture", fontWeight = FontWeight.Bold)
                Text("Entries from these sources go to the review queue (or straight in, if auto-add is on).", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ToggleRow("Add without manual checking", "Clear entries skip the approval step", s.autoAdd) { v -> vm.updateSettings { it.copy(autoAdd = v) } }
                ToggleRow("UPI app notifications", "PhonePe, GPay, Paytm, BHIM…", s.notifCapture && listener) { v ->
                    if (v && !listener) {
                        vm.updateSettings { it.copy(notifCapture = true) }
                        ctx.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    } else vm.updateSettings { it.copy(notifCapture = v) }
                }
                ToggleRow("Bank SMS", "Debit / credit alerts", s.smsCapture) { v ->
                    if (!v) vm.updateSettings { it.copy(smsCapture = false) }
                    else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED)
                        vm.updateSettings { it.copy(smsCapture = true) }
                    else smsPerm.launch(Manifest.permission.RECEIVE_SMS)
                }
            }
            AppCard {
                Text("Gemini & multi-language (optional)", fontWeight = FontWeight.Bold)
                Text(
                    "Share any message from Gemini to this app. Without a key, common languages are understood offline. " +
                        "With a Google AI Studio key, Gemini reads messages in every language.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Gemini API key") }, singleLine = true)
                OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Model name") }, singleLine = true)
                TextButton({ vm.updateSettings { it.copy(geminiKey = key.trim(), geminiModel = model.trim().ifBlank { "gemini-2.5-flash" }) }; vm.toast("Saved") }) { Text("Save") }
            }
            AppCard {
                Text("Security", fontWeight = FontWeight.Bold)
                ToggleRow("App lock", "Fingerprint / face / screen lock", s.appLock) { v ->
                    val can = BiometricManager.from(ctx).canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    ) == BiometricManager.BIOMETRIC_SUCCESS
                    if (v && !can) vm.toast("Set up a screen lock on your phone first")
                    else vm.updateSettings { it.copy(appLock = v) }
                }
            }
            AppCard {
                Text("Data", fontWeight = FontWeight.Bold)
                TextButton({
                    scope.launch {
                        val uri = vm.exportUri()
                        val i = Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(i, "Export CSV"))
                    }
                }) { Text("Export all entries (CSV)") }
                TextButton({ wipe = true }) { Text("Delete all entries", color = ExpenseRed) }
            }
        }
    }
    if (wipe) AlertDialog(
        onDismissRequest = { wipe = false }, title = { Text("Delete all entries?") }, text = { Text("This cannot be undone.") },
        confirmButton = { TextButton({ vm.wipeAll(); wipe = false }) { Text("Delete", color = ExpenseRed) } },
        dismissButton = { TextButton({ wipe = false }) { Text("Cancel") } }
    )
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}
