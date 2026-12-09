package com.rtl.spendly.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.rtl.spendly.AuthOutcome
import com.rtl.spendly.R
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.ui.components.Busy
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.theme.Brand
import com.rtl.spendly.ui.theme.extra
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class View { Welcome, SignIn, SignUp, Verify, Reset, ResetSent }

@Composable
fun AuthFlow() {
    val app = LocalApp.current
    var view by rememberSaveable { mutableStateOf(if (app.pendingEmail != null) View.Verify else if (app.demoScreen == "signin") View.SignIn else View.Welcome) }
    var email by rememberSaveable { mutableStateOf(app.pendingEmail ?: "") }
    var busy by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun go(v: View) { error = null; note = null; view = v }
    fun run(kind: String, block: suspend () -> Unit) {
        if (busy.isNotEmpty()) return
        busy = kind; error = null; note = null
        scope.launch {
            try { block() } catch (e: CancellationException) { throw e } catch (e: ApiException) { error = e.message } catch (e: Exception) { error = "Something went wrong. Please try again." }
            finally { busy = "" }
        }
    }
    val google: () -> Unit = { run("google") { app.signInWithGoogle(context) } }

    BackHandler(enabled = view != View.Welcome) {
        if (view == View.Verify) app.cancelPending()
        go(if (view == View.Reset || view == View.ResetSent) View.SignIn else View.Welcome)
    }

    AnimatedContent(
        view,
        transitionSpec = {
            if (targetState.ordinal > initialState.ordinal) (slideInHorizontally { it / 6 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 } + fadeOut())
            else (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith (slideOutHorizontally { it / 6 } + fadeOut())
        },
        label = "auth",
    ) { v ->
        when (v) {
            View.Welcome -> Welcome(onCreate = { go(View.SignUp) }, onSignIn = { go(View.SignIn) }, onGoogle = google, busy = busy == "google", error = error)
            View.SignIn, View.SignUp -> CredentialsForm(
                signup = v == View.SignUp, email = email, onEmail = { email = it }, busy = busy, error = error,
                onBack = { go(View.Welcome) }, onGoogle = google,
                onSwitch = { go(if (v == View.SignUp) View.SignIn else View.SignUp) },
                onForgot = { go(View.Reset) },
                onSubmit = { name, password ->
                    run("email") {
                        val out = if (v == View.SignUp) app.signUp(name, email, password) else app.signIn(email, password)
                        if (out == AuthOutcome.NeedsVerification) { email = app.pendingEmail ?: email; view = View.Verify }
                    }
                },
            )
            View.Verify -> Verify(
                email = app.pendingEmail ?: email, busy = busy, error = error, note = note,
                onCheck = { run("check") { app.checkVerified() } },
                onSilentCheck = { if (busy.isEmpty()) scope.launch { runCatching { app.checkVerified(silent = true) } } },
                onResend = { run("resend") { app.resendConfirmation(); note = "We've sent a new link. It can take a minute to arrive." } },
                onOther = { app.cancelPending(); go(View.SignIn) },
            )
            View.Reset, View.ResetSent -> Reset(
                sent = v == View.ResetSent, email = email, onEmail = { email = it }, busy = busy.isNotEmpty(), error = error,
                onBack = { go(View.SignIn) },
                onSend = { run("reset") { app.resetPassword(email); view = View.ResetSent } },
            )
        }
    }
}

@Composable
private fun Welcome(onCreate: () -> Unit, onSignIn: () -> Unit, onGoogle: () -> Unit, busy: Boolean, error: String?) {
    com.rtl.spendly.ui.components.LightStatusBarIcons()
    Column(Modifier.fillMaxSize().background(Brand.B900)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brand.B800, size.width * 0.55f, Offset(size.width * 1.02f, size.height * 0.08f))
                drawCircle(Brand.B800.copy(alpha = 0.55f), size.width * 0.45f, Offset(-size.width * 0.1f, size.height * 0.95f))
            }
            Column(Modifier.statusBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp).fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(84.dp).padding(0.dp))
                Spacer(Modifier.height(8.dp))
                Text("Know where your\nmoney goes.", style = MaterialTheme.typography.displaySmall, color = Color.White)
                Spacer(Modifier.height(14.dp))
                Text("Scan receipts, set budgets and see what's safe to spend each day.", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.75f))
                Spacer(Modifier.height(28.dp))
                Feature(Icons.Outlined.DocumentScanner, "Receipts and payment screenshots read for you")
                Feature(Icons.Outlined.PieChart, "Clear charts by category, day and month")
                Feature(Icons.Outlined.Savings, "Budgets, bills and savings goals in one place")
            }
        }
        Surface(shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp)) {
                GoogleButton(onGoogle, busy)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Text("Create an account with email") }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) {
                    Text(buildAnnotatedString { append("Already have an account? "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Sign in") } })
                }
                error?.let { ErrorNote(it) }
            }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Brand.B400, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
    }
}

