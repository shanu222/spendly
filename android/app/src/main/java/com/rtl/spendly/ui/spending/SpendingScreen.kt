package com.rtl.spendly.ui.spending

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rtl.spendly.EditorRequest
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.data.Expense
import com.rtl.spendly.ui.components.Amount
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.EmptyState
import com.rtl.spendly.ui.components.ErrorState
import com.rtl.spendly.ui.components.ExpenseRow
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.MonthSwitcher
import com.rtl.spendly.ui.components.Skeleton
import com.rtl.spendly.ui.components.moneyText
import com.rtl.spendly.ui.components.rememberLoader
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.exportCsv
import com.rtl.spendly.util.prettyDate
import com.rtl.spendly.util.thisMonth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SpendingScreen(openEditor: (EditorRequest) -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var month by rememberSaveable { mutableStateOf(thisMonth()) }
    var category by rememberSaveable { mutableStateOf<Long?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val loader = rememberLoader(month, category) { api.expenses(month, category) }
    val removed = remember { mutableStateListOf<Long>() }
    val snack = remember { SnackbarHostState() }

    val list = (loader.data ?: emptyList()).filter { it.id !in removed }.filter {
        val q = query.trim().lowercase()
        q.isEmpty() || "${it.merchant.orEmpty()} ${it.note.orEmpty()}".lowercase().contains(q)
    }
    val groups = list.groupBy { it.date }.toList()

    fun delete(e: Expense) {
        removed.add(e.id)
        scope.launch {
            val r = snack.showSnackbar("Expense deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) { removed.remove(e.id); return@launch }
            try { app.api.deleteExpense(e.id); app.refresh() } catch (x: ApiException) { removed.remove(e.id); app.toast(x.message ?: "Couldn't delete it.") }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Spending", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${list.size} expense${if (list.size == 1) "" else "s"} · ${moneyText(list.sumOf { it.amount })}",
                        style = MaterialTheme.typography.bodyMedium, color = extra.ink3,
                    )
                }
                IconButton(onClick = { scope.launch { exportCsv(context, app) } }) { Icon(Icons.Outlined.FileDownload, "Export all expenses") }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                MonthSwitcher(month, { month = it })
            }
            OutlinedTextField(
                query, { query = it }, placeholder = { Text("Search shop or note") }, singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Clear search") } },
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer, focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer, unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") }) }
                items(app.categories, key = { it.id }) { c ->
                    FilterChip(
                        selected = category == c.id, onClick = { category = if (category == c.id) null else c.id }, label = { Text(c.name) },
                        leadingIcon = { CategoryBadge(c.icon, c.color, 22.dp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                    )
                }
            }

            com.rtl.spendly.ads.BannerAd(com.rtl.spendly.BuildConfig.AD_SPENDING_BANNER, Modifier.padding(bottom = 6.dp))
            PullToRefreshBox(isRefreshing = loader.refreshing, onRefresh = { loader.load(pull = true) }, modifier = Modifier.weight(1f)) {
                when {
                    loader.data == null && loader.error != null -> ErrorState(loader.error!!, { loader.load() })
                    loader.data == null -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { repeat(6) { Skeleton(Modifier.fillMaxWidth().height(62.dp)) } }
                    groups.isEmpty() -> LazyColumn(Modifier.fillMaxSize()) {
                        item {
                            if (query.isNotBlank() || category != null) EmptyState(Icons.Outlined.Search, "Nothing matches", "Try a different search or category.")
                            else EmptyState(Icons.Outlined.ReceiptLong, "No spending this month", "Expenses you add will show up here, grouped by day.", action = "Add expense") { openEditor(EditorRequest.Blank) }
                        }
                    }
                    else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                        groups.forEach { (date, rows) ->
                            stickyHeader(key = "h$date") {
                                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 20.dp, vertical = 8.dp)) {
                                    Text(prettyDate(date), style = MaterialTheme.typography.labelLarge, color = extra.ink2, modifier = Modifier.weight(1f))
                                    Amount(rows.sumOf { it.amount }, style = MaterialTheme.typography.labelLarge, color = extra.ink3)
                                }
                            }
                            items(rows, key = { it.id }) { e ->
                                SwipeRow(e, onDelete = { delete(e) }) { ExpenseRow(e, showDate = false, onClick = { openEditor(EditorRequest.Edit(e)) }) }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(e: Expense, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v -> if (v == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false })
    SwipeToDismissBox(
        state = state, enableDismissFromStartToEnd = false, modifier = Modifier.animateContentSize(),
        backgroundContent = {
            Box(Modifier.fillMaxSize().padding(horizontal = 8.dp).clip(RoundedCornerShape(16.dp)).background(extra.badSoft).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Outlined.DeleteOutline, "Delete", tint = extra.bad, modifier = Modifier.size(22.dp))
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}
