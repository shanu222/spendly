package com.rtl.spendly.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtl.spendly.AppState
import com.rtl.spendly.data.ApiException
import com.rtl.spendly.ui.theme.extra
import com.rtl.spendly.util.money
import com.rtl.spendly.util.monthLabel
import com.rtl.spendly.util.shiftMonth
import com.rtl.spendly.util.thisMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

val LocalApp = staticCompositionLocalOf<AppState> { error("AppState not provided") }

fun Color.Companion.hex(s: String): Color = runCatching { Color(android.graphics.Color.parseColor(s)) }.getOrDefault(Color(0xFF94A3B8))

/** Loads data for a screen and reloads it whenever the app's data changes. Keeps old data on screen while refreshing. */
class Loader<T>(private val scope: CoroutineScope, private val block: suspend () -> T) {
    var data by mutableStateOf<T?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var job: Job? = null

    fun load(pull: Boolean = false) {
        job?.cancel()
        job = scope.launch {
            if (pull) refreshing = true
            try {
                data = block()
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message
            } catch (e: Exception) {
                error = "Something went wrong. Please try again."
            } finally {
                refreshing = false
            }
        }
    }
}

@Composable
fun <T> rememberLoader(vararg keys: Any?, block: suspend AppState.() -> T): Loader<T> {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(block)
    val loader = remember(*keys) { Loader(scope) { app.latest() } }
    LaunchedEffect(loader, app.version) { loader.load() }
    return loader
}

/** Amount text that respects "Hide amounts". */
@Composable
fun Amount(
    minor: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    weight: FontWeight? = null,
    compact: Boolean = false,
    currency: String? = null,
) {
    val app = LocalApp.current
    val text = if (app.hideAmounts) "••••" else money(minor, currency ?: app.currency, compact)
    Text(text, modifier = modifier, style = style.copy(fontFeatureSettings = "tnum"), color = color, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun moneyText(minor: Long, compact: Boolean = false): String {
    val app = LocalApp.current
    return if (app.hideAmounts) "••••" else money(minor, app.currency, compact)
}

@Composable
fun CategoryBadge(icon: String?, color: String?, size: Dp = 40.dp) {
    val c = Color.hex(color ?: "#94A3B8")
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(c.copy(alpha = if (isSystemInDarkTheme()) 0.22f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(categoryIcon(icon), contentDescription = null, tint = c, modifier = Modifier.size(size * 0.5f))
    }
}

/** The app's card: a quiet surface with a hairline border. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.fillMaxWidth().clip(shape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = ButtonDefaults.TextButtonContentPadding) { Text(action) }
        }
    }
}

@Composable
fun ProgressLine(value: Long, max: Long, color: Color = MaterialTheme.colorScheme.primary, height: Dp = 8.dp, modifier: Modifier = Modifier) {
    val target = if (max > 0) (value.toFloat() / max).coerceIn(0f, 1f) else 0f
    val p by animateFloatAsState(target, tween(700), label = "progress")
    val over = max in 1 until value
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(extra.track)) {
        Box(Modifier.fillMaxWidth(p).height(height).clip(CircleShape).background(if (over) extra.bad else color))
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(extra.goodSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = extra.ink3, textAlign = TextAlign.Center)
        if (action != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Outlined.CloudOff, null, tint = extra.ink3, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = extra.ink2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
fun Skeleton(modifier: Modifier = Modifier, radius: Dp = 18.dp) {
    val t = rememberInfiniteTransition(label = "skeleton")
    val a by t.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "alpha")
    Box(modifier.graphicsLayer { alpha = a }.clip(RoundedCornerShape(radius)).background(MaterialTheme.colorScheme.surfaceContainerHighest))
}

@Composable
fun LoadingList(modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Skeleton(Modifier.fillMaxWidth(0.55f).height(28.dp), 10.dp)
        Skeleton(Modifier.fillMaxWidth().height(170.dp))
        Skeleton(Modifier.fillMaxWidth().height(96.dp))
        Skeleton(Modifier.fillMaxWidth().height(220.dp))
    }
}

@Composable
fun FullLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(strokeCap = StrokeCap.Round) }
}

@Composable
fun MonthSwitcher(month: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val atNow = month >= thisMonth()
    Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(shiftMonth(month, -1)) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Outlined.ChevronLeft, "Previous month") }
            Text(monthLabel(month), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(118.dp), textAlign = TextAlign.Center)
            IconButton(onClick = { onChange(shiftMonth(month, 1)) }, enabled = !atNow, modifier = Modifier.size(40.dp)) { Icon(Icons.Outlined.ChevronRight, "Next month") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}, scroll: TopAppBarScrollBehavior? = null) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
        actions = actions,
        scrollBehavior = scroll,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, danger: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun Pill(text: String, color: Color, background: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = color,
        modifier = modifier.clip(CircleShape).background(background).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun Busy(size: Dp = 18.dp, color: Color = MaterialTheme.colorScheme.onPrimary) {
    CircularProgressIndicator(modifier = Modifier.size(size), strokeWidth = 2.dp, color = color, strokeCap = StrokeCap.Round)
}

/** Light status-bar icons while a dark screen is showing. */
@Composable
fun LightStatusBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    androidx.compose.runtime.DisposableEffect(Unit) {
        val window = (view.context as? android.app.Activity)?.window
        val ctl = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val before = ctl?.isAppearanceLightStatusBars
        ctl?.isAppearanceLightStatusBars = false
        onDispose { if (before != null) ctl.isAppearanceLightStatusBars = before }
    }
}
