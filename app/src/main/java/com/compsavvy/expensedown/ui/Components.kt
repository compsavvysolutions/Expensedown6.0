package com.compsavvy.expensedown.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.compsavvy.expensedown.core.Categories
import com.compsavvy.expensedown.core.Fmt
import com.compsavvy.expensedown.data.Txn
import com.compsavvy.expensedown.ui.theme.*
import kotlinx.coroutines.delay
import java.io.File

/** Staggered fade + slide-up entrance for list items and cards. */
@Composable
fun Modifier.appear(index: Int = 0): Modifier {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(index * 70L); on = true }
    val a by animateFloatAsState(if (on) 1f else 0f, tween(500, easing = FastOutSlowInEasing), label = "appear")
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 48f }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) { Column(Modifier.padding(18.dp), content = content) }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** Gradient header used on every screen so the app looks consistent. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
            .background(HeaderBrush)
    ) {
        Row(
            Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                }
            } else Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (subtitle != null) Text(subtitle, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
            }
            trailing()
        }
    }
}

@Composable
fun Avatar(photoPath: String, name: String, size: Dp, modifier: Modifier = Modifier) {
    val file = remember(photoPath) { if (photoPath.isNotBlank()) File(photoPath).takeIf { it.exists() } else null }
    Box(
        modifier.size(size).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))
            .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (file != null) {
            AsyncImage(file, "Profile photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(
                name.trim().take(1).uppercase().ifBlank { "?" },
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

@Composable
fun AnimatedMoney(value: Double, modifier: Modifier = Modifier, fontSize: Int = 32, color: Color = Color.Unspecified) {
    val v by animateFloatAsState(value.toFloat(), tween(900, easing = FastOutSlowInEasing), label = "money")
    Text(Fmt.money(v.toDouble()), modifier, fontSize = fontSize.sp, fontWeight = FontWeight.ExtraBold, color = color)
}

@Composable
fun CategoryBubble(category: String, size: Dp = 44.dp) {
    val c = Categories.find(category)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(Color(c.color).copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) { Text(c.emoji, fontSize = (size.value * 0.46f).sp) }
}

@Composable
fun TxnRow(t: Txn, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val income = t.type == "INCOME"
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryBubble(t.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.merchant, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${t.category} • ${Fmt.shortDate(t.dateMillis)}", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
            )
        }
        Text(
            (if (income) "+" else "-") + Fmt.money(t.amount),
            fontWeight = FontWeight.Bold, color = if (income) IncomeGreen else ExpenseRed
        )
    }
}

@Composable
fun EmptyState(emoji: String, title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 48.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
}
