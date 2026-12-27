package by.med.vncalculator

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private const val APP_CHANNEL_URL = DEFAULT_APP_TELEGRAM_URL
private const val APP_VERSION_NAME = "2.2"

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

private val IbmPlexSansFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.ibm_plex_sans_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.ibm_plex_sans_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.ibm_plex_sans_italic, FontWeight.Medium, FontStyle.Italic),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.ibm_plex_sans_bold_italic, FontWeight.SemiBold, FontStyle.Italic),
    Font(R.font.ibm_plex_sans_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.ibm_plex_sans_bold_italic, FontWeight.Bold, FontStyle.Italic),
    Font(R.font.ibm_plex_sans_bold, FontWeight.ExtraBold, FontStyle.Normal),
    Font(R.font.ibm_plex_sans_bold_italic, FontWeight.ExtraBold, FontStyle.Italic),
    Font(R.font.ibm_plex_sans_bold, FontWeight.Black, FontStyle.Normal),
    Font(R.font.ibm_plex_sans_bold_italic, FontWeight.Black, FontStyle.Italic)
)

private val ClinicalTypography = buildClinicalTypography(IbmPlexSansFontFamily)

private fun buildClinicalTypography(fontFamily: FontFamily): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        displayMedium = base.displayMedium.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        displaySmall = base.displaySmall.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.3).sp),
        titleSmall = base.titleSmall.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum", letterSpacing = (-0.1).sp),
        bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
        bodySmall = base.bodySmall.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
        labelSmall = base.labelSmall.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum")
    )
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
    val darkShellTint = lerp(Color(0xFF151C24), accent.darkPrimary, 0.04f)
    val softDarkScheme = darkColorScheme(
        primary = accent.darkPrimary,
        onPrimary = accent.darkOnPrimary,
        primaryContainer = accent.darkPrimaryContainer,
        onPrimaryContainer = accent.darkOnPrimaryContainer,
        secondaryContainer = accent.darkSecondaryContainer,
        onSecondaryContainer = accent.darkOnSecondaryContainer,
        background = Color(0xFF0E1217),
        onBackground = Color(0xFFEEF3F8),
        surface = Color(0xFF181F28),
        onSurface = Color(0xFFEEF3F8),
        surfaceVariant = Color(0xFF232D3A),
        onSurfaceVariant = Color(0xFF93A3B8),
        surfaceContainerLowest = Color(0xFF0A0D11),
        surfaceContainerLow = Color(0xFF131921),
        surfaceContainer = darkShellTint,
        surfaceContainerHigh = Color(0xFF1F2834),
        surfaceContainerHighest = Color(0xFF283342),
        outline = Color(0xFF5A6A7E),
        outlineVariant = Color(0xFF2B3645)
    )
    val lightShellTint = lerp(Color(0xFFFFFFFF), accent.lightPrimary, 0.03f)
    val customLightScheme = lightColorScheme(
        primary = accent.lightPrimary,
        onPrimary = accent.lightOnPrimary,
        primaryContainer = accent.lightPrimaryContainer,
        onPrimaryContainer = accent.lightOnPrimaryContainer,
        secondaryContainer = accent.lightSecondaryContainer,
        onSecondaryContainer = accent.lightOnSecondaryContainer,
        background = Color(0xFFECEFF4),
        onBackground = Color(0xFF101720),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF101720),
        surfaceVariant = Color(0xFFE0E6EF),
        onSurfaceVariant = Color(0xFF4B596A),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F6FA),
        surfaceContainer = lightShellTint,
        surfaceContainerHigh = Color(0xFFE5ECF4),
        surfaceContainerHighest = Color(0xFFDCE4EE),
        outline = Color(0xFF7B8B9E),
        outlineVariant = Color(0xFFCFD8E3)
    )

    val dynamicColor = AppSettings.dynamicColor
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dyn = if (useDarkTheme) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
            if (useDarkTheme) {
                dyn.copy(
                    background = Color(0xFF0E1217),
                    onBackground = Color(0xFFEEF3F8),
                    surface = Color(0xFF181F28),
                    onSurface = Color(0xFFEEF3F8),
                    surfaceVariant = Color(0xFF232D3A),
                    onSurfaceVariant = Color(0xFF93A3B8),
                    surfaceContainerLowest = Color(0xFF0A0D11),
                    surfaceContainerLow = Color(0xFF131921),
                    surfaceContainer = lerp(Color(0xFF151C24), dyn.primary, 0.04f),
                    surfaceContainerHigh = Color(0xFF1F2834),
                    surfaceContainerHighest = Color(0xFF283342),
                    outline = Color(0xFF5A6A7E),
                    outlineVariant = Color(0xFF2B3645)
                )
            } else {
                dyn.copy(
                    background = Color(0xFFECEFF4),
                    onBackground = Color(0xFF101720),
                    surface = Color(0xFFFFFFFF),
                    onSurface = Color(0xFF101720),
                    surfaceVariant = Color(0xFFE0E6EF),
                    onSurfaceVariant = Color(0xFF4B596A),
                    surfaceContainerLowest = Color(0xFFFFFFFF),
                    surfaceContainerLow = Color(0xFFF3F6FA),
                    surfaceContainer = lerp(Color(0xFFFFFFFF), dyn.primary, 0.03f),
                    surfaceContainerHigh = Color(0xFFE5ECF4),
                    surfaceContainerHighest = Color(0xFFDCE4EE),
                    outline = Color(0xFF7B8B9E),
                    outlineVariant = Color(0xFFCFD8E3)
                )
            }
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
        MaterialTheme(colorScheme = colorScheme, typography = ClinicalTypography, content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VnMainScreen() {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val pinnedSections = AppSettings.pinnedSections.toList()
    var currentSection by rememberSaveable { mutableStateOf(AppSettings.startSection) }
    var returnToSection by remember { mutableStateOf<AppSection?>(null) }
    val sectionHistory = remember { mutableStateListOf<AppSection>() }
    val navigateToSection: (AppSection) -> Unit = { target ->
        if (target != currentSection) {
            if (sectionHistory.lastOrNull() != currentSection) {
                sectionHistory.add(currentSection)
                if (sectionHistory.size > 20) sectionHistory.removeAt(0)
            }
            currentSection = target
        }
    }
    val panelProgress = remember { Animatable(0f) }
    val isPanelExpanded = panelProgress.value > 0.1f
    val animDuration = if (AppSettings.animationMode == AnimationMode.OFF) 0 else 240
    val animatePanelTo: (Float) -> Unit = { target ->
        scope.launch {
            if (animDuration == 0) {
                panelProgress.snapTo(target)
            } else {
                panelProgress.animateTo(target, tween(animDuration, easing = FastOutSlowInEasing))
            }
        }
    }
    var showSwipeHint by remember { mutableStateOf(true) }
    var abxSubMode by remember { mutableStateOf(AbxSubMode.NOSOLOGIES) }
    var vteAnticoagMode by remember { mutableStateOf(VteSubMode.DOSES) }
    var isMultiPeriodMode by remember { mutableStateOf(false) }
    var active1657Ref by remember { mutableStateOf<Order1657Reference?>(null) }
    var search1657Query by remember { mutableStateOf("") }
    var searchVnMemoQuery by remember { mutableStateOf("") }
    var search1201Query by remember { mutableStateOf("") }
    var searchOncoQuery by remember { mutableStateOf("") }
    var searchAbxQuery by remember { mutableStateOf("") }
    var expanded1201Key by remember { mutableStateOf<String?>(null) }
    var airResetToken by remember { mutableIntStateOf(0) }
    var showAbxBuilder by remember { mutableStateOf(false) }
    var count1657 by remember { mutableIntStateOf(VnCalculatorEngine.order1657Directory.size) }
    var count1201 by remember { mutableIntStateOf(VnCalculatorEngine.order1201Directory.size) }
    var showAboutPage by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(false) }
    var showPcBridgeDialog by remember { mutableStateOf(false) }
    val vnCalcState = remember { VnCalculatorUiState() }
    val doseCalcState = remember { DoseCalculatorUiState(VnCalculatorEngine.antibioticsDb?.drugs?.firstOrNull()) }
    val vteUiState = remember { VteUiState() }
    val medCalcState = remember { MedicalCalculatorsUiState() }
    val icuQuickState = remember { IcuQuickInputUiState() }
    val sharedIndicatorsState = remember { SharedIndicatorsState() }
    LaunchedEffect(
        doseCalcState.weightText,
        doseCalcState.heightText,
        doseCalcState.ageText,
        doseCalcState.isFemale,
        doseCalcState.scrText
    ) {
        sharedIndicatorsState.syncFromDoseCalc(doseCalcState, VnCalculatorEngine.medicalCalculatorsDb)
    }
    val clinicalProtocolsState = remember { ClinicalProtocolsUiState() }

    var remoteBlockState by remember {
        mutableStateOf(AppUpdater.getCachedRemoteBlock(context, APP_VERSION_NAME))
    }
    var startupUpdateAvailable by remember {
        mutableStateOf(AppUpdater.getCachedMandatoryUpdate(context, APP_VERSION_NAME, APP_CHANNEL_URL))
    }
    var isRecheckingMandatoryUpdate by remember { mutableStateOf(false) }

    val runUpdateCheck: suspend () -> Unit = {
        remoteBlockState = AppUpdater.checkAppControl(context = context, currentVersion = APP_VERSION_NAME)
        when (val check = AppUpdater.checkForUpdates(currentVersion = APP_VERSION_NAME, telegramUrl = APP_CHANNEL_URL)) {
            is UpdateCheckResult.UpdateAvailable -> {
                if (check.isMandatory) {
                    AppUpdater.saveMandatoryUpdate(context, check)
                } else {
                    AppUpdater.clearMandatoryUpdate(context)
                }
                startupUpdateAvailable = check
            }
            is UpdateCheckResult.UpToDate -> {
                AppUpdater.clearMandatoryUpdate(context)
                startupUpdateAvailable = null
            }
            is UpdateCheckResult.Error -> Unit
        }
    }

    LaunchedEffect(currentSection) {
        AppAnalytics.logSectionOpened(currentSection, APP_VERSION_NAME)
    }

    LaunchedEffect(AppSettings.hasChosenWorkProfile) {
        if (AppSettings.hasChosenWorkProfile) {
            delay(4500L)
            showSwipeHint = false
        }
    }

    LaunchedEffect(Unit) {
        runUpdateCheck()
    }

    val startSection = AppSettings.startSection

    val handleSmartBack: () -> Unit = {
        when {
            showAboutPage -> showAboutPage = false
            isPanelExpanded -> animatePanelTo(0f)
            drawerState.isOpen -> scope.launch { drawerState.close() }
            returnToSection != null && currentSection == AppSection.CLINICAL_PROTOCOLS && clinicalProtocolsState.isProtocolFullscreen -> {
                clinicalProtocolsState.isProtocolFullscreen = false
            }
            returnToSection != null && currentSection == AppSection.CLINICAL_PROTOCOLS -> {
                val backTo = returnToSection!!
                clinicalProtocolsState.openedProtocol = null
                returnToSection = null
                currentSection = backTo
            }
            returnToSection != null && currentSection == AppSection.VTE_SCALES && medCalcState.backStack.isNotEmpty() -> {
                medCalcState.closeSubScreen()
            }
            returnToSection != null && currentSection == AppSection.VTE_SCALES -> {
                val backTo = returnToSection!!
                medCalcState.closeSubScreen()
                returnToSection = null
                currentSection = backTo
            }
            returnToSection != null && currentSection in setOf(AppSection.ORDER_1657, AppSection.ORDER_1201, AppSection.ANTIBIOTICS) -> {
                val backTo = returnToSection!!
                when (currentSection) {
                    AppSection.ORDER_1657 -> search1657Query = ""
                    AppSection.ORDER_1201 -> search1201Query = ""
                    AppSection.ANTIBIOTICS -> searchAbxQuery = ""
                    else -> {}
                }
                returnToSection = null
                currentSection = backTo
            }
            currentSection == AppSection.ORDER_1201 && expanded1201Key != null -> expanded1201Key = null
            currentSection == AppSection.ORDER_1657 && search1657Query.isNotBlank() -> search1657Query = ""
            currentSection == AppSection.VN_MEMO && searchVnMemoQuery.isNotBlank() -> searchVnMemoQuery = ""
            currentSection == AppSection.ORDER_1201 && search1201Query.isNotBlank() -> search1201Query = ""
            currentSection == AppSection.ONCO_389 && searchOncoQuery.isNotBlank() -> searchOncoQuery = ""
            currentSection == AppSection.ANTIBIOTICS && showAbxBuilder -> showAbxBuilder = false
            currentSection == AppSection.ANTIBIOTICS && searchAbxQuery.isNotBlank() -> searchAbxQuery = ""
            currentSection == AppSection.VTE_SCALES && medCalcState.hasSubScreenOpen() -> medCalcState.closeSubScreen()
            currentSection == AppSection.VTE_SCALES && medCalcState.searchQuery.isNotBlank() -> medCalcState.searchQuery = ""
            currentSection == AppSection.VTE_ANTICOAG && vteAnticoagMode == VteSubMode.PERIOP && vteUiState.periopSearch.isNotBlank() -> vteUiState.periopSearch = ""
            currentSection == AppSection.CLINICAL_PROTOCOLS && clinicalProtocolsState.isProtocolFullscreen -> clinicalProtocolsState.isProtocolFullscreen = false
            currentSection == AppSection.CLINICAL_PROTOCOLS && clinicalProtocolsState.openedProtocol != null -> clinicalProtocolsState.openedProtocol = null
            currentSection == AppSection.CLINICAL_PROTOCOLS && clinicalProtocolsState.searchQuery.isNotBlank() -> clinicalProtocolsState.searchQuery = ""
            currentSection == AppSection.CLINICAL_PROTOCOLS && clinicalProtocolsState.showFavoritesOnly -> clinicalProtocolsState.showFavoritesOnly = false
            currentSection == AppSection.CLINICAL_PROTOCOLS && clinicalProtocolsState.selectedSpecialty != null -> clinicalProtocolsState.selectedSpecialty = null
            sectionHistory.isNotEmpty() -> {
                currentSection = sectionHistory.removeAt(sectionHistory.lastIndex)
            }
            currentSection != startSection -> currentSection = startSection
            else -> (context as? ComponentActivity)?.finish()
        }
    }

    val hasSmartBackAction = AppSettings.smartBackNavigation && (
        currentSection != startSection ||
            sectionHistory.isNotEmpty() ||
            (currentSection == AppSection.ORDER_1201 && expanded1201Key != null) ||
            (currentSection == AppSection.ORDER_1657 && search1657Query.isNotBlank()) ||
            (currentSection == AppSection.VN_MEMO && searchVnMemoQuery.isNotBlank()) ||
            (currentSection == AppSection.ORDER_1201 && search1201Query.isNotBlank()) ||
            (currentSection == AppSection.ONCO_389 && searchOncoQuery.isNotBlank()) ||
            (currentSection == AppSection.ANTIBIOTICS && (showAbxBuilder || searchAbxQuery.isNotBlank())) ||
            (currentSection == AppSection.VTE_SCALES && (medCalcState.hasSubScreenOpen() || medCalcState.searchQuery.isNotBlank())) ||
            (currentSection == AppSection.VTE_ANTICOAG && vteAnticoagMode == VteSubMode.PERIOP && vteUiState.periopSearch.isNotBlank()) ||
            (currentSection == AppSection.CLINICAL_PROTOCOLS && (clinicalProtocolsState.openedProtocol != null || clinicalProtocolsState.searchQuery.isNotBlank() || clinicalProtocolsState.showFavoritesOnly || clinicalProtocolsState.selectedSpecialty != null))
    )

    BackHandler(enabled = showAboutPage || isPanelExpanded || drawerState.isOpen || returnToSection != null || hasSmartBackAction) {
        handleSmartBack()
    }

    if (remoteBlockState != null) {
        val blockInfo = remoteBlockState!!
        BackHandler(enabled = true) { }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = blockInfo.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = blockInfo.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Установленная версия: $APP_VERSION_NAME",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { AppUpdater.openTelegramChannel(context, blockInfo.actionUrl) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(blockInfo.actionLabel, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            enabled = !isRecheckingMandatoryUpdate,
                            onClick = {
                                scope.launch {
                                    isRecheckingMandatoryUpdate = true
                                    runUpdateCheck()
                                    isRecheckingMandatoryUpdate = false
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isRecheckingMandatoryUpdate) "Проверка..." else "Проверить снова")
                        }
                    }
                }
            }
        }
        return
    }

    if (startupUpdateAvailable?.isMandatory == true) {
        val updateInfo = startupUpdateAvailable!!
        BackHandler(enabled = true) { }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "Требуется обновление",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Доступна обязательная версия КалькуМед ${updateInfo.latestVersion} (у вас установлена ${updateInfo.currentVersion}). Для продолжения работы установите актуальную версию.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (updateInfo.releaseNotes.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = updateInfo.releaseNotes,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .heightIn(max = 320.dp)
                                        .verticalScroll(rememberScrollState()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Button(
                            onClick = { AppUpdater.openTelegramChannel(context, updateInfo.telegramUrl) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Скачать обновление в Telegram", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            enabled = !isRecheckingMandatoryUpdate,
                            onClick = {
                                scope.launch {
                                    isRecheckingMandatoryUpdate = true
                                    runUpdateCheck()
                                    isRecheckingMandatoryUpdate = false
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isRecheckingMandatoryUpdate) "Проверка..." else "Проверить снова")
                        }
                    }
                }
            }
        }
        return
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = updateInfo.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .heightIn(max = 320.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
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

    if (!AppSettings.hasAcceptedLegalDisclaimer) {
        LegalWelcomeGate(onAccept = { AppSettings.acceptLegalDisclaimer(context) })
        return
    }
    if (!AppSettings.hasChosenWorkProfile) {
        AlertDialog(
            onDismissRequest = { },
            title = {
                Text(
                    text = "Выберите профиль работы",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Подберём 4 главных раздела в нижней панели. Профиль и набор кнопок всегда можно изменить в настройках.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { AppSettings.selectWorkProfile(context, isHospital = false) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Поликлиника",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Калькулятор ВН • Сроки ВН • Памятка ВН • Наблюдение",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { AppSettings.selectWorkProfile(context, isHospital = true) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Стационар",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Калькулятор ВН • Антибиотики • СКФ и дозы • Антикоагулянты",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showPcBridgeDialog) {
        PcBridgeSendDialog(
            onDismiss = { showPcBridgeDialog = false }
        )
    }

    if (showWhatsNew || AppSettings.lastSeenWhatsNewVersion != WHATS_NEW_VERSION) {
        WhatsNewCarouselScreen(
            onFinish = {
                AppSettings.markWhatsNewSeen(context, WHATS_NEW_VERSION)
                showWhatsNew = false
            }
        )
        return
    }

    if (showAboutPage) {
        AboutAndAuthorPage(
            appVersionName = APP_VERSION_NAME,
            channelUrl = APP_CHANNEL_URL,
            count1657 = count1657,
            count1201 = count1201,
            onBack = { showAboutPage = false },
            onOpenWhatsNew = {
                showAboutPage = false
                showWhatsNew = true
            }
        )
        return
    }

    var pendingOcrTrigger by remember { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.fillMaxSize(), drawerShape = RoundedCornerShape(0.dp)) {
                SettingsDrawerContent(
                    appVersionName = APP_VERSION_NAME,
                    channelUrl = APP_CHANNEL_URL,
                    onClose = { scope.launch { drawerState.close() } },
                    onOpenAboutPage = {
                        scope.launch { drawerState.close() }
                        showAboutPage = true
                    },
                    onOpenScanner = {
                        scope.launch { drawerState.close() }
                        pendingOcrTrigger = true
                    }
                )
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val collapsedHeight = 78.dp + navBarInset
            val expandedHeight = (maxHeight * 0.86f).coerceAtLeast(collapsedHeight + 260.dp)
            val isProtocolFullscreenActive = currentSection == AppSection.CLINICAL_PROTOCOLS &&
                clinicalProtocolsState.openedProtocol != null &&
                clinicalProtocolsState.isProtocolFullscreen

            LaunchedEffect(clinicalProtocolsState.openedProtocol) {
                if (clinicalProtocolsState.openedProtocol == null) {
                    clinicalProtocolsState.isProtocolFullscreen = false
                }
            }

            var ocrTempFile by remember { mutableStateOf<File?>(null) }
            var ocrCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
            val ocrQueuedPages = remember { mutableStateListOf<Bitmap>() }
            var ocrProcessing by remember { mutableStateOf(false) }
            var ocrProgressNote by remember { mutableStateOf("Локально · PaddleOCR v5") }
            var ocrParseResult by remember { mutableStateOf<OcrParseResult?>(null) }

            val ocrGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
                if (uri != null) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) {
                            runCatching {
                                val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                                    ?: return@runCatching null
                                val exif = runCatching {
                                    context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                                }.getOrNull()
                                val rot = when (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                                    else -> 0f
                                }
                                if (rot != 0f) {
                                    val m = Matrix().apply { postRotate(rot) }
                                    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                                    if (rotated !== raw) raw.recycle()
                                    rotated
                                } else raw
                            }.getOrNull()
                        }
                        if (bmp != null) ocrCropBitmap = bmp
                        else {
                            if (ocrCropBitmap == null && ocrQueuedPages.isNotEmpty()) {
                                ocrCropBitmap = ocrQueuedPages.removeAt(ocrQueuedPages.lastIndex)
                            }
                            Toast.makeText(context, "Не удалось открыть фото", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else if (ocrCropBitmap == null && ocrQueuedPages.isNotEmpty()) {
                    ocrCropBitmap = ocrQueuedPages.removeAt(ocrQueuedPages.lastIndex)
                }
            }

            val ocrCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok: Boolean ->
                val f = ocrTempFile
                if (ok && f != null && f.exists()) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) {
                            runCatching {
                                val raw = BitmapFactory.decodeFile(f.absolutePath) ?: return@runCatching null
                                val exif = runCatching { ExifInterface(f.absolutePath) }.getOrNull()
                                val rot = when (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                                    else -> 0f
                                }
                                if (rot != 0f) {
                                    val m = Matrix().apply { postRotate(rot) }
                                    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                                    if (rotated !== raw) raw.recycle()
                                    rotated
                                } else raw
                            }.getOrNull()
                        }
                        runCatching { f.delete() }
                        ocrTempFile = null
                        if (bmp != null) ocrCropBitmap = bmp
                        else {
                            if (ocrCropBitmap == null && ocrQueuedPages.isNotEmpty()) {
                                ocrCropBitmap = ocrQueuedPages.removeAt(ocrQueuedPages.lastIndex)
                            }
                            Toast.makeText(context, "Не удалось прочитать снимок", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    runCatching { f?.delete() }
                    ocrTempFile = null
                    if (ocrCropBitmap == null && ocrQueuedPages.isNotEmpty()) {
                        ocrCropBitmap = ocrQueuedPages.removeAt(ocrQueuedPages.lastIndex)
                    }
                }
            }

            fun launchOcrCamera() {
                val dir = File(context.cacheDir, "ocr").apply { mkdirs() }
                val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
                ocrTempFile = file
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                ocrCameraLauncher.launch(uri)
            }

            val ocrPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) launchOcrCamera()
                else Toast.makeText(context, "Нужно разрешение на камеру (долгое нажатие — галерея)", Toast.LENGTH_SHORT).show()
            }

            fun startOcrCapture() {
                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) launchOcrCamera() else ocrPermLauncher.launch(Manifest.permission.CAMERA)
            }

            LaunchedEffect(pendingOcrTrigger) {
                if (pendingOcrTrigger) {
                    pendingOcrTrigger = false
                    startOcrCapture()
                }
            }

            Scaffold(
                topBar = {
                    if (!isProtocolFullscreenActive) Column(modifier = Modifier.fillMaxWidth()) {
                        TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Настройки")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = when (currentSection) {
                                        AppSection.VN_CALC -> "Калькумед"
                                        AppSection.ORDER_1657 -> "Сроки ВН"
                                        AppSection.VN_MEMO -> "Памятка ВН и ВКК"
                                        AppSection.ORDER_1201 -> "Динамическое наблюдение"
                                        AppSection.FAVORITES -> "Избранное"
                                        AppSection.ONCO_389 -> "Онкология"
                                        AppSection.ANTIBIOTICS -> "Антибиотики"
                                        AppSection.DOSE_CALC -> "Калькулятор СКФ и доз АБ"
                                        AppSection.VTE_SCALES -> "Калькуляторы и шкалы"
                                        AppSection.VTE_ANTICOAG -> "Антикоагулянты и мост"
                                        AppSection.CLINICAL_PROTOCOLS -> "Клинические протоколы"
                                        AppSection.ANESTHESIOLOGY -> "Анестезиология"
                                        AppSection.ICU_RESUSCITATION -> "Реанимация (ОРИТ)"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.5.sp, letterSpacing = (-0.3).sp),
                                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                val subtitleText = when (currentSection) {
                                    AppSection.VN_CALC -> ""
                                    AppSection.ORDER_1657 -> "Ориентировочные сроки ВН • $count1657"
                                    AppSection.VN_MEMO -> "Правила оформления ВН и ВКК"
                                    AppSection.ORDER_1201 -> "Динамическое наблюдение • $count1201"
                                    AppSection.FAVORITES -> "Сохранённые записи • ${AppSettings.favoriteKeys.size}"
                                    AppSection.ONCO_389 -> "Скрининг • Диагностический минимум"
                                    AppSection.ANTIBIOTICS -> {
                                        val abxVer = VnCalculatorEngine.antibioticsDb?.version.orEmpty()
                                        val verPart = if (abxVer.isNotBlank()) " • v$abxVer" else ""
                                        val subTitle = when (abxSubMode) {
                                            AbxSubMode.PAP -> "Периоперационная антибиотикопрофилактика"
                                            AbxSubMode.RULES -> "Справка: правила назначения и препараты резерва"
                                            else -> "Эмпирическая терапия по нозологиям"
                                        }
                                        "$subTitle$verPart"
                                    }
                                    AppSection.DOSE_CALC -> "CKD-EPI 2021, ОПП и подбор доз препаратов"
                                    AppSection.VTE_SCALES -> "${VnCalculatorEngine.medicalCalculatorsDb?.formulas?.size ?: 89} расчётов и шкал"
                                    AppSection.VTE_ANTICOAG -> when (vteAnticoagMode) {
                                        VteSubMode.PERIOP -> "Периоперационная отмена и мост-терапия"
                                        else -> "Расчёт доз НМГ и ПОАК с учётом СКФ"
                                    }
                                    AppSection.CLINICAL_PROTOCOLS -> "МЗ РБ • по специальностям • ${clinicalProtocolsState.totalProtocolCount}"
                                    AppSection.ANESTHESIOLOGY -> "Предоперационный осмотр и чек-листы"
                                    AppSection.ICU_RESUSCITATION -> "Интенсивная терапия и критические состояния"
                                }
                                if (subtitleText.isNotBlank()) {
                                    Text(
                                        text = subtitleText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            if (currentSection == AppSection.ANTIBIOTICS) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (showAbxBuilder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showAbxBuilder = !showAbxBuilder }
                                ) {
                                    Text(
                                        text = if (showAbxBuilder) "Закрыть" else "Подбор",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = if (showAbxBuilder) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            if (currentSection == AppSection.CLINICAL_PROTOCOLS && clinicalProtocolsState.openedProtocol == null) {
                                val protoFavCount = remember(AppSettings.favoriteKeys.toList()) {
                                    AppSettings.favoriteKeys.count { it.startsWith("clinical_proto_") }
                                }
                                val isFavActive = clinicalProtocolsState.showFavoritesOnly
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isFavActive) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    },
                                    border = if (isFavActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            clinicalProtocolsState.showFavoritesOnly = !isFavActive
                                            if (clinicalProtocolsState.showFavoritesOnly) {
                                                clinicalProtocolsState.selectedSpecialty = null
                                            }
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = "Избранные протоколы",
                                            tint = if (isFavActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (protoFavCount > 0) {
                                            Text(
                                                text = "$protoFavCount",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isFavActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            if (currentSection == AppSection.VN_CALC || currentSection == AppSection.ORDER_1657) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { currentSection = AppSection.VN_MEMO }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_sec_vn_memo),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Памятка ВН",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, titleContentColor = MaterialTheme.colorScheme.onSurface)
                    )
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            ) { paddingValues ->
                val animMode = AppSettings.animationMode
                var ocrFabVisible by remember { mutableStateOf(true) }

                LaunchedEffect(currentSection) { ocrFabVisible = true }

                val ocrNestedScroll = remember {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (available.y < -12f) ocrFabVisible = false
                            else if (available.y > 8f) ocrFabVisible = true
                            return Offset.Zero
                        }
                    }
                }

                val showOcrFabOnSection = AppSettings.showOcrScannerFab &&
                    currentSection in setOf(
                        AppSection.VTE_SCALES,
                        AppSection.DOSE_CALC,
                        AppSection.ANTIBIOTICS,
                        AppSection.ANESTHESIOLOGY,
                        AppSection.ICU_RESUSCITATION,
                        AppSection.VTE_ANTICOAG,
                        AppSection.ONCO_389
                    )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(ocrNestedScroll)
                        .padding(
                            top = paddingValues.calculateTopPadding(),
                            bottom = if (isProtocolFullscreenActive) navBarInset else collapsedHeight
                        )
                ) {
                    val renderSection: @Composable (AppSection) -> Unit = { sec ->
                        SectionContent(
                            section = sec,
                            isMultiPeriodMode = isMultiPeriodMode,
                            onMultiPeriodModeChange = { isMultiPeriodMode = it },
                            vnCalcState = vnCalcState,
                            doseCalcState = doseCalcState,
                            vteUiState = vteUiState,
                            medCalcState = medCalcState,
                            icuQuickState = icuQuickState,
                            sharedIndicatorsState = sharedIndicatorsState,
                            clinicalProtocolsState = clinicalProtocolsState,
                            abxSubMode = abxSubMode,
                            onAbxSubModeChange = { abxSubMode = it },
                            vteAnticoagMode = vteAnticoagMode,
                            onVteAnticoagModeChange = { vteAnticoagMode = it },
                            active1657Ref = active1657Ref,
                            onDismiss1657Ref = { active1657Ref = null },
                            onCompare1657InCalc = { ref ->
                                active1657Ref = ref
                                navigateToSection(AppSection.VN_CALC)
                            },
                            search1657Query = search1657Query,
                            onSearch1657QueryChange = { search1657Query = it },
                            searchVnMemoQuery = searchVnMemoQuery,
                            onSearchVnMemoQueryChange = { searchVnMemoQuery = it },
                            search1201Query = search1201Query,
                            onSearch1201QueryChange = { search1201Query = it },
                            searchOncoQuery = searchOncoQuery,
                            onSearchOncoQueryChange = { searchOncoQuery = it },
                            searchAbxQuery = searchAbxQuery,
                            onSearchAbxQueryChange = { searchAbxQuery = it },
                            onOpenRulesWithQuery = { q ->
                                searchAbxQuery = q
                                abxSubMode = AbxSubMode.RULES
                                navigateToSection(AppSection.ANTIBIOTICS)
                            },
                            expanded1201Key = expanded1201Key,
                            onExpanded1201KeyChange = { expanded1201Key = it },
                            onCount1657Change = { count1657 = it },
                            onCount1201Change = { count1201 = it },
                            onNavigateTo1657 = {
                                search1657Query = it
                                navigateToSection(AppSection.ORDER_1657)
                            },
                            onOpenHasBled = {
                                medCalcState.closeSubScreen()
                                medCalcState.activeCalculatorId = "has_bled_score"
                                navigateToSection(AppSection.VTE_SCALES)
                            },
                            onOpenClinicalProtocols = { q ->
                                clinicalProtocolsState.openedProtocol = null
                                clinicalProtocolsState.showFavoritesOnly = false
                                clinicalProtocolsState.selectedSpecialty = null
                                clinicalProtocolsState.searchQuery = q
                                navigateToSection(AppSection.CLINICAL_PROTOCOLS)
                            },
                            onOpenProtocolById = { pid ->
                                scope.launch {
                                    val repo = ClinicalProtocolsRepository(context)
                                    val summary = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        runCatching { repo.getProtocolSummary(pid) }.getOrNull()
                                    }
                                    if (summary != null) {
                                        clinicalProtocolsState.openedProtocol = summary
                                        returnToSection = currentSection
                                        navigateToSection(AppSection.CLINICAL_PROTOCOLS)
                                    }
                                }
                            },
                            onOpenCalculatorById = { calcId ->
                                medCalcState.closeSubScreen()
                                medCalcState.activeCalculatorId = calcId
                                returnToSection = currentSection
                                navigateToSection(AppSection.VTE_SCALES)
                            },
                            airResetToken = airResetToken,
                            showAbxBuilder = showAbxBuilder,
                            onShowAbxBuilderChange = { showAbxBuilder = it },
                            onOpenDoseCalc = {
                                showAbxBuilder = false
                                navigateToSection(AppSection.DOSE_CALC)
                            },
                            onOpen1201 = { q ->
                                search1201Query = q
                                returnToSection = currentSection
                                navigateToSection(AppSection.ORDER_1201)
                            },
                            onOpenAntibiotic = { q ->
                                searchAbxQuery = q
                                abxSubMode = AbxSubMode.NOSOLOGIES
                                returnToSection = currentSection
                                navigateToSection(AppSection.ANTIBIOTICS)
                            },
                            onOpen1657FromFavorites = { q ->
                                search1657Query = q
                                returnToSection = currentSection
                                navigateToSection(AppSection.ORDER_1657)
                            },
                            onReturnToFavorites = returnToSection?.let { backSec ->
                                {
                                    returnToSection = null
                                    if (sectionHistory.lastOrNull() == backSec) sectionHistory.removeAt(sectionHistory.lastIndex)
                                    currentSection = backSec
                                }
                            }
                        )
                    }
                    if (animMode == AnimationMode.SMOOTH) {
                        Crossfade(targetState = currentSection, animationSpec = tween(durationMillis = 220), label = "section_crossfade") { sec ->
                            renderSection(sec)
                        }
                    } else {
                        renderSection(currentSection)
                    }

                    // Плавающая кнопка оффлайн OCR-сканера (короткое нажатие — камера, долгое — галерея)
                    AnimatedVisibility(
                        visible = showOcrFabOnSection && ocrFabVisible && panelProgress.value < 0.05f,
                        enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.8f),
                        exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.8f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 14.dp)
                    ) {
                        @OptIn(ExperimentalFoundationApi::class)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = { startOcrCapture() },
                                    onLongClick = { ocrGalleryLauncher.launch("image/*") }
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Сканер анализов и текста (долгое нажатие — галерея)",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Подсказка о свайпе вверх при запуске
                    AnimatedVisibility(
                        visible = showSwipeHint && AppSettings.hasChosenWorkProfile && panelProgress.value < 0.05f,
                        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 2 },
                        exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp, start = 16.dp, end = 16.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shadowElevation = 5.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    showSwipeHint = false
                                    animatePanelTo(1f)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Потяните нижнюю панель вверх — все разделы",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Единая вытягиваемая нижняя панель: поднимается сама, вслед за ней тянутся все разделы
            if (!isProtocolFullscreenActive) {
                UnifiedSwipeableBottomPanel(
                    panelProgress = panelProgress,
                    collapsedHeight = collapsedHeight,
                    expandedHeight = expandedHeight,
                    currentSection = currentSection,
                    pinnedSections = pinnedSections,
                    onAnimateTo = { target ->
                        if (target > 0f) showSwipeHint = false
                        animatePanelTo(target)
                    },
                    onSelectSection = { sec ->
                        if (sec == currentSection) {
                            when (sec) {
                                AppSection.VTE_SCALES -> medCalcState.clearToRoot()
                                AppSection.CLINICAL_PROTOCOLS -> {
                                    clinicalProtocolsState.isProtocolFullscreen = false
                                    clinicalProtocolsState.openedProtocol = null
                                    clinicalProtocolsState.selectedSpecialty = null
                                    clinicalProtocolsState.searchQuery = ""
                                    clinicalProtocolsState.showFavoritesOnly = false
                                }
                                AppSection.ANTIBIOTICS -> {
                                    showAbxBuilder = false
                                    searchAbxQuery = ""
                                    abxSubMode = AbxSubMode.NOSOLOGIES
                                }
                                AppSection.ORDER_1657 -> search1657Query = ""
                                AppSection.VN_MEMO -> searchVnMemoQuery = ""
                                AppSection.ORDER_1201 -> {
                                    expanded1201Key = null
                                    search1201Query = ""
                                }
                                AppSection.ONCO_389 -> searchOncoQuery = ""
                                AppSection.VTE_ANTICOAG -> {
                                    vteUiState.periopSearch = ""
                                    vteAnticoagMode = VteSubMode.DOSES
                                }
                                AppSection.ANESTHESIOLOGY, AppSection.ICU_RESUSCITATION -> airResetToken++
                                else -> {}
                            }
                        }
                        returnToSection = null
                        navigateToSection(sec)
                        showSwipeHint = false
                        if (panelProgress.value > 0f) animatePanelTo(0f)
                    },
                    onUpdatePinnedSections = { updated ->
                        AppSettings.applyPinnedSections(context, updated)
                    },
                    onOpenSettings = {
                        animatePanelTo(0f)
                        scope.launch { drawerState.open() }
                    }
                )
            }

            // Полноэкранный слой обрезки OCR поверх верхней и нижней панелей (гарантирует отступы от системной навигации)
            ocrCropBitmap?.let { bmp ->
                OcrCropDialog(
                    bitmap = bmp,
                    queuedPages = ocrQueuedPages,
                    onAddPageCamera = { cropped ->
                        ocrQueuedPages.add(cropped)
                        ocrCropBitmap = null
                        startOcrCapture()
                    },
                    onAddPageGallery = { cropped ->
                        ocrQueuedPages.add(cropped)
                        ocrCropBitmap = null
                        ocrGalleryLauncher.launch("image/*")
                    },
                    onRemoveQueuedPage = { idx ->
                        if (idx in ocrQueuedPages.indices) {
                            ocrQueuedPages.removeAt(idx).recycle()
                        }
                    },
                    onRotate = { ocrCropBitmap = rotateBitmap90(bmp) },
                    onPickGallery = {
                        ocrCropBitmap = null
                        ocrGalleryLauncher.launch("image/*")
                    },
                    onCancel = {
                        ocrCropBitmap = null
                        ocrQueuedPages.forEach { it.recycle() }
                        ocrQueuedPages.clear()
                    },
                    onRecognize = { cropped ->
                        val allPages = ocrQueuedPages.toList() + cropped
                        ocrQueuedPages.clear()
                        ocrCropBitmap = null
                        ocrProcessing = true
                        scope.launch {
                            val pageTexts = mutableListOf<String>()
                            var lastNote = ""
                            allPages.forEachIndexed { idx, page ->
                                ocrProgressNote = if (allPages.size > 1) {
                                    "Страница ${idx + 1} из ${allPages.size} · PaddleOCR v5"
                                } else {
                                    "Локально · PaddleOCR v5"
                                }
                                val (t, note) = runCatching { PaddleOcrEngine.recognizeBitmap(context, page) }
                                    .getOrElse { "" to "PaddleOCR ошибка: ${it.localizedMessage ?: it.javaClass.simpleName}" }
                                page.recycle()
                                if (t.isNotBlank()) pageTexts.add(t.trim())
                                lastNote = note
                            }
                            val combinedText = if (allPages.size == 1) {
                                pageTexts.firstOrNull().orEmpty()
                            } else {
                                pageTexts.mapIndexed { i, t -> "--- Страница ${i + 1} ---\n\n$t" }.joinToString("\n\n")
                            }
                            val finalNote = if (allPages.size > 1) "PaddleOCR v5 • ${allPages.size} стр." else lastNote
                            ocrProcessing = false
                            ocrParseResult = parseOcrLabText(
                                combinedText,
                                VnCalculatorEngine.medicalCalculatorsDb?.sharedIndicators ?: emptyMap()
                            ).copy(engineNote = finalNote)
                        }
                    }
                )
            }

            if (ocrProcessing) {
                Dialog(onDismissRequest = {}) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.8.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Распознавание…",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    ocrProgressNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            ocrParseResult?.let { res ->
                OcrResultDialog(
                    parseResult = res,
                    sharedIndicatorsState = sharedIndicatorsState,
                    doseCalcState = doseCalcState,
                    cardScale = AppSettings.cardFontSize.cardTextScaleFactor,
                    onRescanCamera = {
                        ocrParseResult = null
                        startOcrCapture()
                    },
                    onPickGallery = {
                        ocrParseResult = null
                        ocrGalleryLauncher.launch("image/*")
                    },
                    onDismiss = { ocrParseResult = null }
                )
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
private fun UnifiedSwipeableBottomPanel(
    panelProgress: Animatable<Float, *>,
    collapsedHeight: androidx.compose.ui.unit.Dp,
    expandedHeight: androidx.compose.ui.unit.Dp,
    currentSection: AppSection,
    pinnedSections: List<AppSection>,
    onAnimateTo: (Float) -> Unit,
    onSelectSection: (AppSection) -> Unit,
    onUpdatePinnedSections: (List<AppSection>) -> Unit,
    onOpenSettings: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val progress = panelProgress.value
    val isExpanded = progress > 0.35f
    val maxTravelPx = with(density) { (expandedHeight - collapsedHeight).toPx() }.coerceAtLeast(1f)

    // Drag-and-drop состояние для перемещения кнопок в/из нижней панели
    var draggedSection by remember { mutableStateOf<AppSection?>(null) }
    var dragFromPinnedIndex by remember { mutableStateOf<Int?>(null) }
    var dragPointerRoot by remember { mutableStateOf(Offset.Zero) }
    var overlayRootOffset by remember { mutableStateOf(Offset.Zero) }
    val slotBounds = remember { mutableStateMapOf<Int, Rect>() }
    val gridCardBounds = remember { mutableStateMapOf<AppSection, Rect>() }
    var gridBounds by remember { mutableStateOf<Rect?>(null) }
    var hoveredSlotIndex by remember { mutableStateOf<Int?>(null) }
    var hoveredGridSection by remember { mutableStateOf<AppSection?>(null) }
    var dragStartProgress by remember { mutableFloatStateOf(0f) }
    var infoDialogSection by remember { mutableStateOf<AppSection?>(null) }
    val panelContext = androidx.compose.ui.platform.LocalContext.current

    if (infoDialogSection != null) {
        val info = infoDialogSection!!
        AlertDialog(
            onDismissRequest = { infoDialogSection = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                                SectionIcon(section = info, selected = true)
                            }
                        }
                    }
                    Text(info.title, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = info.overview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Возможности:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        info.features.forEach { feat ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text("• ", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(feat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Нормативная база:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = info.legalBasis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        infoDialogSection = null
                        onSelectSection(info)
                    }
                ) {
                    Text("Открыть раздел")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val canDisable = AppSection.entries.count { AppSettings.isSectionEnabled(it) } > 1
                    TextButton(
                        enabled = canDisable,
                        onClick = {
                            AppSettings.setSectionEnabled(panelContext, info, false)
                            infoDialogSection = null
                        }
                    ) {
                        Text("Отключить экран", color = if (canDisable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { infoDialogSection = null }) {
                        Text("Закрыть")
                    }
                }
            }
        )
    }

    LaunchedEffect(isExpanded) {
        if (!isExpanded) {
            draggedSection = null
            dragFromPinnedIndex = null
            hoveredSlotIndex = null
        }
    }

    val finishDrag: () -> Unit = {
        val dragged = draggedSection
        if (dragged != null) {
            val dropPos = dragPointerRoot
            val targetSlot = slotBounds.entries.firstOrNull { (_, rect) -> rect.contains(dropPos) }?.key
            val fromIdx = dragFromPinnedIndex
            val updated = pinnedSections.toMutableList()
            when {
                targetSlot != null -> {
                    if (fromIdx != null) {
                        val safeTarget = targetSlot.coerceIn(0, updated.lastIndex)
                        if (fromIdx in updated.indices && safeTarget != fromIdx) {
                            val item = updated.removeAt(fromIdx)
                            updated.add(safeTarget, item)
                            onUpdatePinnedSections(updated)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    } else {
                        val existingIdx = updated.indexOf(dragged)
                        if (existingIdx >= 0) {
                            val safeTarget = targetSlot.coerceIn(0, updated.lastIndex)
                            updated.removeAt(existingIdx)
                            updated.add(safeTarget, dragged)
                        } else if (targetSlot < updated.size) {
                            updated[targetSlot] = dragged
                        } else if (updated.size < 4) {
                            updated.add(dragged)
                        }
                        onUpdatePinnedSections(updated)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                fromIdx != null && gridBounds?.contains(dropPos) == true -> {
                    if (updated.size > 1 && fromIdx in updated.indices) {
                        updated.removeAt(fromIdx)
                        onUpdatePinnedSections(updated)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                fromIdx == null -> {
                    val targetSec = gridCardBounds.entries.firstOrNull { (s, r) -> s != dragged && r.contains(dropPos) }?.key
                    if (targetSec != null) {
                        val order = AppSettings.sectionOrder.toMutableList()
                        val fromOrder = order.indexOf(dragged)
                        val toOrder = order.indexOf(targetSec)
                        if (fromOrder >= 0 && toOrder >= 0 && fromOrder != toOrder) {
                            val item = order.removeAt(fromOrder)
                            order.add(toOrder, item)
                            AppSettings.updateSectionOrder(panelContext, order)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                }
            }
        }
        draggedSection = null
        dragFromPinnedIndex = null
        hoveredSlotIndex = null
        hoveredGridSection = null
    }

    val verticalSwipeModifier = Modifier.pointerInput(maxTravelPx) {
        detectVerticalDragGestures(
            onDragStart = {
                dragStartProgress = panelProgress.value
            },
            onDragEnd = {
                val cur = panelProgress.value
                val delta = cur - dragStartProgress
                val target = when {
                    delta > 0.06f -> 1f
                    delta < -0.06f -> 0f
                    cur >= 0.45f -> 1f
                    else -> 0f
                }
                onAnimateTo(target)
            },
            onDragCancel = {
                onAnimateTo(if (panelProgress.value >= 0.45f) 1f else 0f)
            },
            onVerticalDrag = { _, dragAmount ->
                scope.launch {
                    val next = (panelProgress.value - (dragAmount * 1.6f) / maxTravelPx).coerceIn(0f, 1f)
                    panelProgress.snapTo(next)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayRootOffset = it.boundsInRoot().topLeft }
    ) {
        // Плавное затемнение фона пропорционально вытягиванию панели
        if (progress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f * progress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onAnimateTo(0f) }
                    )
            )
        }

        // Единая физическая нижняя панель, которая сама поднимается вверх, а вслед за ней тянутся разделы
        val topCorner = (22f * progress).dp
        val isDarkDockSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val dockSurfaceColor = if (isDarkDockSurface) {
            lerp(Color(0xFF141B23), MaterialTheme.colorScheme.primary, 0.11f)
        } else {
            lerp(Color(0xFFF3F6FA), MaterialTheme.colorScheme.primary, 0.09f)
        }
        Surface(
            shape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner),
            color = dockSurfaceColor,
            tonalElevation = 0.dp,
            shadowElevation = (12f * progress).dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(expandedHeight)
                .offset { IntOffset(0, ((1f - progress) * maxTravelPx).roundToInt()) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // Верхняя часть: ручка + сама нижняя панель с закреплёнными кнопками (всегда видна)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(verticalSwipeModifier)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onAnimateTo(if (isExpanded) 0f else 1f) }
                            .padding(top = 8.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }

                    // Сами кнопки нижней панели (в раскрытом виде также принимают перетаскивание)
                    val slotCount = if (isExpanded) 4 else pinnedSections.size.coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(horizontal = if (isExpanded) 12.dp else 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (isExpanded) 6.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        (0 until slotCount).forEach { slotIdx ->
                            val slotSec = pinnedSections.getOrNull(slotIdx)
                            val isSelected = slotSec != null && currentSection == slotSec
                            val isHovered = hoveredSlotIndex == slotIdx
                            val isBeingDragged = slotSec != null && draggedSection == slotSec && dragFromPinnedIndex == slotIdx
                            var slotRect by remember(slotIdx) { mutableStateOf(Rect.Zero) }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer { alpha = if (isBeingDragged) 0.3f else 1f }
                                    .onGloballyPositioned { coords ->
                                        slotRect = coords.boundsInRoot()
                                        slotBounds[slotIdx] = slotRect
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            isHovered -> MaterialTheme.colorScheme.primaryContainer
                                            isExpanded && slotSec == null -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (slotSec != null) {
                                            Modifier
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) { onSelectSection(slotSec) }
                                                .then(
                                                    if (isExpanded) {
                                                        Modifier.pointerInput(slotSec, slotIdx) {
                                                            detectDragGesturesAfterLongPress(
                                                                onDragStart = { localOffset ->
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    draggedSection = slotSec
                                                                    dragFromPinnedIndex = slotIdx
                                                                    dragPointerRoot = slotRect.topLeft + localOffset
                                                                },
                                                                onDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    dragPointerRoot += dragAmount
                                                                    hoveredSlotIndex = slotBounds.entries.firstOrNull { (_, r) -> r.contains(dragPointerRoot) }?.key
                                                                },
                                                                onDragEnd = { finishDrag() },
                                                                onDragCancel = { finishDrag() }
                                                            )
                                                        }
                                                    } else Modifier
                                                )
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (slotSec != null) {
                                    val animatedTileBg by androidx.compose.animation.animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        animationSpec = tween(durationMillis = 220),
                                        label = "dock_tile_bg"
                                    )
                                    val animatedIconTint by androidx.compose.animation.animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        animationSpec = tween(durationMillis = 220),
                                        label = "dock_icon_tint"
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(42.dp)
                                                .height(30.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(animatedTileBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CompositionLocalProvider(LocalContentColor provides animatedIconTint) {
                                                SectionIcon(section = slotSec, selected = isSelected)
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = slotSec.shortLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "+ Слот",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Содержимое, которое плавно тянется вслед за нижней панелью
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = (progress * 1.4f).coerceIn(0f, 1f) }
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(verticalSwipeModifier)
                            .padding(start = 16.dp, end = 10.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Все разделы",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Нажмите — открыть • Удерживайте и перетащите наверх — в нижнюю панель",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Настройки",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Сетка всех 10 разделов
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { gridBounds = it.boundsInRoot() }
                            .verticalScroll(rememberScrollState())
                            .padding(start = 14.dp, end = 14.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val visibleSections = AppSettings.sectionOrder.filter { AppSettings.isSectionEnabled(it) }
                        visibleSections.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { sec ->
                                    val isCurrent = currentSection == sec
                                    val isPinned = sec in pinnedSections
                                    val isBeingDragged = draggedSection == sec && dragFromPinnedIndex == null
                                    val isHoveredGrid = hoveredGridSection == sec && draggedSection != sec
                                    var cardRect by remember(sec) { mutableStateOf(Rect.Zero) }
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = when {
                                            isHoveredGrid -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                            isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            else -> MaterialTheme.colorScheme.surface
                                        },
                                        tonalElevation = if (isCurrent) 2.dp else 1.dp,
                                        border = BorderStroke(
                                            if (isCurrent || isHoveredGrid) 1.5.dp else 1.dp,
                                            if (isCurrent || isHoveredGrid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .graphicsLayer { alpha = if (isBeingDragged) 0.35f else 1f }
                                            .onGloballyPositioned {
                                                cardRect = it.boundsInRoot()
                                                gridCardBounds[sec] = cardRect
                                            }
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { onSelectSection(sec) }
                                            .pointerInput(sec) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { localOffset ->
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        draggedSection = sec
                                                        dragFromPinnedIndex = null
                                                        dragPointerRoot = cardRect.topLeft + localOffset
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragPointerRoot += dragAmount
                                                        hoveredSlotIndex = slotBounds.entries.firstOrNull { (_, r) -> r.contains(dragPointerRoot) }?.key
                                                        hoveredGridSection = gridCardBounds.entries.firstOrNull { (s, r) -> s != sec && r.contains(dragPointerRoot) }?.key
                                                    },
                                                    onDragEnd = { finishDrag() },
                                                    onDragCancel = { finishDrag() }
                                                )
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        CompositionLocalProvider(
                                                            LocalContentColor provides if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                                        ) {
                                                            SectionIcon(section = sec, selected = isCurrent)
                                                        }
                                                    }
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (isPinned) {
                                                        Surface(
                                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                                            shape = RoundedCornerShape(6.dp)
                                                        ) {
                                                            Text(
                                                                text = "В панели",
                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                                            )
                                                        }
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { infoDialogSection = sec }
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Info,
                                                                contentDescription = "О разделе ${sec.title}",
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = sec.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = sec.subtitle,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Плавающий превью-блок при перетаскивании карточки пальцем
        val activeDragged = draggedSection
        if (isExpanded && activeDragged != null) {
            val localPos = dragPointerRoot - overlayRootOffset
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (localPos.x - 160f).roundToInt(),
                            (localPos.y - 60f).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = 1.06f
                        scaleY = 1.06f
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) {
                        SectionIcon(section = activeDragged, selected = true)
                    }
                    Text(
                        text = activeDragged.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionIcon(section: AppSection, selected: Boolean) {
    val iconRes = when (section) {
        AppSection.VN_CALC -> R.drawable.ic_sec_vn_calc
        AppSection.ORDER_1657 -> R.drawable.ic_sec_order_1657
        AppSection.VN_MEMO -> R.drawable.ic_sec_vn_memo
        AppSection.ORDER_1201 -> R.drawable.ic_sec_order_1201
        AppSection.FAVORITES -> R.drawable.ic_sec_favorites
        AppSection.ONCO_389 -> R.drawable.ic_sec_onco_389
        AppSection.ANTIBIOTICS -> R.drawable.ic_sec_antibiotics
        AppSection.DOSE_CALC -> R.drawable.ic_sec_dose_calc
        AppSection.VTE_SCALES -> R.drawable.ic_sec_vte_scales
        AppSection.VTE_ANTICOAG -> R.drawable.ic_sec_vte_anticoag
        AppSection.CLINICAL_PROTOCOLS -> R.drawable.ic_sec_clinical_protocols
        AppSection.ANESTHESIOLOGY -> R.drawable.ic_sec_anesthesiology
        AppSection.ICU_RESUSCITATION -> R.drawable.ic_sec_icu
    }
    var wasSelected by remember(section) { mutableStateOf(selected) }
    val scale = remember(section) { Animatable(1f) }
    val rotation = remember(section) { Animatable(0f) }
    val offsetY = remember(section) { Animatable(0f) }
    LaunchedEffect(section, selected) {
        if (selected && !wasSelected && AppSettings.animationMode != AnimationMode.OFF) {
            when (section) {
                AppSection.FAVORITES -> {
                    launch {
                        scale.animateTo(
                            1f,
                            keyframes {
                                durationMillis = 360
                                1.24f at 110
                                0.96f at 230
                            }
                        )
                    }
                    launch {
                        rotation.snapTo(0f)
                        rotation.animateTo(
                            360f,
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                        )
                        rotation.snapTo(0f)
                    }
                }
                AppSection.VN_CALC -> {
                    launch { offsetY.snapTo(-5f); offsetY.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
                    launch { scale.snapTo(1.16f); scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
                }
                AppSection.ANTIBIOTICS -> {
                    launch {
                        rotation.animateTo(
                            0f,
                            keyframes {
                                durationMillis = 320
                                -18f at 80
                                11f at 180
                                -4f at 250
                            }
                        )
                    }
                    launch { scale.snapTo(1.16f); scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
                }
                AppSection.DOSE_CALC -> {
                    launch {
                        rotation.animateTo(
                            0f,
                            keyframes {
                                durationMillis = 340
                                -22f at 90
                                16f at 200
                                -5f at 270
                            }
                        )
                    }
                    launch { scale.snapTo(1.14f); scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
                }
                AppSection.VTE_SCALES -> {
                    launch {
                        rotation.animateTo(
                            0f,
                            keyframes {
                                durationMillis = 360
                                -14f at 75
                                12f at 165
                                -6f at 255
                            }
                        )
                    }
                    launch { scale.snapTo(1.12f); scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
                }
                AppSection.VTE_ANTICOAG -> {
                    launch {
                        offsetY.animateTo(
                            0f,
                            keyframes {
                                durationMillis = 320
                                -5f at 90
                                2.5f at 200
                            }
                        )
                    }
                    launch { scale.snapTo(1.18f); scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
                }
                AppSection.ONCO_389 -> {
                    launch {
                        scale.animateTo(
                            1f,
                            keyframes {
                                durationMillis = 380
                                1.2f at 85
                                0.94f at 170
                                1.11f at 255
                            }
                        )
                    }
                }
                AppSection.ORDER_1657,
                AppSection.VN_MEMO,
                AppSection.ORDER_1201,
                AppSection.CLINICAL_PROTOCOLS,
                AppSection.ANESTHESIOLOGY,
                AppSection.ICU_RESUSCITATION -> {
                    launch {
                        rotation.animateTo(
                            0f,
                            keyframes {
                                durationMillis = 300
                                -11f at 80
                                6f at 190
                            }
                        )
                    }
                    launch { scale.snapTo(1.13f); scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
                }
            }
        }
        wasSelected = selected
    }
    Icon(
        painter = painterResource(id = iconRes),
        contentDescription = null,
        modifier = Modifier
            .size(if (selected) 23.dp else 22.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = rotation.value
                translationY = offsetY.value * density
            }
    )
}

@Composable
private fun SectionContent(
    section: AppSection,
    isMultiPeriodMode: Boolean,
    onMultiPeriodModeChange: (Boolean) -> Unit,
    vnCalcState: VnCalculatorUiState,
    doseCalcState: DoseCalculatorUiState,
    vteUiState: VteUiState,
    medCalcState: MedicalCalculatorsUiState,
    icuQuickState: IcuQuickInputUiState = remember { IcuQuickInputUiState() },
    sharedIndicatorsState: SharedIndicatorsState = remember { SharedIndicatorsState() },
    clinicalProtocolsState: ClinicalProtocolsUiState,
    abxSubMode: AbxSubMode,
    onAbxSubModeChange: (AbxSubMode) -> Unit,
    vteAnticoagMode: VteSubMode,
    onVteAnticoagModeChange: (VteSubMode) -> Unit,
    active1657Ref: Order1657Reference?,
    onDismiss1657Ref: () -> Unit,
    onCompare1657InCalc: (Order1657Reference) -> Unit,
    search1657Query: String,
    onSearch1657QueryChange: (String) -> Unit,
    searchVnMemoQuery: String,
    onSearchVnMemoQueryChange: (String) -> Unit,
    search1201Query: String,
    onSearch1201QueryChange: (String) -> Unit,
    searchOncoQuery: String,
    onSearchOncoQueryChange: (String) -> Unit,
    searchAbxQuery: String,
    onSearchAbxQueryChange: (String) -> Unit,
    onOpenRulesWithQuery: (String) -> Unit,
    expanded1201Key: String?,
    onExpanded1201KeyChange: (String?) -> Unit,
    onCount1657Change: (Int) -> Unit,
    onCount1201Change: (Int) -> Unit,
    onNavigateTo1657: (String) -> Unit,
    onOpenHasBled: () -> Unit,
    onOpenClinicalProtocols: (String) -> Unit = {},
    onOpenProtocolById: (String) -> Unit = {},
    onOpenCalculatorById: (String) -> Unit = {},
    onOpen1201: (String) -> Unit = {},
    onOpenAntibiotic: (String) -> Unit = {},
    onOpen1657FromFavorites: (String) -> Unit = {},
    airResetToken: Int = 0,
    showAbxBuilder: Boolean = false,
    onShowAbxBuilderChange: (Boolean) -> Unit = {},
    onOpenDoseCalc: () -> Unit = {},
    onReturnToFavorites: (() -> Unit)? = null
) {
    val cardScale = AppSettings.cardFontSize.cardTextScaleFactor
    when (section) {
        AppSection.VN_CALC -> CombinedCalculatorAndVkkTab(
            isMultiPeriodMode = isMultiPeriodMode,
            onMultiPeriodModeChange = onMultiPeriodModeChange,
            order1657Ref = active1657Ref,
            onDismiss1657Ref = onDismiss1657Ref,
            state = vnCalcState
        )
        AppSection.ORDER_1657 -> Directory1657Tab(
            searchQuery = search1657Query,
            onSearchQueryChange = onSearch1657QueryChange,
            onFilteredCountChange = onCount1657Change,
            onCompareInCalculator = onCompare1657InCalc
        )
        AppSection.VN_MEMO -> VnMemoVkkScreen(
            searchQuery = searchVnMemoQuery,
            onSearchQueryChange = onSearchVnMemoQueryChange
        )
        AppSection.ORDER_1201 -> Dispensary1201Tab(
            searchQuery = search1201Query,
            onSearchQueryChange = onSearch1201QueryChange,
            expandedKey = expanded1201Key,
            onExpandedKeyChange = onExpanded1201KeyChange,
            onFilteredCountChange = onCount1201Change,
            onNavigateTo1657 = onNavigateTo1657
        )
        AppSection.FAVORITES -> FavoritesScreen(
            onOpenProtocol = onOpenProtocolById,
            onOpenCalculator = onOpenCalculatorById,
            onOpen1657 = onOpen1657FromFavorites,
            onOpen1201 = onOpen1201,
            onOpenAntibiotic = onOpenAntibiotic
        )
        AppSection.ONCO_389 -> Onco389Screen(
            searchQuery = searchOncoQuery,
            onSearchQueryChange = onSearchOncoQueryChange,
            onOpenCalculator = onOpenCalculatorById
        )
        AppSection.ANTIBIOTICS -> {
            if (showAbxBuilder) {
                AntibioticBuilderScreen(
                    doseCalcState = doseCalcState,
                    cardScale = cardScale,
                    onClose = { onShowAbxBuilderChange(false) },
                    onOpenDoseCalc = onOpenDoseCalc
                )
            } else {
            val activeMode = if (abxSubMode == AbxSubMode.DOSES) AbxSubMode.NOSOLOGIES else abxSubMode
            val abxModes = listOf(AbxSubMode.NOSOLOGIES, AbxSubMode.PAP, AbxSubMode.RULES)
            val abxPagerState = rememberPagerState(
                initialPage = abxModes.indexOf(activeMode).coerceAtLeast(0),
                pageCount = { abxModes.size }
            )
            val abxScope = rememberCoroutineScope()
            LaunchedEffect(abxPagerState.currentPage) {
                val target = abxModes[abxPagerState.currentPage]
                if (activeMode != target) onAbxSubModeChange(target)
            }
            LaunchedEffect(activeMode) {
                val idx = abxModes.indexOf(activeMode).coerceAtLeast(0)
                if (abxPagerState.currentPage != idx) {
                    if (AppSettings.animationMode == AnimationMode.OFF) abxPagerState.scrollToPage(idx)
                    else abxPagerState.animateScrollToPage(idx)
                }
            }
            Column(modifier = Modifier.fillMaxSize()) {
                ClinicalSegmentedTrack(
                    options = listOf("Нозологии", "Профилактика", "Справка"),
                    selectedIndex = abxPagerState.currentPage,
                    pagerPosition = abxPagerState.currentPage + abxPagerState.currentPageOffsetFraction,
                    onSelect = { idx ->
                        abxScope.launch {
                            if (AppSettings.animationMode == AnimationMode.OFF) abxPagerState.scrollToPage(idx)
                            else abxPagerState.animateScrollToPage(idx)
                        }
                    },
                    cardScale = cardScale,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
                )
                HorizontalPager(
                    state = abxPagerState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) { page ->
                    AntibioticsTab(
                        searchQuery = searchAbxQuery,
                        onSearchQueryChange = onSearchAbxQueryChange,
                        subMode = abxModes[page],
                        onOpenRulesWithQuery = onOpenRulesWithQuery,
                        onOpenClinicalProtocols = onOpenClinicalProtocols,
                        doseCalcState = doseCalcState
                    )
                }
            }
            }
        }
        AppSection.DOSE_CALC -> AntibioticsTab(
            searchQuery = searchAbxQuery,
            onSearchQueryChange = onSearchAbxQueryChange,
            subMode = AbxSubMode.DOSES,
            onOpenRulesWithQuery = onOpenRulesWithQuery,
            doseCalcState = doseCalcState
        )
        AppSection.VTE_SCALES -> MedicalCalculatorsHubScreen(
            state = medCalcState,
            vteState = vteUiState,
            doseCalcState = doseCalcState,
            sharedState = sharedIndicatorsState,
            onReturnToFavorites = onReturnToFavorites
        )
        AppSection.VTE_ANTICOAG -> {
            val vteModes = listOf(VteSubMode.DOSES, VteSubMode.PERIOP, VteSubMode.SCALES)
            val vtePagerState = rememberPagerState(
                initialPage = vteModes.indexOf(vteAnticoagMode).coerceAtLeast(0),
                pageCount = { vteModes.size }
            )
            val vteScope = rememberCoroutineScope()
            LaunchedEffect(vtePagerState.currentPage) {
                val target = vteModes[vtePagerState.currentPage]
                if (vteAnticoagMode != target) onVteAnticoagModeChange(target)
            }
            LaunchedEffect(vteAnticoagMode) {
                val idx = vteModes.indexOf(vteAnticoagMode).coerceAtLeast(0)
                if (vtePagerState.currentPage != idx) {
                    if (AppSettings.animationMode == AnimationMode.OFF) vtePagerState.scrollToPage(idx)
                    else vtePagerState.animateScrollToPage(idx)
                }
            }
            Column(modifier = Modifier.fillMaxSize()) {
                ClinicalSegmentedTrack(
                    options = listOf("Дозы НМГ / ПОАК", "Отмена и мост", "Калькуляторы"),
                    selectedIndex = vtePagerState.currentPage,
                    pagerPosition = vtePagerState.currentPage + vtePagerState.currentPageOffsetFraction,
                    onSelect = { idx ->
                        vteScope.launch {
                            if (AppSettings.animationMode == AnimationMode.OFF) vtePagerState.scrollToPage(idx)
                            else vtePagerState.animateScrollToPage(idx)
                        }
                    },
                    cardScale = cardScale,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
                )
                HorizontalPager(
                    state = vtePagerState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) { page ->
                    val mode = vteModes[page]
                    if (mode == VteSubMode.SCALES) {
                        ProfileCalculatorsGrid(
                            calculatorIds = listOf(
                                "wells_dvt",
                                "caprini_vte_score",
                                "padua_vte_score",
                                "improve_bleeding_score",
                                "has_bled_score",
                                "cha2ds2_vasc",
                                "ufh_dosing_and_titration",
                                "anticoagulant_reversal_antidotes",
                                "four_ts_hit",
                                "revised_geneva_pe",
                                "pesi_spesi_pe"
                            ),
                            onOpenCalculator = onOpenCalculatorById,
                            cardScale = cardScale
                        )
                    } else {
                        VteAnticoagulantsTab(
                            subMode = mode,
                            vteState = vteUiState,
                            doseCalcState = doseCalcState,
                            onOpenHasBled = onOpenHasBled
                        )
                    }
                }
            }
        }
        AppSection.CLINICAL_PROTOCOLS -> ClinicalProtocolsScreen(
            state = clinicalProtocolsState,
            onReturnToFavorites = onReturnToFavorites
        )
        AppSection.ANESTHESIOLOGY -> AnesthesiologyScreen(
            resetToken = airResetToken,
            cardScale = cardScale,
            sharedState = sharedIndicatorsState,
            onOpenCalculator = onOpenCalculatorById,
            onOpenProtocolById = onOpenProtocolById
        )
        AppSection.ICU_RESUSCITATION -> IcuResuscitationScreen(
            resetToken = airResetToken,
            cardScale = cardScale,
            sharedState = sharedIndicatorsState,
            icuQuickState = icuQuickState,
            onOpenCalculator = onOpenCalculatorById,
            onOpenProtocolById = onOpenProtocolById
        )
    }
}

@Composable
private fun VteDropIcon(selected: Boolean) {
    val tint = LocalContentColor.current
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            cubicTo(w * 0.78f, h * 0.44f, w * 0.84f, h * 0.62f, w * 0.80f, h * 0.74f)
            cubicTo(w * 0.75f, h * 0.88f, w * 0.64f, h * 0.92f, w * 0.50f, h * 0.92f)
            cubicTo(w * 0.36f, h * 0.92f, w * 0.25f, h * 0.88f, w * 0.20f, h * 0.74f)
            cubicTo(w * 0.16f, h * 0.62f, w * 0.22f, h * 0.44f, w * 0.50f, h * 0.10f)
            close()
        }
        if (selected) {
            drawPath(path = path, color = tint, style = Fill)
        } else {
            drawPath(path = path, color = tint, style = Stroke(width = w * 0.085f, join = StrokeJoin.Round))
        }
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
