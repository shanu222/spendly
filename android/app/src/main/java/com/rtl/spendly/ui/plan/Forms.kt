package com.rtl.spendly.ui.plan

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rtl.spendly.util.prettyDate
import com.rtl.spendly.util.today
import java.time.LocalDate
import java.time.ZoneOffset

/** A read-only field that opens a date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: LocalDate?, onChange: (LocalDate?) -> Unit, modifier: Modifier = Modifier, futureOnly: Boolean = false, placeholder: String = "Choose a date", clearable: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    val tap = remember { MutableInteractionSource() }
    LaunchedEffect(tap) { tap.interactions.collect { if (it is PressInteraction.Release) open = true } }
    OutlinedTextField(
        value?.let { prettyDate(it.toString(), full = true) } ?: "", {}, readOnly = true, label = { Text(label) }, placeholder = { Text(placeholder) },
        trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) }, interactionSource = tap, modifier = modifier, shape = RoundedCornerShape(16.dp),
    )
    if (open) {
        val todayUtc = today().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = value?.let { it.toEpochDay() * 86_400_000L },
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = !futureOnly || utcTimeMillis >= todayUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { onChange(state.selectedDateMillis?.let { LocalDate.ofEpochDay(it / 86_400_000L) }); open = false }) { Text("OK") } },
            dismissButton = {
                if (clearable && value != null) TextButton(onClick = { onChange(null); open = false }) { Text("Clear") }
                else TextButton(onClick = { open = false }) { Text("Cancel") }
            },
        ) { DatePicker(state) }
    }
}

