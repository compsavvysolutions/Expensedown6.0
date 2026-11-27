@file:OptIn(ExperimentalMaterial3Api::class)

package com.compsavvy.expensedown.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compsavvy.expensedown.core.*
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun ReportsScreen(vm: AppViewModel) {
    val all by vm.txns.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val d by vm.dashboard.collectAsStateWithLifecycle()
    var period by remember { mutableIntStateOf(1) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = remember { System.currentTimeMillis() }

    val from = when (period) { 0 -> Times.startOfWeek(now); 1 -> Times.startOfMonth(now); else -> Times.startOfYear(now) }
    val to = when (period) { 0 -> Times.addDays(from, 7); 1 -> Times.addMonths(from, 1); else -> Times.addMonths(from, 12) }
    val inRange = remember(all, period) { all.filter { it.dateMillis in from until to } }
    val expenses = inRange.filter { it.type == "EXPENSE" }
    val income = inRange.filter { it.type == "INCOME" }.sumOf { it.amount }
    val total = expenses.sumOf { it.amount }
    val slices = Stats.slices(expenses)
    val days = (((minOf(now, to) - from) / 86_400_000L) + 1).coerceAtLeast(1)
    val biggest = expenses.maxByOrNull { it.amount }

    // bar series for the chosen period
    val (barValues, barLabels) = remember(all, period) {
        when (period) {
            0 -> (0..6).map { i -> val st = Times.addDays(from, i); Stats.expenseSum(all, st, Times.addDays(st, 1)) } to
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            1 -> (0..4).map { i -> val st = Times.addDays(from, i * 7); Stats.expenseSum(all, st, minOf(Times.addDays(st, 7), to)) } to
                listOf("W1", "W2", "W3", "W4", "W5")
            else -> (0..11).map { i -> val st = Times.addMonths(from, i); Stats.expenseSum(all, st, Times.addMonths(st, 1)) } to
                listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
        }
    }
    val limit = when (period) { 0 -> s.weeklyLimit; 1 -> s.monthlyLimit; else -> s.yearlyLimit }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Reports", "Your spending at a glance", trailing = {
            IconButton({
                scope.launch {
                    val uri = vm.exportUri()
                    val i = Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(i, "Export expenses (CSV)"))
                }
            }) { Icon(Icons.Rounded.IosShare, "Export CSV", tint = Color.White) }
        })
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Week", "Month", "Year").forEachIndexed { i, l ->
                        SegmentedButton(period == i, { period = i }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(l) }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Spent", Fmt.money(total), ExpenseRed, Modifier.weight(1f))
                    StatTile("Received", Fmt.money(income), IncomeGreen, Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Avg / day", Fmt.money(total / days), Blue, Modifier.weight(1f))
                    val saved = income - total
                    StatTile("Net", (if (saved >= 0) "+" else "-") + Fmt.money(kotlin.math.abs(saved)), if (saved >= 0) IncomeGreen else ExpenseRed, Modifier.weight(1f))
                }
            }
            item {
                AppCard(Modifier.appear(1)) {
                    SectionTitle(when (period) { 0 -> "This week"; 1 -> "This month by week"; else -> "This year by month" })
                    if (limit > 0) Text("Dashed line = limit ${Fmt.money(limit)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    BarChart(barValues, barLabels, limit = limit)
                }
            }
            item {
                AppCard(Modifier.appear(2)) {
                    SectionTitle("By category")
                    if (slices.isEmpty()) EmptyState("📊", "No expenses in this period", "Add entries to see the breakdown.")
                    else {
                        DonutChart(slices, "Spent", Fmt.compact(total), Modifier.fillMaxWidth(0.62f).align(Alignment.CenterHorizontally))
                        Spacer(Modifier.height(14.dp))
                        slices.forEach { sl ->
                            val frac = (sl.value / total).toFloat()
                            Column(Modifier.padding(vertical = 5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(Categories.find(sl.label).emoji, fontSize = 16.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(sl.label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(Fmt.money(sl.value), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("  ${(frac * 100).toInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { frac }, Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color = Color(sl.color), trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item {
                AppCard(Modifier.appear(3)) {
                    SectionTitle("Income vs expense (6 months)")
                    Spacer(Modifier.height(8.dp))
                    TrendChart(d.months.map { it.expense }, d.months.map { it.income }, d.months.map { it.label })
                }
            }
            item {
                AppCard(Modifier.appear(4)) {
                    SectionTitle("Top places")
                    val tops = Stats.topMerchants(expenses, 5)
                    if (tops.isEmpty()) Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    tops.forEachIndexed { i, (name, amt) ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", Modifier.width(24.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(name, Modifier.weight(1f), maxLines = 1)
                            Text(Fmt.money(amt), fontWeight = FontWeight.Bold)
                        }
                    }
                    if (biggest != null) {
                        Spacer(Modifier.height(8.dp))
                        Text("Biggest expense: ${biggest.merchant} • ${Fmt.money(biggest.amount)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
    }
}
