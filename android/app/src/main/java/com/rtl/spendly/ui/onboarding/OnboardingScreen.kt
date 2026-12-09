package com.rtl.spendly.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.ui.components.Busy
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.Panel
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.CURRENCIES
import com.rtl.spendly.util.cleanAmount
import com.rtl.spendly.util.currencySymbol
import com.rtl.spendly.util.toMajor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.DecimalFormat

@Composable
fun OnboardingScreen() {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var currency by rememberSaveable { mutableStateOf(app.user?.currency ?: "PKR") }
    var income by rememberSaveable { mutableStateOf(toMajor(app.user?.monthlyIncome)) }
    val hidden = remember { mutableStateListOf<Long>() }
    val budgets = remember { mutableStateMapOf<Long, String>() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val steps = listOf("Money basics", "Your categories", "Budgets")

    BackHandler(enabled = step > 0) { step-- }

    fun finish() {
        busy = true; error = null
        scope.launch {
            try {
                hidden.map { id -> async { app.api.setCategoryArchived(id, true) } }.awaitAll()
                budgets.filter { (id, a) -> id !in hidden && (a.toDoubleOrNull() ?: 0.0) > 0 }.map { (id, a) -> async { app.api.setBudget(id, a) } }.awaitAll()
                app.loadCategories()
                app.updateProfile(JSONObject().put("currency", currency).put("monthlyIncome", income.ifBlank { "0" }).put("onboarded", true))
            } catch (e: ApiException) {
                error = e.message
            } finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.padding(horizontal = 24.dp).padding(top = 20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.indices.forEach { i ->
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (i <= step) MaterialTheme.colorScheme.primary else extra.track))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Step ${step + 1} of 3 · ${steps[step]}", style = MaterialTheme.typography.labelLarge, color = extra.ink3)
        }

        AnimatedContent(step, Modifier.weight(1f), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "step") { s ->
            when (s) {
                0 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                    Text("Hi ${app.user?.firstName}, let's set things up", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Two quick details so Spendly can show you what's safe to spend each day.", color = extra.ink3)
                    Spacer(Modifier.height(22.dp))
                    Text("Currency", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    CurrencyGrid(currency) { currency = it }
                    Spacer(Modifier.height(22.dp))
                    OutlinedTextField(
                        income, { income = cleanAmount(it) }, label = { Text("Monthly income after tax") },
                        prefix = { Text(currencySymbol(currency) + " ") }, placeholder = { Text("e.g. 150000") },
                        supportingText = { Text("Optional. Only you can see it, and you can change it any time.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                    )
                }
                1 -> Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(24.dp))
                    Text("Which categories fit your life?", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Tap to hide the ones you won't use. You can add your own later.", color = extra.ink3)
                    Spacer(Modifier.height(18.dp))
                    LazyVerticalGrid(GridCells.Adaptive(150.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        items(app.categories, key = { it.id }) { c ->
                            val off = c.id in hidden
                            Surface(
                                onClick = { if (off) hidden.remove(c.id) else hidden.add(c.id) },
                                shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(if (off) 1.dp else 1.5.dp, if (off) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary),
                                modifier = Modifier.alpha(if (off) 0.5f else 1f),
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CategoryBadge(c.icon, c.color, 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(c.name, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (!off) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                else -> Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    val visible = app.categories.filter { it.id !in hidden }
                    val total = visible.sumOf { budgets[it.id]?.toDoubleOrNull() ?: 0.0 }
                    val inc = income.toDoubleOrNull() ?: 0.0
                    Spacer(Modifier.height(24.dp))
                    Text("Set your budgets", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Add a monthly limit for the categories you want to keep an eye on. Leave the rest empty. You can change them any time.", color = extra.ink3)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (total > 0) "Total budgeted: ${currencySymbol(currency)} ${DecimalFormat("#,##0").format(total)}" + (if (inc > 0) " · ${Math.round(total / inc * 100)}% of income" else "") else "No budgets yet. That's fine, you can add them later.",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Panel(Modifier.weight(1f), padding = 0.dp) {
                        LazyColumn {
                            items(visible, key = { it.id }) { c ->
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CategoryBadge(c.icon, c.color, 38.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(c.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    OutlinedTextField(
                                        budgets[c.id] ?: "", { budgets[c.id] = cleanAmount(it) }, placeholder = { Text("No limit", style = MaterialTheme.typography.bodySmall) },
                                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End, fontFeatureSettings = "tnum"),
                                        modifier = Modifier.width(130.dp), shape = RoundedCornerShape(12.dp),
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }

        error?.let { Text(it, color = extra.bad, modifier = Modifier.padding(horizontal = 24.dp)) }
        Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) TextButton(onClick = { step-- }) { Text("Back") }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { if (step < 2) step++ else finish() }, enabled = !busy,
                modifier = Modifier.height(52.dp), shape = RoundedCornerShape(16.dp),
            ) {
                if (busy) { Busy(); Spacer(Modifier.width(10.dp)) }
                Text(if (step < 2) "Continue" else "Go to my dashboard")
            }
        }
    }
}

@Composable
private fun CurrencyGrid(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CURRENCIES.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (code, name) ->
                    val on = code == selected
                    Surface(
                        onClick = { onSelect(code) }, shape = RoundedCornerShape(14.dp),
                        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                            Text(code, style = MaterialTheme.typography.titleSmall)
                            Text(name, style = MaterialTheme.typography.labelSmall, color = extra.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
