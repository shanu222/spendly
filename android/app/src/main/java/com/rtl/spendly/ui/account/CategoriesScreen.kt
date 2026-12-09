package com.rtl.spendly.ui.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.ui.components.BackTopBar
import com.rtl.spendly.ui.components.Busy
import com.rtl.spendly.ui.components.CATEGORY_COLORS
import com.rtl.spendly.ui.components.CategoryBadge
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.PICKABLE_ICONS
import com.rtl.spendly.ui.components.categoryIcon
import com.rtl.spendly.ui.components.hex
import com.rtl.spendly.ui.theme.extra
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { BackTopBar("Categories", onBack) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text("New category") }, shape = RoundedCornerShape(18.dp)) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("Hidden categories keep their history but don't appear when you add expenses.", style = MaterialTheme.typography.bodySmall, color = extra.ink3, modifier = Modifier.padding(4.dp)) }
            items(app.categories, key = { it.id }) { c ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.alpha(if (c.archived) 0.45f else 1f)) { CategoryBadge(c.icon, c.color, 40.dp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, color = if (c.archived) extra.ink3 else MaterialTheme.colorScheme.onSurface)
                            if (c.archived) Text("Hidden", style = MaterialTheme.typography.labelSmall, color = extra.ink3)
                        }
                        Switch(checked = !c.archived, onCheckedChange = { show ->
                            scope.launch {
                                try { app.api.setCategoryArchived(c.id, !show); app.loadCategories(); app.refresh() } catch (e: ApiException) { app.toast(e.message ?: "Couldn't update the category.") }
                            }
                        })
                    }
                }
            }
        }
    }
    if (adding) NewCategorySheet { adding = false }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewCategorySheet(onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("circle") }
    var color by remember { mutableStateOf(CATEGORY_COLORS.first()) }
    var busy by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(icon, color, 48.dp)
                Spacer(Modifier.width(14.dp))
                Text(name.ifBlank { "New category" }, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, placeholder = { Text("e.g. Pets") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(16.dp))
            Text("Icon", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PICKABLE_ICONS.forEach { k ->
                    val on = k == icon
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { icon = k },
                        contentAlignment = Alignment.Center,
                    ) { Icon(categoryIcon(k), k, tint = if (on) MaterialTheme.colorScheme.onPrimaryContainer else extra.ink2, modifier = Modifier.size(21.dp)) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Colour", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CATEGORY_COLORS.forEach { c ->
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(Color.hex(c))
                            .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { color = c },
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        try { app.api.addCategory(name.trim(), icon, color); app.loadCategories(); app.toast("Category added"); sheet.hide(); onDone() }
                        catch (e: ApiException) { app.toast(e.message ?: "Couldn't add the category.") } finally { busy = false }
                    }
                },
                enabled = !busy && name.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            ) {
                if (busy) { Busy(); Spacer(Modifier.width(10.dp)) }
                Text("Add category")
            }
        }
    }
}
