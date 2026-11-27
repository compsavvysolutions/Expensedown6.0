@file:OptIn(ExperimentalMaterial3Api::class)

package com.compsavvy.expensedown.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*

@Composable
fun ImportScreen(vm: AppViewModel, go: (String) -> Unit) {
    val ui by vm.importUi.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris -> vm.importImages(uris) }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { text = it }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Import", "Read UPI screenshots automatically")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppCard(Modifier.appear(0)) {
                AnimatedContent(ui, transitionSpec = { fadeIn(tween(400)) + scaleIn(initialScale = 0.92f) togetherWith fadeOut(tween(250)) }, label = "importState") { st ->
                    when (st) {
                        is ImportUi.Idle -> IdlePanel { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        is ImportUi.Scanning -> ScanningPanel(st)
                        is ImportUi.Done -> DonePanel(st.summary,
                            onReview = { vm.resetImport(); go("review") },
                            onAgain = { vm.resetImport() })
                    }
                }
            }

            AppCard(Modifier.appear(1)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Add without manual checking", fontWeight = FontWeight.Bold)
                        Text(
                            if (s.autoAdd) "ON – clear entries go straight to your expenses" else "OFF – you approve each entry first",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(s.autoAdd, { v -> vm.updateSettings { it.copy(autoAdd = v) } })
                }
                Text(
                    "Received money is saved as income and never counted as an expense. Failed payments are skipped.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)
                )
            }

            AppCard(Modifier.appear(2)) {
                Text("Quick add by text or voice", fontWeight = FontWeight.Bold)
                Text(
                    "Type, speak, or paste a message from Gemini in any language – e.g. “spent ₹250 on lunch”.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("आज चाय पर 20 रुपये खर्च किए") }, minLines = 2,
                    trailingIcon = {
                        IconButton({
                            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say your expense")
                            try { voice.launch(i) } catch (e: Exception) { vm.toast("Voice input is not available on this device") }
                        }) { Icon(Icons.Rounded.Mic, "Speak") }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Button({ vm.ingestText(text, "SHARE"); text = "" }, Modifier.fillMaxWidth(), enabled = text.isNotBlank(), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Add entry")
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Tip: in Gemini tap Share → ExpenceDown, or select the text → “Add to ExpenceDown”.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun IdlePanel(onPick: () -> Unit) {
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
        -6f, 6f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bobY"
    )
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.offset(y = bob.dp).size(84.dp).clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.DocumentScanner, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.height(14.dp))
        Text("Upload payment screenshots", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Text(
            "PhonePe, Google Pay, Paytm and bank history screens. Select several at once.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp)
        )
        Spacer(Modifier.height(6.dp))
        Button(onPick, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Rounded.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp)); Text("Choose screenshots", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ScanningPanel(st: ImportUi.Scanning) {
    val t = rememberInfiniteTransition(label = "scan")
    val laser by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Reverse), label = "laser")
    val dots by t.animateFloat(0f, 3f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "dots")
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(width = 150.dp, height = 240.dp).clip(RoundedCornerShape(20.dp)).background(Color.Black)) {
            if (st.uri != null) AsyncImage(st.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.85f)
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height * laser
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Blue.copy(alpha = 0.55f), Color.Transparent), y - 60f, y + 60f))
                drawLine(Color(0xFF7AA2FF), Offset(0f, y), Offset(size.width, y), 5f, StrokeCap.Round)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Reading screenshot ${st.current} of ${st.total}" + ".".repeat(dots.toInt() + 1), fontWeight = FontWeight.Bold)
        Text("Finding payments, amounts and dates…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(progress = { st.current.toFloat() / st.total }, Modifier.fillMaxWidth().clip(CircleShape))
    }
}

@Composable
private fun DonePanel(sum: ImportSummary, onReview: () -> Unit, onAgain: () -> Unit) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 200f)) }
    val draw = remember { Animatable(0f) }
    LaunchedEffect(Unit) { draw.animateTo(1f, tween(700, delayMillis = 150)) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size((84 * pop.value).dp.coerceAtLeast(1.dp))) {
            drawCircle(IncomeGreen)
            val p = Path().apply {
                moveTo(size.width * 0.28f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.68f)
                lineTo(size.width * 0.74f, size.height * 0.34f)
            }
            val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(p, false) }
            val out = Path()
            measure.getSegment(0f, measure.length * draw.value, out, true)
            drawPath(out, Color.White, style = Stroke(size.width * 0.08f, cap = StrokeCap.Round))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (sum.read == 0) "No payments found" else "${sum.read} payment${if (sum.read == 1) "" else "s"} found",
            fontWeight = FontWeight.ExtraBold, fontSize = 20.sp
        )
        Spacer(Modifier.height(6.dp))
        if (sum.read == 0) {
            Text(
                "Try a clearer, full-width screenshot of the History / transactions screen.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text("${sum.added} added directly • ${sum.pending} waiting for approval", fontSize = 13.sp)
            if (sum.failedSkipped > 0) Text("${sum.failedSkipped} failed payment(s) skipped", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (sum.needCheck > 0) Text("${sum.needCheck} need your check (amount unclear)", fontSize = 12.sp, color = Amber, fontWeight = FontWeight.SemiBold)
            if (sum.duplicates > 0) Text("${sum.duplicates} possible duplicate(s)", fontSize = 12.sp, color = Amber, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (sum.pending > 0) Button(onReview, shape = RoundedCornerShape(14.dp)) { Text("Review ${sum.pending}") }
            OutlinedButton(onAgain, shape = RoundedCornerShape(14.dp)) { Text("Import more") }
        }
    }
}
