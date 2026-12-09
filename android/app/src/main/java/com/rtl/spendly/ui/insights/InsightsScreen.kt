package com.rtl.spendly.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtl.spendly.data.Insights
import com.rtl.spendly.ui.components.Amount
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.Donut
import com.rtl.spendly.ui.components.EmptyState
import com.rtl.spendly.ui.components.ErrorState
import com.rtl.spendly.ui.components.LoadingList
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.MonthBars
import com.rtl.spendly.ui.components.MonthSwitcher
import com.rtl.spendly.ui.components.Panel
import com.rtl.spendly.ui.components.Slice
import com.rtl.spendly.ui.components.hex
import com.rtl.spendly.ui.components.moneyText
import com.rtl.spendly.ui.components.rememberLoader
import com.rtl.spendly.ui.theme.Brand
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.money
import com.rtl.spendly.util.monthLabel
import com.rtl.spendly.util.pctText
import com.rtl.spendly.util.prettyDate
import com.rtl.spendly.util.thisMonth
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(openAsk: () -> Unit) {
    var month by rememberSaveable { mutableStateOf(thisMonth()) }
    val loader = rememberLoader(month) { api.insights(month) }
    val data = loader.data

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Insights", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            MonthSwitcher(month, { month = it })
        }
        PullToRefreshBox(loader.refreshing, { loader.load(pull = true) }, Modifier.weight(1f)) {
            when {
                data == null && loader.error != null -> ErrorState(loader.error!!, { loader.load() })
                data == null -> LoadingList()
                else -> LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { AskCard(openAsk) }
                    if (data.summary.spent == 0L) item {
                        Panel { EmptyState(Icons.Outlined.TrendingUp, "No spending in ${monthLabel(month)}", "Add a few expenses and your insights will appear here.") }
                    } else {
                        item { Brief(data, month) }
                        item { Stats(data) }
                        item { com.rtl.spendly.ads.NativeAdCard(com.rtl.spendly.BuildConfig.AD_INSIGHTS_NATIVE) }
                        item { ByCategory(data) }
                        item {
                            Panel {
                                Text("Last 6 months", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                val app = LocalApp.current
                                MonthBars(data.trend, month, { if (app.hideAmounts) "••••" else money(it, app.currency) })
                            }
                        }
                        item { Tips(data) }
                        if (data.topMerchants.isNotEmpty()) item {
                            ListPanel("Where you spend most", data.topMerchants.map { Triple(it.merchant, "${it.count} visit${if (it.count == 1) "" else "s"}", it.total) })
                        }
                        if (data.biggest.isNotEmpty()) item {
                            ListPanel("Biggest expenses", data.biggest.map { Triple(it.merchant ?: "Expense", prettyDate(it.date), it.amount) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AskCard(openAsk: () -> Unit) {
    Surface(onClick = openAsk, shape = RoundedCornerShape(22.dp), color = Brand.B900) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Brand.B400)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Ask Spendly", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Questions about your spending, answered from your own data.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = Color.White)
        }
    }
}

@Composable
private fun Brief(data: Insights, month: String) {
    val s = data.summary
    val top = data.categories.firstOrNull { it.spent > 0 }
    val change = s.changeVsLastMonth
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (data.ai != null) "Your month in brief" else "Summary", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(8.dp))
        Text(data.ai?.headline ?: "You spent ${moneyText(s.spent)} in ${monthLabel(month)}", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            data.ai?.summary ?: buildString {
                if (top != null) append("${top.name} was your biggest category at ${moneyText(top.spent)} (${pctText(top.share)}). ")
                if (change != null) append("That's ${pctText(abs(change))} ${if (change > 0) "more" else "less"} than last month overall.")
            },
            style = MaterialTheme.typography.bodyMedium, color = extra.ink2,
        )
    }
}

@Composable
private fun Stats(data: Insights) {
    val s = data.summary
    val change = s.changeVsLastMonth
    val cells = listOf(
        Triple("Total spent", moneyText(s.spent), if (change != null) "${if (change > 0) "▲" else "▼"} ${pctText(abs(change))} vs last month" else "First month"),
        Triple("Daily average", moneyText(s.dailyAverage), "per day so far"),
        Triple("Month-end forecast", moneyText(s.forecast), if (s.forecastReliable) "at your current pace" else "early estimate"),
        Triple("Savings rate", s.savingsRate?.let { pctText(it) } ?: "—", if (s.income > 0) "of ${moneyText(s.income)} income" else "add income in You"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cells.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { i, (k, v, sub) ->
                    Panel(Modifier.weight(1f), padding = 14.dp) {
                        Text(k, style = MaterialTheme.typography.labelMedium, color = extra.ink3)
                        Spacer(Modifier.height(4.dp))
                        Text(v, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            sub, style = MaterialTheme.typography.labelSmall, maxLines = 2,
                            color = if (k == "Total spent" && change != null) (if (change > 0) extra.bad else extra.good) else extra.ink3,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ByCategory(data: Insights) {
    val cats = data.categories.filter { it.spent > 0 }
    Panel {
        Text("By category", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Donut(cats.map { Slice(it.spent, Color.hex(it.color)) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Spent", style = MaterialTheme.typography.labelMedium, color = extra.ink3)
                    Amount(data.summary.spent, style = MaterialTheme.typography.titleMedium, compact = true)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        cats.take(8).forEach { c ->
            val d = if (c.last > 0) ((c.spent - c.last) * 100.0 / c.last).roundToInt() else null
            Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(c.icon, c.color, 32.dp)
                Spacer(Modifier.width(10.dp))
                Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (d != null && d != 0) Text("${if (d > 0) "+" else ""}$d%", style = MaterialTheme.typography.labelSmall, color = if (d > 0) extra.bad else extra.good, modifier = Modifier.padding(end = 8.dp))
                Amount(c.spent, style = MaterialTheme.typography.titleSmall)
                Text(" ${c.share.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = extra.ink3, modifier = Modifier.width(40.dp))
            }
        }
    }
}

@Composable
private fun Tips(data: Insights) {
    val tips = data.ai?.tips?.takeIf { it.isNotEmpty() } ?: data.tips
    if (tips.isEmpty()) return
    Panel {
        Text("Ways to save", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        tips.forEach { t ->
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(14.dp)) {
                Text(t.title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(t.body, style = MaterialTheme.typography.bodyMedium, color = extra.ink2)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("General guidance based on your own spending, not financial advice.", style = MaterialTheme.typography.labelSmall, color = extra.ink3)
    }
}

@Composable
private fun ListPanel(title: String, rows: List<Triple<String, String, Long>>) {
    Panel(padding = 0.dp) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 18.dp, top = 16.dp, bottom = 6.dp))
        rows.forEachIndexed { i, (name, sub, amount) ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.ink3)
                }
                Amount(amount, style = MaterialTheme.typography.titleSmall)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
