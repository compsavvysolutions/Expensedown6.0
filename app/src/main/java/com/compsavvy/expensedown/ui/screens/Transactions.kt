@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package com.compsavvy.expensedown.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compsavvy.expensedown.core.Categories
import com.compsavvy.expensedown.core.Fmt
import com.compsavvy.expensedown.core.Times
import com.compsavvy.expensedown.data.Txn
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun TransactionsScreen(vm: AppViewModel, go: (String) -> Unit, snackbar: SnackbarHostState) {
    val all by vm.txns.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    val scope = rememberCoroutineScope()
    val now = remember { System.currentTimeMillis() }

    val shown = remember(all, query, filter) {
        all.filter {
            (filter == "ALL" || it.type == filter) &&
                (query.isBlank() || it.merchant.contains(query, true) || it.category.contains(query, true) || it.note.contains(query, true))
        }
    }
    val grouped = remember(shown) { shown.groupBy { Times.startOfDay(it.dateMillis) }.toList() }
    val spent = shown.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    val earned = shown.filter { it.type == "INCOME" }.sumOf { it.amount }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Transactions", "${shown.size} entries")
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search merchant, category, note") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp),
                trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Rounded.Close, "Clear") } }
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("ALL" to "All", "EXPENSE" to "Expenses", "INCOME" to "Received").forEach { (k, label) ->
                    FilterChip(filter == k, { filter = k }, { Text(label) })
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Spent ${Fmt.money(spent)}   •   Received ${Fmt.money(earned)}", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (shown.isEmpty()) {
            EmptyState("🔎", "Nothing found", "Try another search, or add an entry.")
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            grouped.forEach { (day, rows) ->
                item(key = "h$day") {
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp)) {
                        Text(Fmt.dayHeader(day, now), Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        val dayTotal = rows.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                        if (dayTotal > 0) Text("-" + Fmt.money(dayTotal), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(rows, key = { it.id }) { t ->
                    SwipeRow(t, Modifier.animateItem(), onClick = { go("edit/${t.id}") }) {
                        vm.delete(t)
                        scope.launch {
                            val r = snackbar.showSnackbar("Deleted ${t.merchant}", "Undo", duration = SnackbarDuration.Short)
                            if (r == SnackbarResult.ActionPerformed) vm.restore(t)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeRow(t: Txn, modifier: Modifier, onClick: () -> Unit, onDelete: () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
        }
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(ExpenseRed).padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) { Icon(Icons.Rounded.Delete, "Delete", tint = Color.White) }
        }
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { TxnRow(t, onClick) }
    }
}

@Composable
fun EditTxnScreen(vm: AppViewModel, id: Long, onBack: () -> Unit) {
    var loaded by remember { mutableStateOf(id == -1L) }
    var existing by remember { mutableStateOf<Txn?>(null) }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("EXPENSE") }
    var merchant by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Others") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(Times.noonOf(2000, 0, 1)) }
    var showPicker by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }
    var userPickedCategory by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id == -1L) {
            date = System.currentTimeMillis()
        } else {
            vm.getTxn(id)?.let {
                existing = it; amount = if (it.amount > 0) it.amount.toString().removeSuffix(".0") else ""
                type = it.type; merchant = it.merchant; category = it.category; note = it.note; date = it.dateMillis
                userPickedCategory = true
            }
            loaded = true
        }
    }
    val amountVal = amount.toDoubleOrNull() ?: 0.0
    val cats = Categories.forType(type)

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (id == -1L) "Add entry" else "Edit entry", onBack = onBack, trailing = {
            val ex = existing
            if (ex != null && !ex.pending) IconButton({ vm.delete(ex); onBack() }) { Icon(Icons.Rounded.Delete, "Delete", tint = Color.White) }
        })
        if (!loaded) return@Column
        Column(Modifier.weight(1f).verticalScrollCompat().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("EXPENSE" to "Expense", "INCOME" to "Income / Received").forEachIndexed { i, (k, label) ->
                    SegmentedButton(type == k, {
                        type = k
                        if (!userPickedCategory) category = if (k == "INCOME") "Other Income" else "Others"
                        else if (Categories.forType(k).none { it.name == category }) category = Categories.forType(k).last().name
                    }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            OutlinedTextField(
                amount, { v -> amount = v.filter { it.isDigit() || it == '.' }.let { f -> if (f.count { it == '.' } > 1) amount else f } },
                Modifier.fillMaxWidth(), label = { Text("Amount") }, prefix = { Text("₹ ", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold), singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                isError = tried && amountVal <= 0.0, supportingText = { if (tried && amountVal <= 0.0) Text("Enter an amount") }
            )
            OutlinedTextField(
                merchant, {
                    merchant = it
                    if (!userPickedCategory && id == -1L) category = com.compsavvy.expensedown.core.Categorizer.guess(it, type)
                },
                Modifier.fillMaxWidth(), label = { Text(if (type == "INCOME") "Received from" else "Paid to / Title") }, singleLine = true
            )
            Text("Category", fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.forEach { c ->
                    FilterChip(category == c.name, { category = c.name; userPickedCategory = true }, { Text("${c.emoji} ${c.name}") })
                }
            }
            OutlinedButton({ showPicker = true }, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.CalendarMonth, null); Spacer(Modifier.width(8.dp)); Text(Fmt.date(date))
            }
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Note (optional)") })
            Button(
                onClick = {
                    tried = true
                    if (amountVal > 0.0) {
                        val base = existing ?: Txn(amount = amountVal, type = type, merchant = "", category = category, dateMillis = date)
                        vm.save(
                            base.copy(
                                amount = amountVal, type = type, merchant = merchant.trim().ifBlank { if (type == "INCOME") "Received" else category },
                                category = category, note = note.trim(), dateMillis = date, needsCheck = false
                            )
                        )
                        onBack()
                    }
                },
                Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)
            ) { Text(if (existing?.pending == true) "Save changes" else "Save", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        }
    }
    if (showPicker) {
        val st = rememberDatePickerState(initialSelectedDateMillis = Times.localToUtcMidnight(date))
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = { TextButton({ st.selectedDateMillis?.let { date = Times.utcMidnightToLocalNoon(it) }; showPicker = false }) { Text("OK") } },
            dismissButton = { TextButton({ showPicker = false }) { Text("Cancel") } }
        ) { DatePicker(st) }
    }
}

@Composable
private fun Modifier.verticalScrollCompat(): Modifier =
    this.then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))
