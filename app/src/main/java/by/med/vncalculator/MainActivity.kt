package by.med.vncalculator

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.launch

private const val APP_CHANNEL_URL = DEFAULT_APP_TELEGRAM_URL
private const val APP_VERSION_NAME = "1.5"

private data class AppChangelogEntry(
    val version: String,
    val subtitle: String,
    val changes: List<String>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        VnCalculatorEngine.initDirectories(this)
        setContent {
            VnAppTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    VnMainScreen()
                }
            }
        }
    }
}

@Composable
fun VnAppTheme(content: @Composable () -> Unit) {
    val activity = LocalContext.current as? ComponentActivity
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (AppSettings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    DisposableEffect(activity, useDarkTheme) {
        if (activity != null) {
            val style = if (useDarkTheme) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        }
        onDispose {}
    }

    val accent = AppSettings.accentColor
    val softDarkScheme = darkColorScheme(
        primary = accent.darkPrimary,
        onPrimary = accent.darkOnPrimary,
        primaryContainer = accent.darkPrimaryContainer,
        onPrimaryContainer = accent.darkOnPrimaryContainer,
        secondaryContainer = accent.darkSecondaryContainer,
        onSecondaryContainer = accent.darkOnSecondaryContainer,
        background = Color(0xFF1A1D21),
        surface = Color(0xFF1A1D21),
        surfaceContainerLowest = Color(0xFF171A1E),
        surfaceContainerLow = Color(0xFF202429),
        surfaceContainer = Color(0xFF24282E),
        surfaceContainerHigh = Color(0xFF2A2F36),
        surfaceContainerHighest = Color(0xFF31373F)
    )
    val customLightScheme = lightColorScheme(
        primary = accent.lightPrimary,
        onPrimary = accent.lightOnPrimary,
        primaryContainer = accent.lightPrimaryContainer,
        onPrimaryContainer = accent.lightOnPrimaryContainer,
        secondaryContainer = accent.lightSecondaryContainer,
        onSecondaryContainer = accent.lightOnSecondaryContainer
    )

    val dynamicColor = AppSettings.dynamicColor
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDarkTheme) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        }
        useDarkTheme -> softDarkScheme
        else -> customLightScheme
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VnMainScreen() {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val enabledTabs = AppSettings.enabledTabs.toList()
    var selectedTab by remember { mutableIntStateOf(AppSettings.startTabIndex.coerceIn(0, 3)) }
    var abxSubMode by remember { mutableStateOf(AbxSubMode.NOSOLOGIES) }
    var abxModeMenuExpanded by remember { mutableStateOf(false) }
    var isMultiPeriodMode by remember { mutableStateOf(false) }
    var active1657Ref by remember { mutableStateOf<Order1657Reference?>(null) }
    var search1657Query by remember { mutableStateOf("") }
    var search1201Query by remember { mutableStateOf("") }
    var searchAbxQuery by remember { mutableStateOf("") }
    var expanded1201Key by remember { mutableStateOf<String?>(null) }
    var count1657 by remember { mutableIntStateOf(VnCalculatorEngine.order1657Directory.size) }
    var count1201 by remember { mutableIntStateOf(VnCalculatorEngine.order1201Directory.size) }
    var showAboutPage by remember { mutableStateOf(false) }

    LaunchedEffect(enabledTabs) {
        if (enabledTabs.isNotEmpty() && selectedTab !in enabledTabs) {
            selectedTab = enabledTabs.first()
            abxModeMenuExpanded = false
        }
    }

    val defaultTab = enabledTabs.firstOrNull() ?: 0

    val handleSmartBack: () -> Unit = {
        when {
            showAboutPage -> showAboutPage = false
            abxModeMenuExpanded -> abxModeMenuExpanded = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            selectedTab == 2 && expanded1201Key != null -> expanded1201Key = null
            selectedTab == 1 && search1657Query.isNotBlank() -> search1657Query = ""
            selectedTab == 2 && search1201Query.isNotBlank() -> search1201Query = ""
            selectedTab == 3 && searchAbxQuery.isNotBlank() -> searchAbxQuery = ""
            selectedTab != defaultTab -> selectedTab = defaultTab
            else -> (context as? ComponentActivity)?.finish()
        }
    }

    BackHandler(enabled = showAboutPage || abxModeMenuExpanded || drawerState.isOpen || (AppSettings.smartBackNavigation && selectedTab != defaultTab)) {
        handleSmartBack()
    }

    if (showAboutPage) {
        AboutAndAuthorPage(
            count1657 = count1657,
            count1201 = count1201,
            onBack = { showAboutPage = false }
        )
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.fillMaxSize(), drawerShape = RoundedCornerShape(0.dp)) {
                SettingsDrawerContent(
                    onClose = { scope.launch { drawerState.close() } },
                    onOpenAboutPage = {
                        scope.launch { drawerState.close() }
                        showAboutPage = true
                    }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Настройки")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = when (selectedTab) {
                                    0 -> "Калькумед"
                                    1 -> "Сроки ВН"
                                    2 -> "Динамическое наблюдение"
                                    else -> "Антибиотики и ПАП"
                                },
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            if (selectedTab == 1 || selectedTab == 2) {
                                Text(
                                    text = if (selectedTab == 1) "Приказ МЗ РБ № 1657 • суммарно • $count1657" else "Приказ МЗ РБ № 1201 от 12.09.2022 • $count1201",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            } else if (selectedTab == 3) {
                                val abxVer = VnCalculatorEngine.antibioticsDb?.version.orEmpty()
                                val verPart = if (abxVer.isNotBlank()) " • v$abxVer" else ""
                                Text(
                                    text = "${abxSubMode.title}$verPart",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        if (selectedTab == 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { isMultiPeriodMode = !isMultiPeriodMode }.padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text("Несколько\nпериодов", style = MaterialTheme.typography.labelSmall.copy(lineHeight = 12.sp), fontWeight = FontWeight.Medium, textAlign = TextAlign.End, maxLines = 2)
                                Spacer(Modifier.width(6.dp))
                                Switch(checked = isMultiPeriodMode, onCheckedChange = { isMultiPeriodMode = it }, modifier = Modifier.scale(0.82f))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, titleContentColor = MaterialTheme.colorScheme.onSurface)
                )
            },
            bottomBar = {
                val animDuration = if (AppSettings.animationMode == AnimationMode.OFF) 0 else 220
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = selectedTab == 3 && abxModeMenuExpanded,
                        enter = slideInVertically(
                            initialOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(animDuration, easing = FastOutSlowInEasing)
                        ) + expandVertically(
                            expandFrom = Alignment.Bottom,
                            animationSpec = tween(animDuration, easing = FastOutSlowInEasing)
                        ) + fadeIn(tween(animDuration)),
                        exit = slideOutVertically(
                            targetOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween((animDuration * 0.85f).toInt(), easing = FastOutSlowInEasing)
                        ) + shrinkVertically(
                            shrinkTowards = Alignment.Bottom,
                            animationSpec = tween((animDuration * 0.85f).toInt(), easing = FastOutSlowInEasing)
                        ) + fadeOut(tween((animDuration * 0.85f).toInt()))
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 6.dp,
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                val modes = AbxSubMode.entries
                                modes.forEachIndexed { idx, mode ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    val isCurrent = abxSubMode == mode
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                abxSubMode = mode
                                                abxModeMenuExpanded = false
                                            }
                                            .padding(horizontal = 16.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = mode.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isCurrent) {
                                            Text(
                                                text = "Выбрано",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
                        if (0 in enabledTabs) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = {
                                    abxModeMenuExpanded = false
                                    selectedTab = 0
                                },
                                icon = { KeypadCirclesIcon(selectedTab == 0) },
                                label = { Text("Калькулятор", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                alwaysShowLabel = true
                            )
                        }
                        if (1 in enabledTabs) {
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = {
                                    abxModeMenuExpanded = false
                                    selectedTab = 1
                                },
                                icon = { Icon(if (selectedTab == 1) Icons.Filled.DateRange else Icons.Outlined.DateRange, null) },
                                label = { Text("Сроки ВН", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                alwaysShowLabel = true
                            )
                        }
                        if (2 in enabledTabs) {
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = {
                                    abxModeMenuExpanded = false
                                    selectedTab = 2
                                },
                                icon = { Icon(if (selectedTab == 2) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, null) },
                                label = { Text("Наблюдение", fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                alwaysShowLabel = true
                            )
                        }
                        if (3 in enabledTabs) {
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = {
                                    if (selectedTab == 3) {
                                        abxModeMenuExpanded = !abxModeMenuExpanded
                                    } else {
                                        selectedTab = 3
                                        abxModeMenuExpanded = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_medical_services),
                                        contentDescription = null
                                    )
                                },
                                label = { Text("Антибиотики", fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                alwaysShowLabel = true
                            )
                        }
                    }
                }
            }
        ) { paddingValues ->
            val animMode = AppSettings.animationMode
            Box(modifier = Modifier.padding(paddingValues)) {
                if (animMode == AnimationMode.SMOOTH) {
                    Crossfade(targetState = selectedTab, animationSpec = tween(durationMillis = 220), label = "tab_crossfade") { tab ->
                        TabContent(
                            tab = tab,
                            isMultiPeriodMode = isMultiPeriodMode,
                            active1657Ref = active1657Ref,
                            onDismiss1657Ref = { active1657Ref = null },
                            onCompare1657InCalc = { ref ->
                                if (0 in enabledTabs) {
                                    active1657Ref = ref
                                    selectedTab = 0
                                }
                            },
                            search1657Query = search1657Query,
                            onSearch1657QueryChange = { search1657Query = it },
                            search1201Query = search1201Query,
                            onSearch1201QueryChange = { search1201Query = it },
                            searchAbxQuery = searchAbxQuery,
                            onSearchAbxQueryChange = { searchAbxQuery = it },
                            abxSubMode = abxSubMode,
                            onAbxSubModeChange = { abxSubMode = it },
                            expanded1201Key = expanded1201Key,
                            onExpanded1201KeyChange = { expanded1201Key = it },
                            onCount1657Change = { count1657 = it },
                            onCount1201Change = { count1201 = it },
                            onNavigateTo1657 = {
                                if (1 in enabledTabs) {
                                    search1657Query = it
                                    selectedTab = 1
                                }
                            }
                        )
                    }
                } else {
                    TabContent(
                        tab = selectedTab,
                        isMultiPeriodMode = isMultiPeriodMode,
                        active1657Ref = active1657Ref,
                        onDismiss1657Ref = { active1657Ref = null },
                        onCompare1657InCalc = { ref ->
                            if (0 in enabledTabs) {
                                active1657Ref = ref
                                selectedTab = 0
                            }
                        },
                        search1657Query = search1657Query,
                        onSearch1657QueryChange = { search1657Query = it },
                        search1201Query = search1201Query,
                        onSearch1201QueryChange = { search1201Query = it },
                        searchAbxQuery = searchAbxQuery,
                        onSearchAbxQueryChange = { searchAbxQuery = it },
                        abxSubMode = abxSubMode,
                        onAbxSubModeChange = { abxSubMode = it },
                        expanded1201Key = expanded1201Key,
                        onExpanded1201KeyChange = { expanded1201Key = it },
                        onCount1657Change = { count1657 = it },
                        onCount1201Change = { count1201 = it },
                        onNavigateTo1657 = {
                            if (1 in enabledTabs) {
                                search1657Query = it
                                selectedTab = 1
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    tab: Int,
    isMultiPeriodMode: Boolean,
    active1657Ref: Order1657Reference?,
    onDismiss1657Ref: () -> Unit,
    onCompare1657InCalc: (Order1657Reference) -> Unit,
    search1657Query: String,
    onSearch1657QueryChange: (String) -> Unit,
    search1201Query: String,
    onSearch1201QueryChange: (String) -> Unit,
    searchAbxQuery: String,
    onSearchAbxQueryChange: (String) -> Unit,
    abxSubMode: AbxSubMode,
    onAbxSubModeChange: (AbxSubMode) -> Unit,
    expanded1201Key: String?,
    onExpanded1201KeyChange: (String?) -> Unit,
    onCount1657Change: (Int) -> Unit,
    onCount1201Change: (Int) -> Unit,
    onNavigateTo1657: (String) -> Unit
) {
    when (tab) {
        0 -> CombinedCalculatorAndVkkTab(
            isMultiPeriodMode = isMultiPeriodMode,
            order1657Ref = active1657Ref,
            onDismiss1657Ref = onDismiss1657Ref
        )
        1 -> Directory1657Tab(
            searchQuery = search1657Query,
            onSearchQueryChange = onSearch1657QueryChange,
            onFilteredCountChange = onCount1657Change,
            onCompareInCalculator = onCompare1657InCalc
        )
        2 -> Dispensary1201Tab(
            searchQuery = search1201Query,
            onSearchQueryChange = onSearch1201QueryChange,
            expandedKey = expanded1201Key,
            onExpandedKeyChange = onExpanded1201KeyChange,
            onFilteredCountChange = onCount1201Change,
            onNavigateTo1657 = onNavigateTo1657
        )
        else -> AntibioticsTab(
            searchQuery = searchAbxQuery,
            onSearchQueryChange = onSearchAbxQueryChange,
            subMode = abxSubMode,
            onSubModeChange = onAbxSubModeChange
        )
    }
}

@Composable
private fun KeypadCirclesIcon(selected: Boolean) {
    val tint = LocalContentColor.current
    Canvas(modifier = Modifier.size(24.dp)) {
        val radius = size.minDimension * 0.165f
        val strokeWidth = size.minDimension * 0.075f
        val c1 = size.minDimension * 0.30f
        val c2 = size.minDimension * 0.70f
        val centers = listOf(Offset(c1, c1), Offset(c2, c1), Offset(c1, c2), Offset(c2, c2))
        centers.forEachIndexed { idx, center ->
            if (selected) {
                drawCircle(color = tint, radius = radius, center = center, style = Fill)
            } else {
                drawCircle(color = tint, radius = radius - strokeWidth / 2f, center = center, style = Stroke(width = strokeWidth))
            }
            if (idx == 3 && !selected) drawCircle(color = tint, radius = radius * 0.35f, center = center, style = Fill)
        }
    }
}

@Composable
private fun ExpandableSettingsBlock(
    visible: Boolean,
    animMode: AnimationMode,
    content: @Composable () -> Unit
) {
    if (animMode == AnimationMode.OFF) {
        if (visible) content()
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically(tween(animMode.durationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(animMode.durationMs)),
            exit = shrinkVertically(tween((animMode.durationMs * 0.85f).toInt(), easing = FastOutSlowInEasing)) + fadeOut(tween((animMode.durationMs * 0.85f).toInt()))
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsDrawerContent(
    onClose: () -> Unit,
    onOpenAboutPage: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val startTabNames = listOf("Калькулятор", "Сроки ВН", "Наблюдение", "Антибиотики")
    val enabledTabs = AppSettings.enabledTabs.toList()
    val animMode = AppSettings.animationMode
    var accentExpanded by remember { mutableStateOf(false) }
    var animExpanded by remember { mutableStateOf(false) }
    var screensExpanded by remember { mutableStateOf(false) }
    val systemDark = isSystemInDarkTheme()
    val isDarkPreview = when (AppSettings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Настройки", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
        }
        HorizontalDivider()

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Оформление", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val isSelected = AppSettings.themeMode == mode
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { AppSettings.updateThemeMode(context, mode) },
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(mode.title, modifier = Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateDynamicColor(context, !AppSettings.dynamicColor) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Динамические цвета (Material You)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Подстройка палитры под обои Android 12+", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.dynamicColor, onCheckedChange = { AppSettings.updateDynamicColor(context, it) })
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val activeSwatch = if (AppSettings.dynamicColor) {
                        MaterialTheme.colorScheme.primary
                    } else if (isDarkPreview) {
                        AppSettings.accentColor.darkPrimary
                    } else {
                        AppSettings.accentColor.lightPrimary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { accentExpanded = !accentExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(activeSwatch)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Цветовой акцент", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (AppSettings.dynamicColor) "Системный (Material You)" else AppSettings.accentColor.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (accentExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (accentExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExpandableSettingsBlock(visible = accentExpanded, animMode = animMode) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                            AccentColor.entries.forEach { accent ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                val swatchColor = if (isDarkPreview) accent.darkPrimary else accent.lightPrimary
                                val isCurrent = !AppSettings.dynamicColor && AppSettings.accentColor == accent
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            AppSettings.updateAccentColor(context, accent)
                                            accentExpanded = false
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = accent.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (isCurrent) {
                                        Text(
                                            text = "Выбрано",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { animExpanded = !animExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Анимации", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "${AppSettings.animationMode.title} — ${AppSettings.animationMode.subtitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (animExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (animExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExpandableSettingsBlock(visible = animExpanded, animMode = animMode) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                            AnimationMode.entries.forEach { mode ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                val isSelected = AppSettings.animationMode == mode
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            AppSettings.updateAnimationMode(context, mode)
                                            animExpanded = false
                                        }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = mode.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = mode.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = {
                                            AppSettings.updateAnimationMode(context, mode)
                                            animExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Экраны", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Стартовый экран", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(listOf(0, 1), listOf(2, 3)).forEach { rowIndices ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowIndices.forEach { idx ->
                            val isTabActive = idx in enabledTabs
                            val isSelected = AppSettings.startTabIndex == idx && isTabActive
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = isTabActive) { AppSettings.updateStartTabIndex(context, idx) },
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isTabActive -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                }
                            ) {
                                Text(
                                    text = startTabNames[idx],
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isTabActive -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { screensExpanded = !screensExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Отображаемые экраны", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Активно: ${enabledTabs.size} из ${startTabNames.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (screensExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (screensExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExpandableSettingsBlock(visible = screensExpanded, animMode = animMode) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                            startTabNames.forEachIndexed { idx, name ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                val isEnabled = idx in enabledTabs
                                val canDisable = !isEnabled || enabledTabs.size > 1
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = canDisable) { AppSettings.setTabEnabled(context, idx, !isEnabled) }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = if (canDisable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = isEnabled,
                                        enabled = canDisable,
                                        onCheckedChange = { AppSettings.setTabEnabled(context, idx, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Калькулятор", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateEnable1657Comparison(context, !AppSettings.enable1657Comparison) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Сверка сроков из № 1657 в калькуляторе", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Переход из справочника № 1657 на калькулятор с карточкой сверки", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.enable1657Comparison, onCheckedChange = { AppSettings.updateEnable1657Comparison(context, it) })
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateShowMilestoneRemainingDays(context, !AppSettings.showMilestoneRemainingDays) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Остаток дней до дат ВКК", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Показывать, сколько календарных дней осталось до контрольного рубежа", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.showMilestoneRemainingDays, onCheckedChange = { AppSettings.updateShowMilestoneRemainingDays(context, it) })
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateLargeCalculatorText(context, !AppSettings.largeCalculatorText) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Крупный шрифт сводки и дат ВКК", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Увеличенный текст в сводке по случаю ВН и таблице контрольных дат", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.largeCalculatorText, onCheckedChange = { AppSettings.updateLargeCalculatorText(context, it) })
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Справочники и интерфейс", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateSmartBackNavigation(context, !AppSettings.smartBackNavigation) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Поведение «Назад» в карточках и поиске", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Сначала сворачивает карточку или очищает поиск, затем меняет экран", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.smartBackNavigation, onCheckedChange = { AppSettings.updateSmartBackNavigation(context, it) })
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateLargeDirectoryText(context, !AppSettings.largeDirectoryText) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Крупный шрифт в карточках", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Увеличенный текст диагнозов и условий для чтения на ходу", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.largeDirectoryText, onCheckedChange = { AppSettings.updateLargeDirectoryText(context, it) })
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateLargeAntibioticsText(context, !AppSettings.largeAntibioticsText) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Крупный шрифт в антибиотиках", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Увеличенный текст в карточках АБТ, ПАП и калькуляторе", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.largeAntibioticsText, onCheckedChange = { AppSettings.updateLargeAntibioticsText(context, it) })
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { AppSettings.updateCompactCards(context, !AppSettings.compactCards) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Компактность карточек", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Уменьшенные отступы и плотный список диагнозов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = AppSettings.compactCards, onCheckedChange = { AppSettings.updateCompactCards(context, it) })
                }
            }
        }

        OutlinedButton(onClick = { AppSettings.resetToDefaults(context) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Сбросить настройки по умолчанию")
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenAboutPage)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("О приложении и автор", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("Версия $APP_VERSION_NAME • Справочники, обновления и поддержка проекта", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutAndAuthorPage(
    count1657: Int,
    count1201: Int,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var showSupportSheet by remember { mutableStateOf(false) }
    var showAppFeatures by remember { mutableStateOf(false) }
    var expandedChangelogVersion by remember { mutableStateOf<String?>(APP_VERSION_NAME) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val animMode = AppSettings.animationMode
    val dbVersionLabel = if (VnCalculatorEngine.dispensaryVersion.isNotBlank()) "v${VnCalculatorEngine.dispensaryVersion}" else "актуальная"
    val abxVersionLabel = VnCalculatorEngine.antibioticsDb?.version?.takeIf { it.isNotBlank() }?.let { "v$it" } ?: "v5.0"

    val triggerUpdateCheck: () -> Unit = {
        if (!isCheckingUpdate) {
            isCheckingUpdate = true
            scope.launch {
                updateResult = AppUpdater.checkForUpdates(
                    currentVersion = APP_VERSION_NAME,
                    telegramUrl = APP_CHANNEL_URL
                )
                isCheckingUpdate = false
            }
        }
    }

    val appFeatures = remember {
        listOf(
            "Калькулятор ВН и ВКК: расчёт по двум датам и «+ дни», режим нескольких периодов с подсчётом непрерывного и суммарного стажа за 12 месяцев, отметки стыков и остаток дней до контрольных рубежей ВКК (10, 30, 60, 90, 120 дней).",
            "Справочник сроков ВН (Приказ № 1657): поиск по МКБ-10, диагнозу и операциям, избранное и быстрая сверка ориентировочных сроков прямо в калькуляторе.",
            "Динамическое наблюдение (Приказ № 1201 + клинические протоколы): кратность осмотров и обследований для взрослых и детей, копирование карточки и переход к срокам ВН.",
            "Антибиотики и ПАП (Приказ № 522, Постановление № 93): подбор эмпирической и противогрибковой терапии, периоперационная профилактика (включая детский калькулятор ПАП), детерминанты резистентности, копирование назначения в один тап.",
            "Калькулятор доз и функции почек: расчёт доз для взрослых и детей, переключатель ХБП (CKD-EPI) / ОПП (формула Джеллиффа) с автоматическим выводом стадий ХБП С1–С5 и ОПП 1–3.",
            "Гибкая настройка: выбор стартового экрана, отключение ненужных вкладок, светлая/тёмная тема, Material You и 9 цветовых акцентов, размеры шрифтов и компактный режим. Полностью работает офлайн."
        )
    }

    val changelogEntries = remember(abxVersionLabel, dbVersionLabel) {
        listOf(
            AppChangelogEntry(
                version = "1.5",
                subtitle = "Текущая версия • Цветовые акценты и удобство настроек",
                changes = listOf(
                    "Добавлены 9 спокойных цветовых акцентов для светлой и тёмной тем (Синий, Терракотовый, Изумрудный, Индиго, Бордовый, Графитовый, Янтарный, Сливовый, Оливковый).",
                    "Выбор цветов, анимаций и отображаемых экранов оформлен компактными раскрывающимися списками.",
                    "Настройки экранов вынесены в отдельный раздел «Экраны» с возможностью отключать ненужные вкладки.",
                    "В калькуляторе дата окончания по умолчанию теперь «сегодня», дата начала — на 5 дней раньше, а в режиме «+ дни» итоговая дата стала крупной.",
                    "Переработан экран «О приложении»: добавлен раскрывающийся список всех возможностей приложения."
                )
            ),
            AppChangelogEntry(
                version = "1.4",
                subtitle = "Постановление № 93 и сверка сроков",
                changes = listOf(
                    "База антибиотиков и ПАП обновлена до $abxVersionLabel: добавлены схемы по Постановлению МЗ РБ № 93 (КАИК ЦВК, инфекции АВФ/протеза, ПД-перитонит).",
                    "В калькулятор доз добавлен переключатель ХБП (CKD-EPI) / ОПП (формула Джеллиффа) с автоматическим выводом стадий ХБП С1–С5 и ОПП 1–3.",
                    "Добавлена сверка сроков ВН по № 1657 прямо в калькуляторе (переход по нажатию на срок в справочнике, отключается в настройках).",
                    "Добавлен выбор стартового экрана, раздел переименован в «Динамическое наблюдение».",
                    "Обновлена адаптивная иконка приложения и добавлен аккуратный экран загрузки (Splash Screen) для светлой и тёмной тем."
                )
            ),
            AppChangelogEntry(
                version = "1.3",
                subtitle = "Поддержка проекта и полировка интерфейса",
                changes = listOf(
                    "Добавлен экран «О приложении и автор» и блок добровольного безвозмездного перевода через ЕРИП (ссылка и QR-код).",
                    "Тёмная тема стала мягче для глаз (графитовая палитра вместо глубокого чёрного).",
                    "Добавлено плавное выезжающее меню подразделов «Антибиотики», фильтр «Избранное» в нозологиях и сворачиваемый детский расчёт ПАП."
                )
            ),
            AppChangelogEntry(
                version = "1.2",
                subtitle = "Антибиотики, ПАП и калькулятор доз",
                changes = listOf(
                    "Добавлена вкладка «Антибиотики и ПАП» по Приказу МЗ РБ № 522 и клиническим протоколам РБ.",
                    "Внедрены калькулятор доз для взрослых и детей, периоперационная профилактика, противогрибковая терапия и справочник детерминант резистентности.",
                    "Добавлено копирование готового назначения в буфер обмена в один тап."
                )
            ),
            AppChangelogEntry(
                version = "1.1",
                subtitle = "Наблюдение, периоды ВН и персонализация",
                changes = listOf(
                    "Добавлен справочник наблюдения по Приказу № 1201 и клиническим протоколам ($dbVersionLabel).",
                    "В калькулятор добавлен режим нескольких периодов с отметками стыков, остатком дней до рубежей ВКК и подсчётом стажа за 12 месяцев.",
                    "Появились «Избранное», настройки размера шрифта, компактный режим карточек и умная кнопка «Назад»."
                )
            ),
            AppChangelogEntry(
                version = "1.0",
                subtitle = "Первый релиз",
                changes = listOf(
                    "Калькулятор листков нетрудоспособности в режимах «2 даты» и «+ дни».",
                    "Автоматический расчёт контрольных дат ВКК (10, 30, 60, 90, 120 дней).",
                    "Офлайн-справочник ориентировочных сроков ВН по Приказу МЗ РБ № 1657."
                )
            )
        )
    }

    if (showSupportSheet) {
        SupportProjectSheet(onDismiss = { showSupportSheet = false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Text("О приложении и автор", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Если «Калькумед» помогает в ежедневной работе, буду рад обратной связи.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { AppUpdater.openTelegramChannel(context, APP_CHANNEL_URL) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Страница «Калькумед» в Telegram",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = APP_CHANNEL_URL,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textDecoration = TextDecoration.Underline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Открыть Telegram",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAppFeatures = !showAppFeatures }
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Калькумед",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (showAppFeatures) "Скрыть" else "Возможности",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showAppFeatures) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (showAppFeatures) "Свернуть" else "Развернуть",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "Офлайн-инструмент для расчёта листков нетрудоспособности (ВН), контрольных дат ВКК, динамического наблюдения и антибактериальной терапии / ПАП по нормативной базе Республики Беларусь.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        "Версия приложения: $APP_VERSION_NAME\nСправочник № 1657: $count1657 записей\nДинамическое наблюдение № 1201 + протоколы: $count1201 записей ($dbVersionLabel)\nАнтибиотики и ПАП (№ 522): $abxVersionLabel\nИзбранных записей: ${AppSettings.favoriteKeys.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val featuresBlock: @Composable () -> Unit = {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = "Все возможности приложения:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            appFeatures.forEach { feature ->
                                Text(
                                    text = "• $feature",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    ExpandableSettingsBlock(visible = showAppFeatures, animMode = animMode) {
                        featuresBlock()
                    }
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Автор", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("Давыдов Юрий Васильевич", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("Врач-хирург • Сморгонь", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SupportProjectCard(onSupportClick = { showSupportSheet = true })

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Проверка обновлений",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Текущая: $APP_VERSION_NAME",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = triggerUpdateCheck,
                        enabled = !isCheckingUpdate,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Проверяем...")
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Проверить версию")
                        }
                    }

                    when (val res = updateResult) {
                        null -> Unit
                        is UpdateCheckResult.UpToDate -> {
                            Text(
                                text = "Установлена актуальная версия (${res.currentVersion}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is UpdateCheckResult.Error -> {
                            Text(
                                text = "Не удалось проверить обновление: ${res.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is UpdateCheckResult.UpdateAvailable -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Доступна версия ${res.latestVersion}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (res.releaseName.isNotBlank() && res.releaseName != res.latestVersion) {
                                        Text(
                                            text = res.releaseName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    if (res.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = res.releaseNotes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 5,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { AppUpdater.openTelegramChannel(context, res.telegramUrl) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Перейти в Telegram")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("История обновлений", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    changelogEntries.forEachIndexed { index, entry ->
                        val isExpanded = expandedChangelogVersion == entry.version
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    expandedChangelogVersion = if (isExpanded) null else entry.version
                                }
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Версия ${entry.version}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.version == APP_VERSION_NAME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = entry.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            ExpandableSettingsBlock(visible = isExpanded, animMode = animMode) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    entry.changes.forEach { change ->
                                        Text(
                                            text = "• $change",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
