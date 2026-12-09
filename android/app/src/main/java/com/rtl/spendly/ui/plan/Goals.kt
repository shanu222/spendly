package com.rtl.spendly.ui.plan

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.data.Goal
import com.rtl.spendly.ui.components.Amount
import com.rtl.spendly.ui.components.Busy
import com.rtl.spendly.ui.components.ConfirmDialog
import com.rtl.spendly.ui.components.EmptyState
import com.rtl.spendly.ui.components.ErrorState
import com.rtl.spendly.ui.components.LoadingList
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.Panel
import com.rtl.spendly.ui.components.ProgressLine
import com.rtl.spendly.ui.components.moneyText
import com.rtl.spendly.ui.components.rememberLoader
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.cleanAmount
import com.rtl.spendly.util.currencySymbol
import com.rtl.spendly.util.prettyDate
import com.rtl.spendly.util.toMajor
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

private val EMOJI = listOf("🎯", "🏠", "🚗", "✈️", "🎓", "💍", "📱", "🛟", "🕋", "💻")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsTab() {
    val loader = rememberLoader { api.goals() }
    var form by remember { mutableStateOf<Goal?>(null) }
    var creating by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<Goal?>(null) }
    val goals = loader.data

    PullToRefreshBox(loader.refreshing, { loader.load(pull = true) }, Modifier.fillMaxSize()) {
        when {
            goals == null && loader.error != null -> ErrorState(loader.error!!, { loader.load() })
            goals == null -> LoadingList()
            else -> LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (goals.isNotEmpty()) {
                                Text("${moneyText(goals.sumOf { it.saved })} saved", style = MaterialTheme.typography.titleMedium)
                                val monthly = goals.sumOf { it.monthly }
                                if (monthly > 0) Text("${moneyText(monthly)} a month keeps you on track", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
                            } else Text("Give your savings a purpose", style = MaterialTheme.typography.titleMedium)
                        }
                        FilledTonalButton(onClick = { creating = true }) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("New goal") }
                    }
                }
                if (goals.isEmpty()) item {
                    Panel { EmptyState(Icons.Outlined.Flag, "No goals yet", "An emergency fund worth three months of spending is a good first goal.", action = "Create a goal") { creating = true } }
                }
                items(goals, key = { it.id }) { g -> GoalCard(g, onEdit = { form = g }, onMove = { moving = g }) }
            }
        }
    }
    if (creating || form != null) GoalSheet(form, onDone = { creating = false; form = null })
    moving?.let { MoveSheet(it) { moving = null } }
}

@Composable
private fun GoalCard(g: Goal, onEdit: () -> Unit, onMove: () -> Unit) {
    val done = g.saved >= g.target
    Panel(onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Text(g.emoji, fontSize = 24.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleMedium)
                Text(g.targetDate?.let { "By ${prettyDate(it, full = true)}" } ?: "No deadline", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Amount(g.saved, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Text("of ${moneyText(g.target)}", style = MaterialTheme.typography.bodyMedium, color = extra.ink3)
        }
        Spacer(Modifier.height(8.dp))
        ProgressLine(g.saved, g.target, height = 10.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                done -> "Goal reached. Well done!"
                g.monthly > 0 -> "Save ${moneyText(g.monthly)} a month to get there on time."
                else -> "${moneyText(g.target - g.saved)} to go."
            },
            style = MaterialTheme.typography.bodySmall, color = if (done) extra.good else extra.ink2,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onMove, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Add or withdraw money") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalSheet(goal: Goal?, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var emoji by remember { mutableStateOf(goal?.emoji ?: "🎯") }
    var name by remember { mutableStateOf(goal?.name.orEmpty()) }
    var target by remember { mutableStateOf(toMajor(goal?.target)) }
    var saved by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(goal?.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun close() { scope.launch { sheet.hide() }.invokeOnCompletion { onDone() } }

    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (goal == null) "New goal" else "Edit goal", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (goal != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, "Delete goal", tint = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EMOJI) { e ->
                    Surface(
                        onClick = { emoji = e }, shape = RoundedCornerShape(14.dp),
                        color = if (emoji == e) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = if (emoji == e) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    ) { Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Text(e, fontSize = 22.sp) } }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(name, { name = it.take(60) }, label = { Text("What are you saving for?") }, placeholder = { Text("e.g. Emergency fund") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(target, { target = cleanAmount(it) }, label = { Text("Target amount") }, prefix = { Text(currencySymbol(app.currency) + " ") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(10.dp))
            DateField("By (optional)", date, { date = it }, Modifier.fillMaxWidth(), futureOnly = true, placeholder = "No deadline", clearable = true)
            if (goal == null) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(saved, { saved = cleanAmount(it) }, label = { Text("Already saved (optional)") }, prefix = { Text(currencySymbol(app.currency) + " ") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp)) }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        try {
                            val body = JSONObject().put("name", name.trim()).put("target", target).put("emoji", emoji).put("targetDate", date?.toString() ?: JSONObject.NULL)
                            if (goal == null) body.put("saved", saved.ifBlank { "0" })
                            app.api.saveGoal(goal?.id, body)
                            app.toast(if (goal == null) "Goal created" else "Goal updated")
                            app.refresh(); close()
                        } catch (e: ApiException) { error = e.message } finally { busy = false }
                    }
                },
                enabled = !busy && name.isNotBlank() && target.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            ) {
                if (busy) { Busy(); Spacer(Modifier.width(10.dp)) }
                Text(if (goal == null) "Create goal" else "Save goal")
            }
        }
    }
    if (confirmDelete && goal != null) ConfirmDialog("Delete “${goal.name}”?", "The goal and its saved total will be removed. Your expenses aren't affected.", "Delete", danger = true, onConfirm = {
        scope.launch { try { app.api.deleteGoal(goal.id); app.toast("Goal deleted"); app.refresh(); close() } catch (e: ApiException) { error = e.message } }
    }, onDismiss = { confirmDelete = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoveSheet(g: Goal, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amount by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun move(sign: Int) {
        val v = amount.toDoubleOrNull() ?: return
        busy = true
        scope.launch {
            try {
                app.api.moveGoal(g.id, sign * v)
                app.toast(if (sign > 0) "Added to ${g.name}" else "Taken from ${g.name}")
                app.refresh(); sheet.hide(); onDone()
            } catch (e: ApiException) { app.toast(e.message ?: "Couldn't update the goal.") } finally { busy = false }
        }
    }
    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp)) {
            Text("${g.emoji}  ${g.name}", style = MaterialTheme.typography.titleLarge)
            Text("${moneyText(g.saved)} saved of ${moneyText(g.target)}", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(amount, { amount = cleanAmount(it) }, label = { Text("Amount") }, prefix = { Text(currencySymbol(app.currency) + " ") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), textStyle = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { move(-1) }, enabled = !busy && amount.isNotBlank(), modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Outlined.Remove, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Withdraw")
                }
                Button(onClick = { move(1) }, enabled = !busy && amount.isNotBlank(), modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Add")
                }
            }
        }
    }
}