@Composable
private fun GoogleButton(onClick: () -> Unit, busy: Boolean) {
    OutlinedButton(onClick = onClick, enabled = !busy, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
        if (busy) Busy(color = MaterialTheme.colorScheme.primary) else Image(painterResource(R.drawable.ic_google), null, Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text("Continue with Google", color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ErrorNote(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodyMedium, color = extra.bad,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(extra.badSoft).padding(12.dp),
    )
}

@Composable
private fun InfoNote(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(extra.goodSoft).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.CheckCircle, null, tint = extra.good, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun AuthPage(onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).widthIn(max = 480.dp)) { content() }
    }
}

@Composable
private fun CredentialsForm(
    signup: Boolean, email: String, onEmail: (String) -> Unit, busy: String, error: String?,
    onBack: () -> Unit, onGoogle: () -> Unit, onSwitch: () -> Unit, onForgot: () -> Unit, onSubmit: (String, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val canSubmit = email.contains("@") && password.isNotEmpty() && (!signup || name.isNotBlank()) && busy.isEmpty()
    val submit = { focus.clearFocus(); if (canSubmit) onSubmit(name, password) }

    AuthPage(onBack) {
        Text(if (signup) "Create your account" else "Welcome back", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        Text(if (signup) "Free to start. No card needed." else "Sign in to see where your money went.", color = extra.ink3)
        Spacer(Modifier.height(24.dp))
        GoogleButton(onGoogle, busy == "google")
        Row(Modifier.padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            Text("  or with email  ", style = MaterialTheme.typography.labelMedium, color = extra.ink3)
            HorizontalDivider(Modifier.weight(1f))
        }
        if (signup) {
            OutlinedTextField(
                name, { name = it }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next), shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
        OutlinedTextField(
            email, { onEmail(it.trim()) }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next), shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            password, { password = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            supportingText = { if (signup) Text("At least 8 characters") },
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (show) "Hide password" else "Show password") } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }), shape = RoundedCornerShape(14.dp),
        )
        if (!signup) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { TextButton(onClick = onForgot) { Text("Forgot password?") } }
        }
        error?.let { ErrorNote(it) }
        Spacer(Modifier.height(18.dp))
        Button(onClick = { submit() }, enabled = canSubmit, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
            if (busy == "email") { Busy(); Spacer(Modifier.width(10.dp)) }
            Text(if (signup) "Create account" else "Sign in")
        }
        if (signup) Text("We'll email you a link to confirm your address.", style = MaterialTheme.typography.bodySmall, color = extra.ink3, modifier = Modifier.padding(top = 10.dp).fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onSwitch, modifier = Modifier.fillMaxWidth()) {
            Text(buildAnnotatedString {
                append(if (signup) "Already have an account? " else "New to Spendly? ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(if (signup) "Sign in" else "Create an account") }
            })
        }
    }
}

@Composable
private fun Verify(email: String, busy: String, error: String?, note: String?, onCheck: () -> Unit, onSilentCheck: () -> Unit, onResend: () -> Unit, onOther: () -> Unit) {
    // Coming back from the mail app: check straight away.
    LifecycleResumeEffect(Unit) {
        onSilentCheck()
        onPauseOrDispose { }
    }
    AuthPage(onOther) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(extra.goodSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.MarkEmailRead, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text("Check your email", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(10.dp))
        Text(buildAnnotatedString {
            append("We've sent a confirmation link to ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)) { append(email) }
            append(". Open it to activate your account, then come back here.")
        }, color = extra.ink2, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        Text("Can't find it? Check your Spam or Promotions folder.", style = MaterialTheme.typography.bodySmall, color = extra.ink3)
        error?.let { ErrorNote(it) }
        note?.let { InfoNote(it) }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onCheck, enabled = busy.isEmpty(), modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
            if (busy == "check") { Busy(); Spacer(Modifier.width(10.dp)) }
            Text("I've confirmed my email")
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onResend, enabled = busy.isEmpty()) { Text("Send the link again") }
            TextButton(onClick = onOther) { Text("Use another email", color = extra.ink3) }
        }
    }
}

@Composable
private fun Reset(sent: Boolean, email: String, onEmail: (String) -> Unit, busy: Boolean, error: String?, onBack: () -> Unit, onSend: () -> Unit) {
    AuthPage(onBack) {
        Text("Reset your password", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(10.dp))
        if (sent) {
            InfoNote("If an account exists for $email, you'll get an email with a link to choose a new password.")
            Spacer(Modifier.height(20.dp))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Back to sign in") }
        } else {
            Text("Enter the email you signed up with and we'll send you a reset link.", color = extra.ink3)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                email, { onEmail(it.trim()) }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (email.contains("@")) onSend() }), shape = RoundedCornerShape(14.dp),
            )
            error?.let { ErrorNote(it) }
            Spacer(Modifier.height(18.dp))
            Button(onClick = onSend, enabled = !busy && email.contains("@"), modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
                if (busy) { Busy(); Spacer(Modifier.width(10.dp)) }
                Text("Send reset link")
            }
        }
    }
}
