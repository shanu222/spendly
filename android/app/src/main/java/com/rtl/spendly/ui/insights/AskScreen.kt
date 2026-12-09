package com.rtl.spendly.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.ui.components.BackTopBar
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.theme.Brand
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.currencySymbol
import kotlinx.coroutines.launch

private data class Msg(val mine: Boolean, val text: String)

@Composable
fun AskScreen(onBack: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val msgs = remember { mutableStateListOf<Msg>() }
    var q by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val suggestions = listOf(
        "Where did most of my money go this month?",
        "How does this month compare with last month?",
        "Can I afford a ${currencySymbol(app.currency)} 20,000 purchase this month?",
        "Which subscription costs me the most?",
    )
    LaunchedEffect(msgs.size, busy) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size) }

    fun ask(text: String) {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        q = ""; msgs.add(Msg(true, t)); busy = true
        scope.launch {
            val answer = try { app.api.ask(t) } catch (e: ApiException) { e.message ?: "Sorry, I couldn't answer that right now." }
            msgs.add(Msg(false, answer)); busy = false
        }
    }

    Scaffold(
        topBar = { BackTopBar("Ask Spendly", onBack) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(Modifier.navigationBarsPadding().imePadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        q, { q = it.take(400) }, placeholder = { Text("Ask about your spending…") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(22.dp), maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { ask(q) }),
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(onClick = { ask(q) }, enabled = q.isNotBlank() && !busy, modifier = Modifier.size(52.dp)) { Icon(Icons.AutoMirrored.Outlined.Send, "Send") }
                }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (msgs.isEmpty()) item {
                Column {
                    Text("Ask anything about your own spending. Answers use only your Spendly data.", color = extra.ink3, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.size(14.dp))
                    suggestions.forEach { s -> SuggestionChip(onClick = { ask(s) }, label = { Text(s) }, modifier = Modifier.padding(bottom = 4.dp)) }
                }
            }
            itemsIndexed(msgs) { _, m ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (m.mine) 20.dp else 6.dp, bottomEnd = if (m.mine) 6.dp else 20.dp),
                        color = if (m.mine) Brand.B800 else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.widthIn(max = 320.dp),
                    ) {
                        Text(m.text, color = if (m.mine) Color.White else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                    }
                }
            }
            if (busy) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Looking at your numbers…", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
                }
            }
        }
    }
}
