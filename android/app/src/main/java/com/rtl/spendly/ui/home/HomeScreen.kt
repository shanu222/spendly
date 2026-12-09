package com.rtl.spendly.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.SouthEast
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtl.spendly.EditorRequest
import com.rtl.spendly.data.Insights
import com.rtl.spendly.data.Overview
import com.rtl.spendly.ui.components.Amount
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.DailyChart
import com.rtl.spendly.ui.components.EmptyState
import com.rtl.spendly.ui.components.ErrorState
import com.rtl.spendly.ui.components.ExpenseRow
import com.rtl.spendly.ui.components.LoadingList
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.Panel
import com.rtl.spendly.ui.components.ProgressLine
import com.rtl.spendly.ui.components.Ring
import com.rtl.spendly.ui.components.SectionTitle
import com.rtl.spendly.ui.components.hex
import com.rtl.spendly.ui.components.moneyText
import com.rtl.spendly.ui.components.rememberLoader
import com.rtl.spendly.ui.theme.Brand
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.daysUntil
import com.rtl.spendly.util.dueText
import com.rtl.spendly.util.greeting
import com.rtl.spendly.util.monthLabel
import com.rtl.spendly.util.pctText
import com.rtl.spendly.util.thisMonth
import kotlin.math.abs

private const val PLAN_TAB = 2
private const val INSIGHTS_TAB = 3
private const val SPENDING_TAB = 1
private const val YOU_TAB = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onAdd: () -> Unit, openEditor: (EditorRequest) -> Unit, goTo: (Int) -> Unit) {
    val app = LocalApp.current
    val month = thisMonth()
    val overview = rememberLoader(month) { api.overview(month) }
    val insights = rememberLoader(month) { api.insights(month) }
    val data = overview.data

    PullToRefreshBox(isRefreshing = overview.refreshing, onRefresh = { overview.load(pull = true); insights.load() }, modifier = Modifier.fillMaxSize()) {
        when {
            data == null && overview.error != null -> Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) { ErrorState(overview.error!!, { overview.load() }) }
            data == null -> LoadingList(Modifier.statusBarsPadding())
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), modifier = Modifier.fillMaxSize()) {
                item {
                    Row(Modifier.statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${greeting()}, ${app.user?.firstName}", style = MaterialTheme.typography.bodyMedium, color = extra.ink3)
                            Text(monthLabel(data.month), style = MaterialTheme.typography.headlineMedium)
                        }
                        IconButton(onClick = { app.toggleHideAmounts() }) {
                            Icon(if (app.hideAmounts) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (app.hideAmounts) "Show amounts" else "Hide amounts", tint = extra.ink2)
                        }
                        Box(
                            Modifier.padding(end = 8.dp).size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clickable { goTo(YOU_TAB) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(app.user?.name?.trim()?.take(1)?.uppercase() ?: "S", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                item { Hero(data, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                item { BudgetStrip(data, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { goTo(PLAN_TAB) } }
                item { Tip(insights.data, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { goTo(INSIGHTS_TAB) } }
                item { com.rtl.spendly.ads.NativeAdCard(com.rtl.spendly.BuildConfig.AD_HOME_NATIVE, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
                if (data.recent.isEmpty()) {
                    item { ScanPrompt(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), onAdd) }
                }
                item {
                    Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), padding = 0.dp) {
                        SectionTitle("Recent spending", Modifier.padding(start = 18.dp, end = 6.dp, top = 8.dp), "See all") { goTo(SPENDING_TAB) }
                        if (data.recent.isEmpty()) {
                            EmptyState(Icons.Outlined.ReceiptLong, "No expenses yet", "Scan your first receipt or add a cash expense. It takes seconds.")
                        } else {
                            data.recent.forEach { e -> ExpenseRow(e, onClick = { openEditor(EditorRequest.Edit(e)) }) }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
                item { WhereItWent(data, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
                item {
                    Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text("This month, day by day", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        val fmt: (Long) -> String = { com.rtl.spendly.util.money(it, app.currency) }
                        DailyChart(data.daily, if (app.hideAmounts) { _ -> "••••" } else fmt)
                    }
                }
                item { ComingUp(data, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { goTo(PLAN_TAB) } }
            }
        }
    }
}

@Composable
private fun Hero(data: Overview, modifier: Modifier) {
    val s = data.summary
    val hasIncome = s.income > 0
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = extra.hero) {
        val deco = extra.heroDeco
        Box {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(deco, size.height * 0.62f, Offset(size.width * 0.98f, size.height * 0.02f))
                drawCircle(deco.copy(alpha = 0.5f), size.height * 0.45f, Offset(size.width * 0.66f, size.height * 1.18f))
            }
            Column(Modifier.padding(22.dp)) {
                Text(if (hasIncome) "Safe to spend today" else "Spent this month", style = MaterialTheme.typography.labelLarge, color = Brand.B200)
                Spacer(Modifier.height(4.dp))
                Amount(if (hasIncome) s.safeToday else s.spent, style = MaterialTheme.typography.displayMedium, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (hasIncome) "${s.daysLeft} day${if (s.daysLeft == 1) "" else "s"} left · after bills${if (s.goalMonthly > 0) " and savings goals" else ""}"
                    else "Add your monthly income in You › Profile to see what's safe to spend each day.",
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f),
                )
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                Spacer(Modifier.height(14.dp))
                Row {
                    HeroStat("Spent", s.spent, Modifier.weight(1f))
                    HeroStat(if (hasIncome) "Left of income" else "Daily average", if (hasIncome) s.remaining else s.dailyAverage, Modifier.weight(1f))
                    HeroStat(if (s.forecastReliable) "Month-end forecast" else "Early forecast", s.forecast, Modifier.weight(1f))
                }
            }
        }
    }
}


@Composable
private fun HeroStat(label: String, value: Long, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Amount(value, style = MaterialTheme.typography.titleMedium, color = Color.White, weight = FontWeight.Bold)
    }
}

@Composable
private fun BudgetStrip(data: Overview, modifier: Modifier, onOpen: () -> Unit) {
    val s = data.summary
    Panel(modifier, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (s.budgetTotal > 0) {
                Ring(s.spent, s.budgetTotal, size = 74.dp, stroke = 8.dp) {
                    Text("${s.budgetUsed.toInt()}%", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Monthly budget", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    val left = s.budgetTotal - s.spent
                    Text(
                        if (left >= 0) "${moneyText(left)} left of ${moneyText(s.budgetTotal)}" else "${moneyText(-left)} over your ${moneyText(s.budgetTotal)} budget",
                        style = MaterialTheme.typography.bodyMedium, color = if (left >= 0) extra.ink2 else extra.bad,
                    )
                }
            } else {
                val change = s.changeVsLastMonth
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(if ((change ?: 0.0) > 0) extra.badSoft else extra.goodSoft), contentAlignment = Alignment.Center) {
                    Icon(if ((change ?: 0.0) > 0) Icons.Outlined.NorthEast else Icons.Outlined.SouthEast, null, tint = if ((change ?: 0.0) > 0) extra.bad else extra.good)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (change == null) "Spending vs last month" else "${pctText(abs(change))} ${if (change > 0) "more" else "less"} than last month", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (change == null) "We'll compare once you have last month's data. Tap to set a budget." else "Last month: ${moneyText(s.lastMonthSpent)} · Tap to set a budget",
                        style = MaterialTheme.typography.bodySmall, color = extra.ink3,
                    )
                }
            }
        }
    }
}

@Composable
private fun Tip(data: Insights?, modifier: Modifier, onOpen: () -> Unit) {
    val tip = data?.ai?.tips?.firstOrNull() ?: data?.tips?.firstOrNull() ?: return
    Surface(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onOpen), shape = RoundedCornerShape(22.dp), color = extra.warnSoft) {
        Row(Modifier.padding(16.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Brand.Sun), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Lightbulb, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tip.title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(tip.body, style = MaterialTheme.typography.bodyMedium, color = extra.ink2)
                Spacer(Modifier.height(6.dp))
                Text("More insights", style = MaterialTheme.typography.labelLarge, color = extra.warn)
            }
        }
    }
}

@Composable
private fun ScanPrompt(modifier: Modifier, onAdd: () -> Unit) {
    Panel(modifier, onClick = onAdd) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(extra.goodSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DocumentScanner, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Scan your first receipt", style = MaterialTheme.typography.titleMedium)
                Text("Amount, shop, date and category are filled in for you.", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
            }
        }
    }
}

@Composable
private fun WhereItWent(data: Overview, modifier: Modifier) {
    val cats = data.categories.filter { it.spent > 0 }.take(6)
    Panel(modifier) {
        Text("Where it went", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        if (cats.isEmpty()) {
            Text("Your categories will appear here once you add spending.", style = MaterialTheme.typography.bodyMedium, color = extra.ink3)
        } else Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            cats.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryBadge(c.icon, c.color, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Amount(c.spent, style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        ProgressLine(c.spent, if (c.budget > 0) c.budget else data.summary.spent, Color.hex(c.color), 6.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComingUp(data: Overview, modifier: Modifier, onOpen: () -> Unit) {
    Panel(modifier, padding = 0.dp) {
        SectionTitle("Coming up", Modifier.padding(start = 18.dp, end = 6.dp, top = 8.dp), "Bills") { onOpen() }
        if (data.bills.isEmpty()) {
            Text(
                "Add rent, utilities and subscriptions to see them here before they're due.",
                style = MaterialTheme.typography.bodyMedium, color = extra.ink3, modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
            )
        } else data.bills.take(4).forEach { b ->
            val d = daysUntil(b.nextDue)
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.CalendarMonth, null, tint = extra.ink2, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(b.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(dueText(b.nextDue), style = MaterialTheme.typography.bodySmall, color = when { d < 0 -> extra.bad; d <= 3 -> extra.warn; else -> extra.ink3 })
                }
                Amount(b.amount, style = MaterialTheme.typography.titleSmall)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
