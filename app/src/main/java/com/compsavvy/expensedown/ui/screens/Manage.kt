@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.compsavvy.expensedown.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compsavvy.expensedown.core.Categories
import com.compsavvy.expensedown.core.Fmt
import com.compsavvy.expensedown.data.Recurring
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*

/** Optional daily / weekly / monthly / yearly limits. Leave a switch off and that limit simply does not exist. */
@Composable
fun LimitsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val d by vm.dashboard.collectAsStateWithLifecycle()
    data class Row4(val label: String, val initial: Double, val spent: Double)
    val rows = listOf(
        Row4("Daily", s.dailyLimit, d.today), Row4("Weekly", s.weeklyLimit, d.week),
        Row4("Monthly", s.monthlyLimit, d.month), Row4("Yearly", s.yearlyLimit, d.year)
    )
    val on = remember { mutableStateListOf(*rows.map { it.initial > 0 }.toTypedArray()) }
    val txt = remember { mutableStateListOf(*rows.map { if (it.initial > 0) it.initial.toLong().toString() else "" }.toTypedArray()) }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader("Spending limits", "Optional – set only what you need", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEachIndexed { i, r ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${r.label} limit", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Spent so far: ${Fmt.money(r.spent)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(on[i], { on[i] = it })
                    }
                    AnimatedVisibility(on[i]) {
                        OutlinedTextField(
                            txt[i], { v -> txt[i] = v.filter(Char::isDigit).take(9) },
                            Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("Amount") }, prefix = { Text("₹ ") },
                            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
            }
            Button(
                onClick = {
                    fun v(i: Int) = if (on[i]) (txt[i].toDoubleOrNull() ?: 0.0) else 0.0
                    vm.updateSettings { it.copy(dailyLimit = v(0), weeklyLimit = v(1), monthlyLimit = v(2), yearlyLimit = v(3)) }
                    vm.toast("Limits saved")
                    onBack()
                },
                Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)
            ) { Text("Save limits", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            Text(
                "When a limit is set, your dashboard shows a gauge that turns amber at 75% and red when exceeded.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RecurringScreen(vm: AppViewModel, onBack: () -> Unit) {
    val list by vm.recurring.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Recurring expenses", "Rent, subscriptions, EMIs – added automatically", onBack = onBack)
            if (list.isEmpty()) EmptyState("🔁", "No recurring expenses", "Tap + to add rent, Wi-Fi, OTT or EMI.")
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                list.forEach { r ->
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryBubble(r.category)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.title, fontWeight = FontWeight.Bold)
                                Text("${Fmt.money(r.amount)} • every month on day ${r.dayOfMonth}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton({ vm.deleteRecurring(r) }) { Icon(Icons.Rounded.Delete, "Delete", tint = ExpenseRed) }
                        }
                    }
                }
            }
        }
        FloatingActionButton({ show = true }, Modifier.align(Alignment.BottomEnd).padding(24.dp), containerColor = Blue, contentColor = Color.White) {
            Icon(Icons.Rounded.Add, "Add")
        }
    }
    if (show) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var day by remember { mutableStateOf("1") }
        var cat by remember { mutableStateOf("Rent & Home") }
        AlertDialog(
            onDismissRequest = { show = false }, title = { Text("New recurring expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount ₹") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, label = { Text("Day of month (1-28)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Categories.expense.forEach { c -> FilterChip(cat == c.name, { cat = c.name }, { Text(c.emoji) }) }
                    }
                    Text(cat, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton({
                    val a = amount.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && a > 0) {
                        vm.addRecurring(Recurring(title = title.trim(), amount = a, category = cat, dayOfMonth = (day.toIntOrNull() ?: 1).coerceIn(1, 28)))
                        show = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton({ show = false }) { Text("Cancel") } }
        )
    }
}
