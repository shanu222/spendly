package com.rtl.spendly.ui.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.data.CategoryStat
import com.rtl.spendly.ui.components.Amount
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.EmptyState
import com.rtl.spendly.ui.components.ErrorState
import com.rtl.spendly.ui.components.LoadingList
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.Panel
import com.rtl.spendly.ui.components.Pill
import com.rtl.spendly.ui.components.ProgressLine
import com.rtl.spendly.ui.components.Ring
import com.rtl.spendly.ui.components.hex
import com.rtl.spendly.ui.components.moneyText
import com.rtl.spendly.ui.components.rememberLoader
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.cleanAmount
import com.rtl.spendly.util.currencySymbol
import com.rtl.spendly.util.thisMonth
import com.rtl.spendly.util.toMajor
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.AccountBalanceWallet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsTab() {
    val month = thisMonth()
    val loader = rememberLoader(month) { api.overview(month) }
    var editing by remember { mutableStateOf<CategoryStat?>(null) }
    val data = loader.data

    PullToRefreshBox(loader.refreshing, { loader.load(pull = true) }, Modifier.fillMaxSize()) {
        when {
            data == null && loader.error != null -> ErrorState(loader.error!!, { loader.load() })
            data == null -> LoadingList()
            else -> {
                val cats = data.categories.filter { it.id != null }
                val withBudget = cats.filter { it.budget > 0 }
                val total = withBudget.sumOf { it.budget }
                val spentIn = withBudget.sumOf { it.spent }
                val over = withBudget.filter { it.spent > it.budget }
                LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Panel {
                            if (total > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                                Ring(spentIn, total, size = 104.dp, stroke = 11.dp) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${(spentIn * 100 / total)}%", style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
                                        Text("used", style = MaterialTheme.typography.labelSmall, color = extra.ink3)
                                    }
                                }
                                Spacer(Modifier.width(18.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${moneyText(spentIn)} of ${moneyText(total)}", style = MaterialTheme.typography.titleMedium)
                                    Text("this month", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
                                    Spacer(Modifier.height(10.dp))
                                    if (over.isNotEmpty()) Pill("Over on ${over.joinToString { it.name }}", extra.bad, extra.badSoft)
                                    else Pill("All budgets on track", extra.good, extra.goodSoft)
                                }
                            } else EmptyState(Icons.Outlined.AccountBalanceWallet, "No budgets yet", "Start with the two or three categories where money disappears fastest, like eating out or shopping. Tap a category below.")
                        }
                    }
                    item {
                        Text(
                            "Monthly limits carry on every month until you change them.", style = MaterialTheme.typography.bodySmall,
                            color = extra.ink3, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    items(cats, key = { it.id!! }) { c -> BudgetRow(c) { editing = c } }
                }
            }
        }
    }
    editing?.let { c -> BudgetSheet(c, onDone = { editing = null }) }
}

@Composable
private fun BudgetRow(c: CategoryStat, onEdit: () -> Unit) {
    val left = c.budget - c.spent
    Panel(onClick = onEdit, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(c.icon, c.color, 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append("${moneyText(c.spent)} spent")
                        if (c.budget > 0) append(if (left < 0) " · ${moneyText(-left)} over" else " · ${moneyText(left)} left")
                    },
                    style = MaterialTheme.typography.bodySmall, color = if (c.budget in 1 until c.spent) extra.bad else extra.ink3,
                )
            }
            if (c.budget > 0) Amount(c.budget, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            else Text("Set budget", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Outlined.Edit, null, tint = extra.ink3, modifier = Modifier.padding(start = 2.dp).width(16.dp))
        }
        if (c.budget > 0) {
            Spacer(Modifier.height(10.dp))
            ProgressLine(c.spent, c.budget, Color.hex(c.color))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetSheet(c: CategoryStat, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var value by remember { mutableStateOf(toMajor(c.budget)) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun save(amount: String) {
        busy = true
        scope.launch {
            try {
                app.api.setBudget(c.id!!, amount)
                app.toast(if ((amount.toDoubleOrNull() ?: 0.0) > 0) "Budget set for ${c.name}" else "Budget removed for ${c.name}")
                app.refresh(); sheet.hide(); onDone()
            } catch (e: ApiException) { app.toast(e.message ?: "Couldn't save the budget.") } finally { busy = false }
        }
    }

    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(c.icon, c.color, 44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(c.name, style = MaterialTheme.typography.titleLarge)
                    Text("${moneyText(c.spent)} spent this month", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
                }
            }
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value, { value = cleanAmount(it) }, label = { Text("Monthly limit") }, prefix = { Text(currencySymbol(app.currency) + " ") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.fillMaxWidth().focusRequester(focus), shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (c.budget > 0) OutlinedButton(onClick = { save("0") }, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) {
                    Text("Remove", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Button(onClick = { save(value) }, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Save budget") }
            }
        }
    }
}

