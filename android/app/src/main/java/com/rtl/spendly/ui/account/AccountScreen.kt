package com.rtl.spendly.ui.account

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtl.spendly.BuildConfig
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.ui.components.Busy
import com.rtl.spendly.ui.components.ConfirmDialog
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.components.moneyText
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.CURRENCIES
import com.rtl.spendly.util.cleanAmount
import com.rtl.spendly.util.currencySymbol
import com.rtl.spendly.util.exportCsv
import com.rtl.spendly.util.toMajor
import com.rtl.spendly.work.BillReminders
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun AccountScreen(openCategories: () -> Unit) {
    val app = LocalApp.current
    val user = app.user ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var confirmOut by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var lock by remember { mutableStateOf(app.session.appLock) }
    var reminders by remember { mutableStateOf(app.session.billReminders) }
    var resetSent by remember { mutableStateOf(false) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { reminders = true; app.session.billReminders = true; BillReminders.schedule(context) }
        else app.toast("Allow notifications for Spendly in your phone's settings to get reminders.")
    }
    val canLock = remember {
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp)) {
        Text("You", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp, top = 0.dp, bottom = 14.dp))

        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), onClick = { editing = true }) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Text(user.name.trim().take(1).uppercase().ifEmpty { "S" }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = extra.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${user.currency} · " + (if (user.monthlyIncome > 0) "Income ${moneyText(user.monthlyIncome)}/month" else "Add your monthly income"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Edit profile", tint = extra.ink3)
            }
        }

        Group("Money") {
            Item(Icons.Outlined.Payments, "Profile, currency and income", "Used to work out what's safe to spend") { editing = true }
            Item(Icons.Outlined.Category, "Categories", "Add your own or hide ones you don't use", onClick = openCategories)
            Item(Icons.Outlined.FileDownload, "Export all expenses", "CSV file for Excel or Google Sheets") { scope.launch { exportCsv(context, app) } }
        }

        Group("Privacy and alerts") {
            Toggle(Icons.Outlined.NotificationsActive, "Bill reminders", "A heads-up the day before a bill is due", reminders) { on ->
                if (!on) { reminders = false; app.session.billReminders = false; BillReminders.cancel(context) }
                else if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else { reminders = true; app.session.billReminders = true; BillReminders.schedule(context) }
            }
            if (canLock) Toggle(Icons.Outlined.Fingerprint, "App lock", "Ask for your fingerprint, face or screen lock", lock) { on -> lock = on; app.session.appLock = on }
            Toggle(Icons.Outlined.VisibilityOff, "Hide amounts", "Show •••• instead of figures on screen", app.hideAmounts) { app.toggleHideAmounts() }
        }

        Group("Sign-in") {
            if (user.isGoogle) {
                Item(Icons.Outlined.Key, "Signed in with Google", "Manage your password in your Google account", onClick = null)
            } else {
                Item(Icons.Outlined.Key, if (resetSent) "Reset link sent" else "Change password", if (resetSent) "Check your inbox for ${user.email}" else "We'll email you a secure link") {
                    if (!resetSent) scope.launch {
                        try { app.resetPassword(user.email); resetSent = true; app.toast("Reset link sent to your email") } catch (e: ApiException) { app.toast(e.message ?: "Couldn't send the email.") }
                    }
                }
            }
            Item(Icons.AutoMirrored.Outlined.Logout, "Sign out", null) { confirmOut = true }
        }

        Group("About") {
            Item(Icons.Outlined.Policy, "Privacy policy", null) { open(context, "${BuildConfig.WEB_URL}/privacy") }
            if (com.rtl.spendly.ads.Ads.privacyOptionsRequired) Item(Icons.Outlined.Policy, "Ad privacy choices", "Change how ads use your data") {
                (context as? android.app.Activity)?.let { com.rtl.spendly.ads.Ads.showPrivacyOptions(it) }
            }
            Item(Icons.Outlined.Info, "Spendly ${BuildConfig.VERSION_NAME}", "By Resilience Technologies Labs", onClick = null)
            Item(Icons.Outlined.DeleteForever, "Delete account", "Removes your account, expenses and receipts", danger = true) { confirmDelete = true }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (editing) ProfileSheet { editing = false }
    if (confirmOut) ConfirmDialog("Sign out?", "You can sign back in any time with ${user.email}.", "Sign out", onConfirm = { app.signOut() }, onDismiss = { confirmOut = false })
    if (confirmDelete) ConfirmDialog(
        "Delete your account?", "This permanently deletes your account and all your data, including receipts. It can't be undone.", "Delete everything", danger = true,
        onConfirm = { scope.launch { try { app.deleteAccount() } catch (e: ApiException) { app.toast(e.message ?: "Couldn't delete your account. Please try again.") } } },
        onDismiss = { confirmDelete = false },
    )
}

private fun open(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = extra.ink3, modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 8.dp))
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column { content() }
    }
}

@Composable
private fun Item(icon: ImageVector, title: String, sub: String?, danger: Boolean = false, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (danger) MaterialTheme.colorScheme.error else extra.ink2, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.ink3)
        }
        if (onClick != null && !danger) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = extra.ink3)
    }
}

@Composable
private fun Toggle(icon: ImageVector, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = extra.ink2, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.ink3)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSheet(onDone: () -> Unit) {
    val app = LocalApp.current
    val user = app.user ?: return
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(user.name) }
    var currency by remember { mutableStateOf(user.currency) }
    var income by remember { mutableStateOf(toMajor(user.monthlyIncome)) }
    var busy by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp)) {
            Text("Profile", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(name, { name = it.take(80) }, label = { Text("Name") }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(user.email, {}, label = { Text("Email") }, enabled = false, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(income, { income = cleanAmount(it) }, label = { Text("Monthly income (after tax)") }, prefix = { Text(currencySymbol(currency) + " ") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(14.dp))
            Text("Currency", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CURRENCIES.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (code, _) ->
                            val on = code == currency
                            Surface(
                                onClick = { currency = code }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f),
                                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (on) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            ) { Text(code, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(vertical = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                        }
                    }
                }
            }
            if (currency != user.currency) Text(
                "Existing amounts keep their numbers; only the currency label changes.", style = MaterialTheme.typography.bodySmall, color = extra.warn, modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            app.updateProfile(JSONObject().put("name", name.trim()).put("currency", currency).put("monthlyIncome", income.ifBlank { "0" }))
                            app.toast("Profile saved"); sheet.hide(); onDone()
                        } catch (e: ApiException) { app.toast(e.message ?: "Couldn't save your profile.") } finally { busy = false }
                    }
                },
                enabled = !busy && name.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            ) {
                if (busy) { Busy(); Spacer(Modifier.width(10.dp)) }
                Text("Save profile")
            }
        }
    }
}

