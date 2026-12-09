package com.rtl.spendly.ui.expense

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.rtl.spendly.EditorRequest
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.data.LineItem
import com.rtl.spendly.ui.components.BackTopBar
import com.rtl.spendly.ui.components.Busy
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.ConfirmDialog
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.theme.Brand
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.ImagePrep
import com.rtl.spendly.util.PAYMENT_METHODS
import com.rtl.spendly.util.cleanAmount
import com.rtl.spendly.util.currencySymbol
import com.rtl.spendly.util.money
import com.rtl.spendly.util.prettyDate
import com.rtl.spendly.util.toMajor
import com.rtl.spendly.util.today
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneOffset

private const val DAY_MS = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditor(onClose: () -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val request = remember { app.editor ?: EditorRequest.Blank }
    val editing = (request as? EditorRequest.Edit)?.expense
    val scanUri = (request as? EditorRequest.Scan)?.uri

    var scanning by remember { mutableStateOf(scanUri != null) }
    var amount by remember { mutableStateOf(toMajor(editing?.amount)) }
    var merchant by remember { mutableStateOf(editing?.merchant.orEmpty()) }
    var date by remember { mutableStateOf(editing?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today()) }
    var categoryId by remember { mutableStateOf(editing?.categoryId) }
    var payment by remember { mutableStateOf(editing?.paymentMethod ?: "cash") }
    var note by remember { mutableStateOf(editing?.note.orEmpty()) }
    val items = remember { mutableStateListOf<LineItem>().apply { editing?.items?.let { addAll(it) } } }
    var fileId by remember { mutableStateOf<String?>(null) }
    var receiptUrl by remember { mutableStateOf(editing?.receiptUrl) }
    var confidence by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    val notes = remember { mutableStateListOf<String>() }
    var filled by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showItems by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var viewImage by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun close() { app.editor = null; onClose() }
    fun low(k: String) = confidence[k]?.let { it < 0.75 } ?: false

    LaunchedEffect(scanUri) {
        val uri = scanUri ?: return@LaunchedEffect
        try {
            val jpeg = ImagePrep.receiptJpeg(context, uri)
            val r = app.api.uploadReceipt(jpeg)
            fileId = r.fileId
            receiptUrl = r.receiptUrl
            notes.addAll(r.warnings)
            r.message?.let { notes.add(it) }
            r.draft?.let { d ->
                amount = d.amount?.let { a -> if (a == Math.floor(a)) a.toLong().toString() else "%.2f".format(java.util.Locale.US, a) } ?: ""
                merchant = d.merchant
                d.date?.let { s -> runCatching { LocalDate.parse(s) }.getOrNull() }?.let { date = it }
                categoryId = d.categoryId
                payment = d.paymentMethod
                items.clear(); items.addAll(d.items)
                confidence = d.confidence
                filled = true
            }
        } catch (e: ApiException) {
            error = e.message
        } catch (e: Exception) {
            error = "This file couldn't be read. Try a clearer photo, a screenshot or a PDF."
        } finally {
            scanning = false
        }
    }

    fun save() {
        if ((amount.toDoubleOrNull() ?: 0.0) <= 0) { error = "Enter an amount greater than zero."; return }
        busy = true; error = null
        scope.launch {
            try {
                val body = JSONObject()
                    .put("amount", amount).put("date", date.toString()).put("merchant", merchant.trim()).put("note", note.trim())
                    .put("categoryId", categoryId ?: JSONObject.NULL).put("paymentMethod", payment)
                    .put("fileId", fileId ?: JSONObject.NULL)
                    .put("items", JSONArray().apply { items.forEach { put(JSONObject().put("name", it.name).put("qty", it.qty).put("amount", it.amount / 100.0)) } })
                app.api.saveExpense(editing?.id, body)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                app.toast(if (editing != null) "Expense updated" else "Expense added")
                app.refresh()
                close()
            } catch (e: ApiException) {
                error = e.message
            } finally { busy = false }
        }
    }

    Scaffold(
        topBar = {
            BackTopBar(
                title = when { editing != null -> "Edit expense"; scanning -> "Reading receipt"; filled -> "Check the details"; else -> "Add expense" },
                onBack = ::close,
                actions = { if (editing != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, "Delete expense") } },
            )
        },
        bottomBar = {
            if (!scanning) Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Button(onClick = ::save, enabled = !busy, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
                        if (busy) { Busy(); Spacer(Modifier.width(10.dp)) }
                        Text(if (editing != null) "Save changes" else "Save expense")
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        AnimatedContent(scanning, Modifier.padding(pad), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "scan") { isScanning ->
            if (isScanning) ScanningState(scanUri) else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                val preview: Any? = scanUri ?: receiptUrl
                if (preview != null) {
                    Box(
                        Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable { viewImage = true },
                    ) {
                        AsyncImage(preview, "Receipt", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Text(
                            "Tap to view", style = MaterialTheme.typography.labelMedium, color = Color.White,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (filled) Banner(Icons.Outlined.AutoAwesome, "We've filled this in from your receipt. Fields with an amber outline need a quick check.", extra.goodSoft, extra.good)
                notes.forEach { Banner(Icons.Outlined.WarningAmber, it, extra.warnSoft, extra.warn) }
                error?.let { Banner(Icons.Outlined.WarningAmber, it, extra.badSoft, extra.bad) }

                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    amount, { amount = cleanAmount(it) }, label = { Text("Amount (${app.currency})") },
                    prefix = { Text(currencySymbol(app.currency) + " ", style = MaterialTheme.typography.headlineMedium, color = extra.ink3) },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    placeholder = { Text("0", style = MaterialTheme.typography.headlineMedium) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors(low("total")),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    merchant, { merchant = it.take(80) }, label = { Text("Shop or payee") }, placeholder = { Text("e.g. Imtiaz") },
                    singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors(low("merchant")),
                )
                Spacer(Modifier.height(12.dp))
                val dateTap = remember { MutableInteractionSource() }
                LaunchedEffect(dateTap) { dateTap.interactions.collect { if (it is PressInteraction.Release) pickDate = true } }
                OutlinedTextField(
                    prettyDate(date.toString(), full = date != today() && date != today().minusDays(1)), {}, readOnly = true, label = { Text("Date") },
                    trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) }, interactionSource = dateTap,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = fieldColors(low("date")),
                )

                Spacer(Modifier.height(20.dp))
                Text("Category", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                Box(
                    if (low("category")) Modifier.border(2.dp, Brand.Sun.copy(alpha = 0.6f), RoundedCornerShape(18.dp)).padding(6.dp) else Modifier,
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        app.activeCategories.forEach { c ->
                            val on = categoryId == c.id
                            FilterChip(
                                selected = on, onClick = { categoryId = if (on) null else c.id },
                                label = { Text(c.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = { CategoryBadge(c.icon, c.color, 24.dp) },
                                shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = 40.dp),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text("Paid with", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PAYMENT_METHODS.forEach { (k, label) ->
                        FilterChip(
                            selected = payment == k, onClick = { payment = k }, label = { Text(label) }, shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    note, { note = it.take(300) }, label = { Text("Note (optional)") }, placeholder = { Text("Anything to remember") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )

                if (items.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Surface(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column {
                            Row(Modifier.fillMaxWidth().clickable { showItems = !showItems }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${items.size} item${if (items.size == 1) "" else "s"} on this receipt", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Icon(if (showItems) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                            }
                            AnimatedVisibility(showItems) {
                                Column {
                                    items.forEach { i ->
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                            Text((if (i.qty > 1) "${i.qty.let { q -> if (q == Math.floor(q)) q.toLong().toString() else q.toString() }} × " else "") + i.name, style = MaterialTheme.typography.bodyMedium, color = extra.ink2, modifier = Modifier.weight(1f))
                                            Text(money(i.amount, app.currency), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (pickDate) {
        val todayUtc = today().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.toEpochDay() * DAY_MS,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
                override fun isSelectableYear(year: Int) = year <= today().year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / DAY_MS) }; pickDate = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    if (viewImage) ImageViewer(scanUri ?: receiptUrl) { viewImage = false }

    if (confirmDelete && editing != null) {
        ConfirmDialog("Delete this expense?", "It will be removed from your spending and charts.", "Delete", danger = true, onConfirm = {
            scope.launch {
                try { app.api.deleteExpense(editing.id); app.toast("Expense deleted"); app.refresh(); close() } catch (e: ApiException) { error = e.message }
            }
        }, onDismiss = { confirmDelete = false })
    }
}

@Composable
private fun fieldColors(warn: Boolean) = if (warn) OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = Brand.Sun, focusedBorderColor = Brand.Sun, unfocusedContainerColor = extra.warnSoft.copy(alpha = 0.35f),
) else OutlinedTextFieldDefaults.colors()

@Composable
private fun Banner(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, bg: Color, fg: Color) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(bg).padding(12.dp)) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ScanningState(uri: Uri?) {
    val t = rememberInfiniteTransition(label = "scan")
    val y by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "line")
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(180.dp, 230.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            if (uri != null) AsyncImage(uri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.85f })
            Box(
                Modifier.fillMaxWidth().height(4.dp).offset(y = (226 * y).dp)
                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, Brand.B400, Color.Transparent))),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text("Reading your receipt…", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text("This usually takes a few seconds.", style = MaterialTheme.typography.bodyMedium, color = extra.ink3)
    }
}

@Composable
private fun ImageViewer(model: Any?, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val state = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        offset = if (scale > 1f) offset + pan else androidx.compose.ui.geometry.Offset.Zero
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model, "Receipt", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().transformable(state).graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
            )
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).navigationBarsPadding()) {
                Icon(Icons.Outlined.Close, "Close", tint = Color.White)
            }
        }
    }
}

