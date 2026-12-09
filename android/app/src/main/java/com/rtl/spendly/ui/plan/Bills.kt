package com.rtl.spendly.ui.plan

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.data.Bill
import com.rtl.spendly.ui.components.Amount
import com.rtl.spendly.ui.components.Busy
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.ConfirmDialog
import com.rtl.spendly.ui.components.EmptyState
import com.rtl.spendly.ui.components.ErrorState
import com.rtl.spendly.ui.components.LoadingList
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.Panel
import com.rtl.spendly.ui.components.moneyText
import com.rtl.spendly.ui.components.rememberLoader
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.cleanAmount
import com.rtl.spendly.util.currencySymbol
import com.rtl.spendly.util.daysUntil
import com.rtl.spendly.util.dueText
import com.rtl.spendly.util.toMajor
import com.rtl.spendly.util.today
import com.rtl.spendly.work.BillReminders
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

private val FREQ = listOf("monthly" to "Every month", "weekly" to "Every week", "yearly" to "Every year")
private fun perMonth(b: Bill): Long = when (b.frequency) { "weekly" -> b.amount * 52 / 12; "yearly" -> b.amount / 12; else -> b.amount }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsTab() {
    val app = LocalApp.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loader = rememberLoader { api.bills() }
    var form by remember { mutableStateOf<Bill?>(null) }
    var creating by remember { mutableStateOf(false) }
    var reminders by remember { mutableStateOf(app.session.billReminders) }
    val bills = loader.data

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { app.session.billReminders = true; reminders = true; BillReminders.schedule(context); app.toast("Bill reminders are on") }
        else app.toast("Allow notifications for Spendly in your phone's settings to get reminders.")
    }

    fun pay(b: Bill) = scope.launch {
        try { app.api.payBill(b.id); app.toast("${b.name} marked as paid and added to spending"); app.refresh() } catch (e: ApiException) { app.toast(e.message ?: "Couldn't update the bill.") }
    }

    PullToRefreshBox(loader.refreshing, { loader.load(pull = true) }, Modifier.fillMaxSize()) {
        when {
            bills == null && loader.error != null -> ErrorState(loader.error!!, { loader.load() })
            bills == null -> LoadingList()
            else -> LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (bills.isEmpty()) "Never miss a due date" else "About ${moneyText(bills.filter { it.active }.sumOf { perMonth(it) })} a month", style = MaterialTheme.typography.titleMedium)
                            Text("Rent, utilities, fees and subscriptions", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
                        }
                        FilledTonalButton(onClick = { creating = true }) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Add bill") }
                    }
                }
                if (!reminders && bills.isNotEmpty()) item {
                    Panel(padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text("Get a reminder the day before a bill is due.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else { app.session.billReminders = true; reminders = true; BillReminders.schedule(context); app.toast("Bill reminders are on") }
                            }) { Text("Turn on") }
                        }
                    }
                }
                if (bills.isEmpty()) item {
                    Panel { EmptyState(Icons.Outlined.CalendarMonth, "No bills yet", "Add rent, utilities, school fees and subscriptions. Spendly counts them in your forecast and reminds you before they're due.", action = "Add your first bill") { creating = true } }
                }
                items(bills, key = { it.id }) { b ->
                    val d = daysUntil(b.nextDue)
                    val cat = app.category(b.categoryId)
                    Panel(onClick = { form = b }, padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (cat != null) CategoryBadge(cat.icon, cat.color, 44.dp) else Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.CalendarMonth, null, tint = extra.ink2) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(b.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${dueText(b.nextDue)} · ${FREQ.firstOrNull { it.first == b.frequency }?.second?.lowercase() ?: b.frequency}",
                                    style = MaterialTheme.typography.bodySmall, color = when { d < 0 -> extra.bad; d <= 3 -> extra.warn; else -> extra.ink3 },
                                )
                            }
                            Amount(b.amount, style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(onClick = { pay(b) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Outlined.CheckCircle, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Mark as paid")
                        }
                    }
                }
            }
        }
    }
    if (creating || form != null) BillSheet(form) { creating = false; form = null }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BillSheet(bill: Bill?, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val subs = app.categories.firstOrNull { it.name.contains("subscription", true) }
    var name by remember { mutableStateOf(bill?.name.orEmpty()) }
    var amount by remember { mutableStateOf(toMajor(bill?.amount)) }
    var freq by remember { mutableStateOf(bill?.frequency ?: "monthly") }
    var due by remember { mutableStateOf<LocalDate?>(bill?.nextDue?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today()) }
    var categoryId by remember { mutableStateOf(bill?.categoryId ?: subs?.id) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    fun close() { scope.launch { sheet.hide() }.invokeOnCompletion { onDone() } }

    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (bill == null) "Add bill" else "Edit bill", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (bill != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, "Delete bill", tint = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(name, { name = it.take(60) }, label = { Text("Name") }, placeholder = { Text("e.g. Electricity, Netflix, Rent") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(amount, { amount = cleanAmount(it) }, label = { Text("Amount") }, prefix = { Text(currencySymbol(app.currency) + " ") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(10.dp))
            DateField("Next due", due, { due = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Text("Repeats", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FREQ.forEach { (k, l) -> FilterChip(freq == k, { freq = k }, { Text(l) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)) }
            }
            Spacer(Modifier.height(14.dp))
            Text("Category", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                app.activeCategories.forEach { c ->
                    FilterChip(
                        categoryId == c.id, { categoryId = if (categoryId == c.id) null else c.id }, { Text(c.name) },
                        leadingIcon = { CategoryBadge(c.icon, c.color, 22.dp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                    )
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp)) }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        try {
                            val body = JSONObject().put("name", name.trim()).put("amount", amount).put("frequency", freq)
                                .put("nextDue", due?.toString() ?: JSONObject.NULL).put("categoryId", categoryId ?: JSONObject.NULL)
                            app.api.saveBill(bill?.id, body)
                            app.toast(if (bill == null) "Bill added" else "Bill updated")
                            app.refresh(); close()
                        } catch (e: ApiException) { error = e.message } finally { busy = false }
                    }
                },
                enabled = !busy && name.isNotBlank() && amount.isNotBlank() && due != null, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            ) {
                if (busy) { Busy(); Spacer(Modifier.width(10.dp)) }
                Text(if (bill == null) "Add bill" else "Save")
            }
        }
    }
    if (confirmDelete && bill != null) ConfirmDialog("Delete “${bill.name}”?", "Past payments stay in your spending.", "Delete", danger = true, onConfirm = {
        scope.launch { try { app.api.deleteBill(bill.id); app.toast("Bill removed"); app.refresh(); close() } catch (e: ApiException) { error = e.message } }
    }, onDismiss = { confirmDelete = false })
}
