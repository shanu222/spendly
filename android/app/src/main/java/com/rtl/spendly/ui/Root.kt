package com.rtl.spendly.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rtl.spendly.EditorRequest
import com.rtl.spendly.Phase
import com.rtl.spendly.R
import com.rtl.spendly.ui.account.AccountScreen
import com.rtl.spendly.ui.account.CategoriesScreen
import com.rtl.spendly.ui.auth.AuthFlow
import com.rtl.spendly.ui.components.LocalApp
import com.rtl.spendly.ui.expense.ExpenseEditor
import com.rtl.spendly.ui.home.HomeScreen
import com.rtl.spendly.ui.insights.AskScreen
import com.rtl.spendly.ui.insights.InsightsScreen
import com.rtl.spendly.ui.onboarding.OnboardingScreen
import com.rtl.spendly.ui.plan.PlanScreen
import com.rtl.spendly.ui.spending.SpendingScreen
import com.rtl.spendly.ui.theme.Brand
import com.rtl.spendly.ui.theme.extra
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun Root(locked: Boolean, onUnlock: () -> Unit) {
    val app = LocalApp.current
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { app.messages.collect { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(it) } }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(app.phase, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "phase") { phase ->
            when (phase) {
                Phase.Starting -> Box(Modifier.fillMaxSize())
                Phase.Offline -> OfflineScreen { app.boot() }
                Phase.SignedOut -> AuthFlow()
                Phase.Onboarding -> OnboardingScreen()
                Phase.Ready -> MainFlow()
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (app.phase == Phase.Ready) 84.dp else 12.dp))
        if (locked && app.phase != Phase.SignedOut) LockScreen(onUnlock)
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    com.rtl.spendly.ui.components.LightStatusBarIcons()
    Surface(Modifier.fillMaxSize().clickable(enabled = false) {}, color = Brand.B900) {
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(120.dp))
            Text("Spendly is locked", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text("Unlock to see your spending.", color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Button(onClick = onUnlock) {
                Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Unlock")
            }
        }
    }
}

@Composable
private fun OfflineScreen(onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("You're offline", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Spendly needs an internet connection to load your account.", color = extra.ink3, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRetry) { Text("Try again") }
    }
}

private data class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val TABS = listOf(
    Tab("Home", Icons.Outlined.Home, Icons.Filled.Home),
    Tab("Spending", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    Tab("Plan", Icons.Outlined.Savings, Icons.Filled.Savings),
    Tab("Insights", Icons.Outlined.Insights, Icons.Filled.Insights),
    Tab("You", Icons.Outlined.Person, Icons.Filled.Person),
)

@Composable
private fun MainFlow() {
    val nav = rememberNavController()
    val app = LocalApp.current
    if (com.rtl.spendly.BuildConfig.DEMO) LaunchedEffect(Unit) {
        when (app.demoScreen) {
            "editor" -> runCatching { app.api.expenses(com.rtl.spendly.util.thisMonth()).first() }.getOrNull()?.let { app.editor = EditorRequest.Edit(it); nav.navigate("editor") }
            "ask" -> nav.navigate("ask")
            "categories" -> nav.navigate("categories")
        }
    }
    NavHost(nav, startDestination = "tabs") {
        composable("tabs") {
            Tabs(
                openEditor = { app.editor = it; nav.navigate("editor") },
                openAsk = { nav.navigate("ask") },
                openCategories = { nav.navigate("categories") },
            )
        }
        composable("editor") { ExpenseEditor(onClose = { nav.popBackStack() }) }
        composable("ask") { AskScreen(onBack = { nav.popBackStack() }) }
        composable("categories") { CategoriesScreen(onBack = { nav.popBackStack() }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(openEditor: (EditorRequest) -> Unit, openAsk: () -> Unit, openCategories: () -> Unit) {
    val app = LocalApp.current
    var tab by rememberSaveable { mutableIntStateOf(app.startTab) }
    var adding by remember { mutableStateOf(app.demoScreen == "add") }
    val showFab = tab == 0 || tab == 1

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                TABS.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(if (tab == i) t.selectedIcon else t.icon, t.label) },
                        label = { Text(t.label, style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer),
                    )
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = { adding = true },
                    icon = { Icon(Icons.Outlined.Add, null) },
                    text = { Text("Add expense") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                )
            }
        },
    ) { pad ->
        Box(Modifier.padding(bottom = pad.calculateBottomPadding())) {
            when (tab) {
                0 -> HomeScreen(onAdd = { adding = true }, openEditor = openEditor, goTo = { tab = it })
                1 -> SpendingScreen(openEditor = openEditor)
                2 -> PlanScreen()
                3 -> InsightsScreen(openAsk = openAsk)
                else -> AccountScreen(openCategories = openCategories)
            }
            // Keeps scrolled content from running under the status bar icons.
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f)))
        }
    }

    if (adding) AddSheet(onDismiss = { adding = false }, onPick = { adding = false; openEditor(it) })
}

/** The "Add expense" sheet: camera, gallery, a file (PDF or screenshot), or typing it in. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(onDismiss: () -> Unit, onPick: (EditorRequest) -> Unit) {
    val context = LocalContext.current
    val app = LocalApp.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    fun done(req: EditorRequest) { scope.launch { state.hide() }.invokeOnCompletion { onPick(req) } }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) photoUri?.let { done(EditorRequest.Scan(it)) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { done(EditorRequest.Scan(it)) } }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { done(EditorRequest.Scan(it)) } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Add expense", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                if (app.aiEnabled) "Snap a receipt or a payment screenshot and Spendly fills in the details." else "Add a receipt photo or type the details in.",
                style = MaterialTheme.typography.bodyMedium, color = extra.ink3,
            )
            Spacer(Modifier.height(18.dp))
            Surface(shape = RoundedCornerShape(22.dp), color = Brand.B900) {
                Column(Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigOption(Icons.Outlined.CameraAlt, "Take photo", Modifier.weight(1f), dark = true) {
                            val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                            val f = File(dir, "receipt-${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
                            photoUri = uri
                            runCatching { camera.launch(uri) }.onFailure { app.toast("No camera app was found on this phone.") }
                        }
                        BigOption(Icons.Outlined.PhotoLibrary, "From gallery", Modifier.weight(1f), dark = true) {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ListOption(Icons.Outlined.Description, "Upload a file", "PDF bill or a saved screenshot") { files.launch(arrayOf("image/*", "application/pdf")) }
            ListOption(Icons.Outlined.Keyboard, "Type it in", "For cash spending without a receipt") { done(EditorRequest.Blank) }
        }
    }
}

@Composable
private fun BigOption(icon: ImageVector, label: String, modifier: Modifier, dark: Boolean, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(if (dark) Color.White.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick).padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brand.B400.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Brand.B400)
        }
        Spacer(Modifier.height(10.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = Color.White)
    }
}

@Composable
private fun ListOption(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = extra.ink2)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.ink3)
        }
    }
}
