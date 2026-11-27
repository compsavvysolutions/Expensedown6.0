@file:OptIn(ExperimentalMaterial3Api::class)

package com.compsavvy.expensedown.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compsavvy.expensedown.core.Fmt
import com.compsavvy.expensedown.core.LimitStatus
import com.compsavvy.expensedown.core.Times
import com.compsavvy.expensedown.ui.*
import com.compsavvy.expensedown.ui.theme.*

@Composable
fun HomeScreen(vm: AppViewModel, go: (String) -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val d by vm.dashboard.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val now = remember { System.currentTimeMillis() }
    val hour = Times.hourOfDay(now)
    val first = s.name.trim().substringBefore(' ')

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // ---------- header with photo, greeting and month summary
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).background(HeaderBrush)) {
                    Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${Fmt.greeting(hour)} ${Fmt.greetingEmoji(hour)}", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                                Text(first.ifBlank { "there" }, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Avatar(s.photoPath, s.name, 52.dp, Modifier.clickable { go("profile") })
                        }
                        Spacer(Modifier.height(20.dp))
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.14f)).padding(18.dp)
                        ) {
                            Text("Spent in ${Fmt.monthYear(now)}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                            AnimatedMoney(d.month, fontSize = 36, color = Color.White)
                            val diff = d.month - d.prevMonth
                            if (d.prevMonth > 0) {
                                Text(
                                    (if (diff >= 0) "▲ " else "▼ ") + Fmt.money(kotlin.math.abs(diff)) + " vs last month",
                                    color = if (diff >= 0) Color(0xFFFFB4B6) else Color(0xFF9BF0C8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MiniStat("Today", Fmt.money(d.today), Modifier.weight(1f))
                                MiniStat("This week", Fmt.money(d.week), Modifier.weight(1f))
                                MiniStat("Income", Fmt.money(d.monthIncome), Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // ---------- quick actions
            item {
                Row(Modifier.padding(horizontal = 20.dp).appear(1), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(Icons.Rounded.Add, "Add", Modifier.weight(1f)) { go("edit/-1") }
                    QuickAction(Icons.Rounded.DocumentScanner, "Scan", Modifier.weight(1f)) { go("import") }
                    QuickAction(Icons.Rounded.FactCheck, "Review", Modifier.weight(1f), badge = pending.size) { go("review") }
                    QuickAction(Icons.Rounded.Speed, "Limits", Modifier.weight(1f)) { go("limits") }
                }
            }

            // ---------- limits (only when the user set at least one)
            if (d.limits.isNotEmpty()) {
                item {
                    AppCard(Modifier.padding(horizontal = 20.dp).appear(2)) {
                        SectionTitle("Spending limits", action = "Edit") { go("limits") }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            d.limits.forEach { LimitGauge(it) }
                        }
                        d.limits.filter { it.level > 0 }.forEach {
                            Spacer(Modifier.height(10.dp))
                            LimitBanner(it)
                        }
                    }
                }
            }

            // ---------- last 7 days
            item {
                AppCard(Modifier.padding(horizontal = 20.dp).appear(3)) {
                    SectionTitle("Last 7 days")
                    if (s.dailyLimit > 0) Text("Dashed line = your daily limit ${Fmt.money(s.dailyLimit)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    BarChart(d.last7.map { it.second }, d.last7.map { it.first }, limit = s.dailyLimit)
                }
            }

            // ---------- category donut
            item {
                AppCard(Modifier.padding(horizontal = 20.dp).appear(4)) {
                    SectionTitle("Where your money went", action = "Reports") { go("reports") }
                    if (d.categories.isEmpty()) {
                        EmptyState("🧾", "No expenses this month", "Add one or scan a UPI screenshot to see your chart.")
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DonutChart(d.categories, "Total", Fmt.compact(d.month), Modifier.weight(1f))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                d.categories.take(5).forEach { sl ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(sl.color)))
                                        Spacer(Modifier.width(8.dp))
                                        Text(sl.label, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1)
                                        Text("${(sl.value / d.month * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---------- income vs expense trend
            item {
                AppCard(Modifier.padding(horizontal = 20.dp).appear(5)) {
                    SectionTitle("Income vs expense")
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Legend(IncomeGreen, "Income"); Legend(ExpenseRed, "Expense")
                    }
                    Spacer(Modifier.height(10.dp))
                    TrendChart(d.months.map { it.expense }, d.months.map { it.income }, d.months.map { it.label })
                }
            }

            // ---------- recent
            item {
                AppCard(Modifier.padding(horizontal = 20.dp).appear(6)) {
                    SectionTitle("Recent transactions", action = "See all") { go("transactions") }
                    if (d.recent.isEmpty()) EmptyState("✨", "Nothing here yet", "Your entries will show up here.")
                    d.recent.forEach { t -> TxnRow(t, onClick = { go("edit/${t.id}") }) }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { go("edit/-1") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = Blue, contentColor = Color.White,
            icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Add expense", fontWeight = FontWeight.Bold) }
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f)).padding(10.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun QuickAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, badge: Int = 0, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BadgedBox(badge = { if (badge > 0) Badge { Text("$badge") } }) {
            Icon(icon, label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LimitGauge(l: LimitStatus) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RingGauge(l.ratio, l.level, "${(l.ratio * 100).toInt()}%")
        Spacer(Modifier.height(4.dp))
        Text(l.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text("${Fmt.compact(l.spent)} / ${Fmt.compact(l.limit)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LimitBanner(l: LimitStatus) {
    val over = l.level == 2
    val color = if (over) ExpenseRed else Amber
    val msg = if (over) "${l.label} limit exceeded by ${Fmt.money(l.spent - l.limit)}"
    else "${l.label}: only ${Fmt.money(l.limit - l.spent)} left (${(l.ratio * 100).toInt()}% used)"
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.14f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (over) Icons.Rounded.Warning else Icons.Rounded.NotificationsActive, null, tint = color)
        Spacer(Modifier.width(10.dp))
        Text(msg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}
