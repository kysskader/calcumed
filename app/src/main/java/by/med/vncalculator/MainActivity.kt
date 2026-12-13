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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.launch

private const val APP_CHANNEL_URL = DEFAULT_APP_TELEGRAM_URL
private const val APP_VERSION_NAME = "1.7.1"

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
    val baseDensity = LocalDensity.current
    val uiScale = AppSettings.interfaceFontSize.uiScaleFactor
    val scaledDensity = remember(baseDensity, uiScale) {
        Density(density = baseDensity.density, fontScale = baseDensity.fontScale * uiScale)
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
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
    val vnCalcState = remember { VnCalculatorUiState() }
    val doseCalcState = remember { DoseCalculatorUiState(VnCalculatorEngine.antibioticsDb?.drugs?.firstOrNull()) }

    var startupUpdateAvailable by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }

    LaunchedEffect(Unit) {
        when (val check = AppUpdater.checkForUpdates(currentVersion = APP_VERSION_NAME, telegramUrl = APP_CHANNEL_URL)) {
            is UpdateCheckResult.UpdateAvailable -> startupUpdateAvailable = check
            else -> Unit
        }
    }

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

    val hasSmartBackAction = AppSettings.smartBackNavigation && (
        selectedTab != defaultTab ||
            (selectedTab == 2 && expanded1201Key != null) ||
            (selectedTab == 1 && search1657Query.isNotBlank()) ||
            (selectedTab == 2 && search1201Query.isNotBlank()) ||
            (selectedTab == 3 && searchAbxQuery.isNotBlank())
    )

    BackHandler(enabled = showAboutPage || abxModeMenuExpanded || drawerState.isOpen || hasSmartBackAction) {
        handleSmartBack()
    }

    if (startupUpdateAvailable != null) {
        val updateInfo = startupUpdateAvailable!!
        AlertDialog(
            onDismissRequest = { startupUpdateAvailable = null },
            title = {
                Text(
                    text = "Доступна новая версия",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Калькумед ${updateInfo.latestVersion}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (updateInfo.releaseNotes.isNotBlank()) {
                        Text(
                            text = updateInfo.releaseNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (updateInfo.releaseName.isNotBlank() && updateInfo.releaseName != updateInfo.latestVersion) {
                        Text(
                            text = updateInfo.releaseName,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                startupUpdateAvailable = null
                                AppUpdater.openTelegramChannel(context, updateInfo.telegramUrl)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Скачать в Telegram",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = updateInfo.telegramUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textDecoration = TextDecoration.Underline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Перейти в Telegram",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val url = updateInfo.telegramUrl
                        startupUpdateAvailable = null
                        AppUpdater.openTelegramChannel(context, url)
                    }
                ) {
                    Text("Открыть Telegram")
                }
            },
            dismissButton = {
                TextButton(onClick = { startupUpdateAvailable = null }) {
                    Text("Позже")
                }
            }
        )
    }

    if (showAboutPage) {
        AboutAndAuthorPage(
            appVersionName = APP_VERSION_NAME,
            channelUrl = APP_CHANNEL_URL,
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
                    appVersionName = APP_VERSION_NAME,
                    channelUrl = APP_CHANNEL_URL,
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
                                    else -> "Антибиотики и СКФ"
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
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { isMultiPeriodMode = !isMultiPeriodMode }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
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
                                    val iconTint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    val contentTint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                abxSubMode = mode
                                                abxModeMenuExpanded = false
                                            }
                                            .padding(horizontal = 16.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        ) {
                                            when (mode) {
                                                AbxSubMode.NOSOLOGIES -> Icon(
                                                    painter = painterResource(id = R.drawable.ic_medical_services),
                                                    contentDescription = null,
                                                    tint = iconTint,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                AbxSubMode.PAP -> ScalpelMenuIcon(tint = iconTint)
                                                AbxSubMode.DOSES -> DoseCalculatorMenuIcon(tint = iconTint)
                                                AbxSubMode.RULES -> Icon(
                                                    imageVector = Icons.Rounded.Info,
                                                    contentDescription = null,
                                                    tint = iconTint,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Text(
                                                text = mode.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                color = contentTint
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
                                label = {
                                    Text(
                                        text = "Антибиотики и СКФ",
                                        fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 12.sp,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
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
                            vnCalcState = vnCalcState,
                            doseCalcState = doseCalcState,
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
                            onOpenRulesWithQuery = { q ->
                                searchAbxQuery = q
                                abxSubMode = AbxSubMode.RULES
                                abxModeMenuExpanded = false
                            },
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
                        vnCalcState = vnCalcState,
                        doseCalcState = doseCalcState,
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
                        onOpenRulesWithQuery = { q ->
                            searchAbxQuery = q
                            abxSubMode = AbxSubMode.RULES
                            abxModeMenuExpanded = false
                        },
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
private fun ScalpelMenuIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val handleStroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(
            color = tint,
            start = Offset(w * 0.22f, h * 0.78f),
            end = Offset(w * 0.56f, h * 0.44f),
            strokeWidth = w * 0.12f,
            cap = StrokeCap.Round
        )
        val blade = Path().apply {
            moveTo(w * 0.52f, h * 0.40f)
            lineTo(w * 0.82f, h * 0.16f)
            lineTo(w * 0.74f, h * 0.48f)
            lineTo(w * 0.60f, h * 0.48f)
            close()
        }
        drawPath(path = blade, color = tint, style = Fill)
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.84f),
            end = Offset(w * 0.24f, h * 0.76f),
            strokeWidth = handleStroke.width,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun DoseCalculatorMenuIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.18f, h * 0.12f),
            size = Size(w * 0.64f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = stroke
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.27f, h * 0.22f),
            size = Size(w * 0.46f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            style = Fill
        )
        val dotRadius = w * 0.055f
        val cols = listOf(w * 0.32f, w * 0.50f, w * 0.68f)
        val rows = listOf(h * 0.52f, h * 0.70f)
        rows.forEach { ry ->
            cols.forEach { cx ->
                drawCircle(color = tint, radius = dotRadius, center = Offset(cx, ry))
            }
        }
    }
}

@Composable
private fun TabContent(
    tab: Int,
    isMultiPeriodMode: Boolean,
    vnCalcState: VnCalculatorUiState,
    doseCalcState: DoseCalculatorUiState,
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
    onOpenRulesWithQuery: (String) -> Unit,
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
            onDismiss1657Ref = onDismiss1657Ref,
            state = vnCalcState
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
            onOpenRulesWithQuery = onOpenRulesWithQuery,
            doseCalcState = doseCalcState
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
