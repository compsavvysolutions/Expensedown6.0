@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package com.compsavvy.expensedown.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.compsavvy.expensedown.data.Txn
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*

/** Approval queue: every imported / captured entry waits here until the user approves it (unless auto-add is on). */
@Composable
fun ReviewScreen(vm: AppViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val pending by vm.pending.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val sure = pending.count { it.amount > 0 }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Review entries", if (pending.isEmpty()) "All caught up" else "${pending.size} waiting for your approval", onBack = onBack)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Add without checking", fontWeight = FontWeight.SemiBold)
                Text(
                    "Future imports are added directly. Doubtful ones still ask you.", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(s.autoAdd, { v -> vm.updateSettings { it.copy(autoAdd = v) } })
        }
        if (pending.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ vm.approveAll() }, Modifier.weight(1f), enabled = sure > 0, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.DoneAll, null); Spacer(Modifier.width(6.dp)); Text("Approve all ($sure)")
                }
                OutlinedButton({ vm.rejectAll() }, shape = RoundedCornerShape(14.dp)) { Text("Reject all") }
            }
        }
        if (pending.isEmpty()) {
            EmptyState("✅", "Nothing to review", "Scan a screenshot or share text from Gemini to add entries.")
        }
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(pending, key = { it.id }) { t ->
                ReviewCard(
                    t, Modifier.animateItem(),
                    onApprove = { vm.approve(t) }, onReject = { vm.reject(t) }, onEdit = { go("edit/${t.id}") },
                    onType = { vm.updatePending(t.copy(type = it, category = if (it == "INCOME") "Other Income" else "Others")) },
                    onCategory = { vm.updatePending(t.copy(category = it)) }
                )
            }
        }
    }
}

@Composable
private fun ReviewCard(
    t: Txn, modifier: Modifier, onApprove: () -> Unit, onReject: () -> Unit, onEdit: () -> Unit,
    onType: (String) -> Unit, onCategory: (String) -> Unit
) {
    val income = t.type == "INCOME"
    var menu by remember { mutableStateOf(false) }
    AppCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBubble(t.category, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.merchant, fontWeight = FontWeight.Bold, maxLines = 2)
                Text("${Fmt.date(t.dateMillis)} • ${t.source.lowercase().replaceFirstChar { it.uppercase() }}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                if (t.amount > 0) (if (income) "+" else "-") + Fmt.money(t.amount) else "₹ ?",
                fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = if (income) IncomeGreen else ExpenseRed
            )
        }
        if (t.needsCheck || t.duplicateHint) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (t.needsCheck) Tag(if (t.amount > 0) "Please verify the amount" else "Amount not read – tap Edit", Amber)
                if (t.duplicateHint) Tag("Possible duplicate", ExpenseRed)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(!income, { onType("EXPENSE") }, { Text("Expense") })
            FilterChip(income, { onType("INCOME") }, { Text("Received") })
            Box {
                AssistChip({ menu = true }, { Text(t.category, maxLines = 1) }, trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) })
                DropdownMenu(menu, { menu = false }) {
                    Categories.forType(t.type).forEach { c ->
                        DropdownMenuItem({ Text("${c.emoji} ${c.name}") }, { onCategory(c.name); menu = false })
                    }
                }
            }
        }
        if (income) Text("Received money is not counted as an expense.", fontSize = 12.sp, color = IncomeGreen, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onReject, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Close, null, tint = ExpenseRed); Spacer(Modifier.width(4.dp)); Text("Reject")
            }
            OutlinedButton(onEdit, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Edit, null); Spacer(Modifier.width(4.dp)); Text("Edit")
            }
            Button(onApprove, Modifier.weight(1.2f), enabled = t.amount > 0, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(4.dp)); Text("Approve")
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Text(
        text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
