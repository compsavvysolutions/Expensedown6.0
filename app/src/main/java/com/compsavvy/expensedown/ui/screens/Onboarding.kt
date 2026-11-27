@file:OptIn(ExperimentalMaterial3Api::class)

package com.compsavvy.expensedown.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compsavvy.expensedown.R
import com.compsavvy.expensedown.core.Fmt
import com.compsavvy.expensedown.core.Times
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val grow = remember { Animatable(0.5f) }
    val fade = remember { Animatable(0f) }
    val tilt = remember { Animatable(-25f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(700)) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 120f)) }
    LaunchedEffect(Unit) { tilt.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 90f)) }
    LaunchedEffect(Unit) {
        delay(2000)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(HeaderBrush)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp)
                .graphicsLayer { alpha = fade.value },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            AppLogoMark(132.dp, Modifier.scale(grow.value).graphicsLayer { rotationZ = tilt.value })
            Spacer(Modifier.height(24.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White)) { append("Expence") }
                    withStyle(SpanStyle(color = Color(0xFF2EE6A6))) { append("Down") }
                },
                fontSize = 38.sp, fontWeight = FontWeight.ExtraBold
            )
            Text("Spend smart. Spend less.", color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp)
            Spacer(Modifier.height(28.dp))
            LinearProgressIndicator(Modifier.width(120.dp).clip(CircleShape), color = Color(0xFF2EE6A6), trackColor = Color.White.copy(alpha = 0.2f))
            Spacer(Modifier.weight(1f))
            Text("from", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Image(painterResource(R.drawable.compsavvy_logo), "Compsavvy", Modifier.width(150.dp))
            }
        }
    }
}

@Composable
fun RegisterScreen(vm: AppViewModel, onRegistered: () -> Unit) {
    val s by vm.settings.collectAsState()
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var occupation by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.savePhoto(uri) }

    val nameOk = name.trim().length >= 2
    val phoneOk = phone.length == 10
    val emailOk = android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Create your profile", "A few details to personalise your app")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Avatar(s.photoPath, name, 104.dp, Modifier.background(MaterialTheme.colorScheme.primary, CircleShape))
                Box(
                    Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(Blue),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.PhotoCamera, "Add photo", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
            Text("Add a profile photo (optional)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            OutlinedTextField(
                name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Full name *") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Person, null) }, isError = tried && !nameOk,
                supportingText = { if (tried && !nameOk) Text("Please enter your name") }
            )
            OutlinedTextField(
                phone, { phone = it.filter(Char::isDigit).take(10) }, Modifier.fillMaxWidth(), label = { Text("Mobile number *") },
                singleLine = true, leadingIcon = { Icon(Icons.Rounded.Phone, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), prefix = { Text("+91 ") },
                isError = tried && !phoneOk, supportingText = { if (tried && !phoneOk) Text("Enter a 10 digit number") }
            )
            OutlinedTextField(
                email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email *") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Email, null) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                isError = tried && !emailOk, supportingText = { if (tried && !emailOk) Text("Enter a valid email") }
            )
            OutlinedTextField(
                occupation, { occupation = it }, Modifier.fillMaxWidth(), label = { Text("Occupation") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Work, null) }
            )
            OutlinedTextField(
                city, { city = it }, Modifier.fillMaxWidth(), label = { Text("City") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.LocationCity, null) }
            )
            Button(
                onClick = {
                    tried = true
                    if (nameOk && phoneOk && emailOk) {
                        vm.updateSettings {
                            it.copy(registered = true, name = name.trim(), phone = phone, email = email.trim(),
                                occupation = occupation.trim(), city = city.trim())
                        }
                        onRegistered()
                    }
                },
                Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)
            ) { Text("Continue", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            Text("Your details stay on this phone.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun WelcomeScreen(vm: AppViewModel, onDone: () -> Unit) {
    val s by vm.settings.collectAsState()
    val hour = remember { Times.hourOfDay(System.currentTimeMillis()) }
    var finished by remember { mutableStateOf(false) }
    fun go() { if (!finished) { finished = true; onDone() } }
    LaunchedEffect(Unit) { delay(3200); go() }

    val pulse by rememberInfiniteTransition(label = "ring").animateFloat(
        1f, 1.18f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ringScale"
    )
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }

    Box(Modifier.fillMaxSize().background(HeaderBrush).clickable { go() }) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp)
                .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 60f },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(150.dp).scale(pulse).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)))
                Avatar(s.photoPath, s.name, 118.dp)
            }
            Spacer(Modifier.height(28.dp))
            Text("${Fmt.greeting(hour)} ${Fmt.greetingEmoji(hour)}", color = Color.White.copy(alpha = 0.85f), fontSize = 20.sp)
            Text(s.name.ifBlank { "Friend" }, color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text("Welcome to ExpenceDown", color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
            Text("Spend smart. Spend less.", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { go() }, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy)
            ) { Text("Get started", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Image(painterResource(R.drawable.compsavvy_logo), "Compsavvy", Modifier.width(150.dp))
            }
        }
    }
}
