package com.rtl.spendly.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtl.spendly.data.Expense
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.PAYMENT_METHODS
import com.rtl.spendly.util.prettyDate

@Composable
fun ExpenseRow(e: Expense, showDate: Boolean = true, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val cat = app.category(e.categoryId)
    val sub = buildList {
        add(cat?.name ?: "Uncategorised")
        if (showDate) add(prettyDate(e.date))
        if (e.source == "bill") add("Bill") else PAYMENT_METHODS.firstOrNull { it.first == e.paymentMethod }?.let { add(it.second) }
    }.joinToString(" · ")
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(cat?.icon ?: "circle-help", cat?.color, 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.merchant ?: e.note ?: cat?.name ?: "Expense", style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                if (e.receiptUrl != null) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.ReceiptLong, "Has receipt", tint = extra.ink3, modifier = Modifier.size(14.dp))
                }
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        Amount(e.amount, style = MaterialTheme.typography.titleSmall, weight = FontWeight.SemiBold)
    }
}
