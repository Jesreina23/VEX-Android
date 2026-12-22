package com.jesreina.tasasbcv

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jesreina.tasasbcv.data.AppUpdateInfo
import com.jesreina.tasasbcv.data.AppUpdater
import com.jesreina.tasasbcv.data.FechaHistoricaResult
import com.jesreina.tasasbcv.data.HistorialDia
import com.jesreina.tasasbcv.data.TasasRepository
import com.jesreina.tasasbcv.data.TasasSnapshot
import com.jesreina.tasasbcv.data.Tendencia
import com.jesreina.tasasbcv.ui.MercadoTab
import com.jesreina.tasasbcv.ui.MercadoThemeTokens
import com.jesreina.tasasbcv.widget.WidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// --- Tipografía de estudio: Plus Jakarta Sans + JetBrains Mono ---
private val JakartaFont = FontFamily(
    Font(R.font.plus_jakarta_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_bold, FontWeight.Bold)
)

private val MonoFont = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
)

// --- Sistema de tokens visuales (Fintech Carbón Oscuro vs Editorial Papel Claro) ---
private data class VexPalette(
    val isLight: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val divider: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val brand: Color,
    val brandSoft: Color,
    val negative: Color,
    val negativeSoft: Color,
    val navBg: Color
)

private val DarkCarbonPalette = VexPalette(
    isLight = false,
    bg = Color(0xFF0C0C0E),
    surface = Color(0xFF141417),
    surfaceSubtle = Color(0xFF1B1B1F),
    divider = Color(0x12FFFFFF), // ~7% blanco hairline
    ink = Color(0xFFF5F5F7),
    muted = Color(0xFF94949E),
    faint = Color(0xFF5D5D66),
    brand = Color(0xFF10B981), // único color de marca: esmeralda sobrio
    brandSoft = Color(0x1F10B981),
    negative = Color(0xFFEF4444),
    negativeSoft = Color(0x1FEF4444),
    navBg = Color(0xFF0F0F12)
)

private val LightEditorialPalette = VexPalette(
    isLight = true,
    bg = Color(0xFFF6F5F1), // papel editorial cálido
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFECEAE3),
    divider = Color(0xFFE2DFD7),
    ink = Color(0xFF141416),
    muted = Color(0xFF66666E),
    faint = Color(0xFF9A9AA3),
    brand = Color(0xFF059669), // verde billete profundo
    brandSoft = Color(0x18059669),
    negative = Color(0xFFDC2626),
    negativeSoft = Color(0x18DC2626),
    navBg = Color(0xFFF2F0EA)
)

private data class WidgetLaunchRequest(
    val tab: Int,
    val calcCurrency: String?,
    val nonce: Long
)

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val EXTRA_CALC_CURRENCY = "extra_calc_currency"
    }

    private val launchRequestState = mutableStateOf<WidgetLaunchRequest?>(null)

    private fun handleLaunchIntent(intent: Intent?) {
        val tab = intent?.getIntExtra(EXTRA_OPEN_TAB, -1) ?: -1
        val cur = intent?.getStringExtra(EXTRA_CALC_CURRENCY)
        if (tab in 0..2 || !cur.isNullOrBlank()) {
            launchRequestState.value = WidgetLaunchRequest(
                tab = if (tab in 0..2) tab else 2,
                calcCurrency = cur,
                nonce = System.nanoTime()
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLaunchIntent(intent)
        setContent {
            val context = LocalContext.current
            var isLight by remember { mutableStateOf(TasasRepository.isLightEditorial(context)) }
            val palette = if (isLight) LightEditorialPalette else DarkCarbonPalette
            val launchRequest = launchRequestState.value

            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (isLight) {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isLight) {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            val m3Scheme = if (isLight) {
                lightColorScheme(
                    primary = palette.brand,
                    background = palette.bg,
                    surface = palette.surface,
                    onBackground = palette.ink,
                    onSurface = palette.ink
                )
            } else {
                darkColorScheme(
                    primary = palette.brand,
                    background = palette.bg,
                    surface = palette.surface,
                    onBackground = palette.ink,
                    onSurface = palette.ink
                )
            }

            MaterialTheme(colorScheme = m3Scheme) {
                TasasVexRoot(
                    palette = palette,
                    launchRequest = launchRequest,
                    onToggleTheme = {
                        isLight = !isLight
                        TasasRepository.setLightEditorial(context, isLight)
                    }
                )
            }
        }
    }
}

@Composable
private fun TasasVexRoot(
    palette: VexPalette,
    launchRequest: WidgetLaunchRequest?,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf(TasasRepository.loadCached(context)) }
    var historicalCalcOverride by remember { mutableStateOf<FechaHistoricaResult?>(null) }
    var requestedCalcBase by remember { mutableStateOf<Pair<CalcBase, Long>?>(null) }
    var mercadoRefreshSignal by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(launchRequest?.nonce) {
        val req = launchRequest ?: return@LaunchedEffect
        selectedTab = req.tab
        val mapped = when (req.calcCurrency?.uppercase()) {
            "BS" -> CalcBase.BS
            "USD", "BCV" -> CalcBase.USD
            "EUR" -> CalcBase.EUR
            "USDT" -> CalcBase.USDT
            else -> null
        }
        if (mapped != null) {
            historicalCalcOverride = null
            requestedCalcBase = mapped to req.nonce
        }
    }

    // Auto-actualizador in-app (GitHub Releases)
    var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var updateError by remember { mutableStateOf<String?>(null) }

    fun refreshNow() {
        if (isLoading) return
        scope.launch {
            isLoading = true
            errorMsg = null
            val res = TasasRepository.fetchLatest(context)
            res.onSuccess {
                snapshot = it
                WidgetUpdater.updateAll(context)
            }.onFailure { err ->
                errorMsg = "Sin conexión (${err.message ?: "red"})"
            }
            mercadoRefreshSignal += 1
            isLoading = false
        }
    }

    fun startInAppUpdate(info: AppUpdateInfo) {
        if (isDownloadingUpdate) return
        if (!AppUpdater.canInstallPackages(context)) {
            Toast.makeText(
                context,
                "Activa 'Instalar apps desconocidas' para VEX y vuelve a tocar Actualizar",
                Toast.LENGTH_LONG
            ).show()
            AppUpdater.openUnknownSourcesSettings(context)
            return
        }
        scope.launch {
            isDownloadingUpdate = true
            downloadProgress = 0f
            updateError = null
            val res = AppUpdater.downloadApk(context, info.apkUrl) { pct ->
                downloadProgress = pct
            }
            isDownloadingUpdate = false
            res.onSuccess { apkFile ->
                AppUpdater.launchApkInstaller(context, apkFile)
            }.onFailure { err ->
                updateError = err.message ?: "No se pudo descargar la actualización"
            }
        }
    }

    LaunchedEffect(Unit) {
        WidgetUpdater.updateAll(context)
        refreshNow()
        updateInfo = AppUpdater.checkForUpdate()
    }

    Scaffold(
        containerColor = palette.bg,
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                NavigationBar(
                    containerColor = palette.navBg,
                    tonalElevation = 0.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = palette.brand,
                        selectedTextColor = palette.brand,
                        indicatorColor = palette.brandSoft,
                        unselectedIconColor = palette.muted,
                        unselectedTextColor = palette.muted
                    )
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Rounded.CurrencyExchange, contentDescription = "Tasas") },
                        label = {
                            Text(
                                "Tasas",
                                fontFamily = JakartaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.AutoMirrored.Rounded.ShowChart, contentDescription = "Mercado") },
                        label = {
                            Text(
                                "Mercado",
                                fontFamily = JakartaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Rounded.Calculate, contentDescription = "Calculadora") },
                        label = {
                            Text(
                                "Calculadora",
                                fontFamily = JakartaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        },
                        colors = navColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            EditorialHeader(
                palette = palette,
                snapshot = snapshot,
                isLoading = isLoading,
                hasError = errorMsg != null,
                onToggleTheme = onToggleTheme,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    refreshNow()
                }
            )

            if (updateInfo != null) {
                val info = updateInfo!!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.brandSoft)
                        .border(1.dp, palette.brand.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable(enabled = !isDownloadingUpdate) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            startInAppUpdate(info)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isDownloadingUpdate) {
                                    "Descargando VEX v${info.versionName} (${(downloadProgress * 100).toInt()}%)..."
                                } else {
                                    "VEX v${info.versionName} disponible"
                                },
                                color = palette.brand,
                                fontFamily = JakartaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            val subTxt = updateError ?: info.notes.ifBlank { "Toca aquí para actualizar en 1 paso" }
                            Text(
                                text = subTxt,
                                color = if (updateError != null) palette.negative else palette.muted,
                                fontFamily = JakartaFont,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (!isDownloadingUpdate) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Actualizar",
                                    tint = palette.brand,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Actualizar",
                                    color = palette.brand,
                                    fontFamily = JakartaFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    if (isDownloadingUpdate) {
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = palette.brand,
                            trackColor = palette.divider
                        )
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = "$errorMsg · Mostrando caché local",
                    color = palette.negative,
                    fontFamily = JakartaFont,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            when (selectedTab) {
                0 -> TasasEditorialTab(
                    palette = palette,
                    snapshot = snapshot,
                    context = context,
                    haptic = haptic
                )
                1 -> MercadoTab(
                    tokens = MercadoThemeTokens(
                        isLight = palette.isLight,
                        bg = palette.bg,
                        surface = palette.surface,
                        surfaceSubtle = palette.surfaceSubtle,
                        divider = palette.divider,
                        ink = palette.ink,
                        muted = palette.muted,
                        faint = palette.faint,
                        brand = palette.brand,
                        brandSoft = palette.brandSoft,
                        negative = palette.negative,
                        negativeSoft = palette.negativeSoft,
                        jakartaFont = JakartaFont,
                        monoFont = MonoFont
                    ),
                    context = context,
                    haptic = haptic,
                    refreshSignal = mercadoRefreshSignal,
                    onUseHistoricalInCalc = { histFecha ->
                        historicalCalcOverride = histFecha
                        selectedTab = 2
                    }
                )
                else -> CalculadoraEditorialTab(
                    palette = palette,
                    snapshot = snapshot,
                    historicalOverride = historicalCalcOverride,
                    requestedBase = requestedCalcBase,
                    onClearHistorical = { historicalCalcOverride = null },
                    context = context,
                    haptic = haptic
                )
            }
        }
    }
}

@Composable
private fun EditorialHeader(
    palette: VexPalette,
    snapshot: TasasSnapshot?,
    isLoading: Boolean,
    hasError: Boolean,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "liveDot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "dotAlpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "VEX",
                color = palette.ink,
                fontFamily = JakartaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = (-0.3).sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(if (hasError) 1f else dotAlpha)
                        .clip(CircleShape)
                        .background(if (hasError) palette.negative else palette.brand)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = TasasRepository.formatUpdatedCompact(snapshot?.updatedAt),
                    color = palette.muted,
                    fontFamily = JakartaFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (palette.isLight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = "Cambiar tema",
                    tint = palette.muted,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (isLoading) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = palette.brand,
                        strokeWidth = 2.dp
                    )
                }
            } else {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar tasas",
                        tint = palette.brand,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitPriceText(
    value: Double?,
    prefix: String,
    palette: VexPalette,
    mainSize: TextUnit,
    decSize: TextUnit,
    prefixSize: TextUnit = decSize,
    mainColor: Color = palette.ink
) {
    val (whole, dec) = TasasRepository.splitAmountParts(value)
    Text(
        text = buildAnnotatedString {
            if (prefix.isNotEmpty()) {
                withStyle(
                    SpanStyle(
                        color = palette.muted,
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = prefixSize
                    )
                ) {
                    append("$prefix ")
                }
            }
            withStyle(
                SpanStyle(
                    color = mainColor,
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = mainSize
                )
            ) {
                append(whole)
            }
            if (dec.isNotEmpty()) {
                withStyle(
                    SpanStyle(
                        color = palette.muted,
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = decSize
                    )
                ) {
                    append(dec)
                }
            }
        },
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}

@Composable
private fun CurrencyBadge(
    code: String,
    palette: VexPalette,
    highlighted: Boolean = false
) {
    val bg = if (highlighted) palette.brandSoft else palette.surfaceSubtle
    val fg = if (highlighted) palette.brand else palette.ink

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, palette.divider, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        when (code) {
            "USDT" -> {
                // Ícono vectorial minimalista monocromo de Tether (T)
                Canvas(modifier = Modifier.size(18.dp)) {
                    val w = size.width
                    val h = size.height
                    // Barra superior T
                    drawLine(
                        color = fg,
                        start = Offset(w * 0.18f, h * 0.22f),
                        end = Offset(w * 0.82f, h * 0.22f),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round
                    )
                    // Tallo vertical
                    drawLine(
                        color = fg,
                        start = Offset(w * 0.50f, h * 0.22f),
                        end = Offset(w * 0.50f, h * 0.86f),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round
                    )
                    // Anillo elíptico característico de Tether
                    drawArc(
                        color = fg,
                        startAngle = -20f,
                        sweepAngle = 220f,
                        useCenter = false,
                        topLeft = Offset(w * 0.12f, h * 0.36f),
                        size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.28f),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                    )
                }
            }
            "USD" -> Text(
                text = "$",
                color = fg,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            "EUR" -> Text(
                text = "€",
                color = fg,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            else -> Text(
                text = "Bs",
                color = fg,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun TrendTag(trend: Tendencia, palette: VexPalette) {
    val (color, bg) = when {
        trend.diff > 0.004 -> palette.brand to palette.brandSoft
        trend.diff < -0.004 -> palette.negative to palette.negativeSoft
        else -> palette.muted to palette.surfaceSubtle
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = TasasRepository.formatTrendPill(trend),
            color = color,
            fontFamily = MonoFont,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun TasasEditorialTab(
    palette: VexPalette,
    snapshot: TasasSnapshot?,
    context: Context,
    haptic: HapticFeedback
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // 1. BLOQUE HERO ABIERTO (sin caja pesada): Dólar BCV protagonista
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        copyWithHaptic(context, haptic, "Dólar BCV", TasasRepository.formatBs(snapshot?.dolarBcv))
                    }
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.brand)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (snapshot?.bcvOk == false) "DÓLAR BCV · CACHÉ" else "DÓLAR BCV OFICIAL",
                            color = palette.muted,
                            fontFamily = JakartaFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp
                        )
                    }
                    TrendTag(trend = snapshot?.trendUsd ?: Tendencia(), palette = palette)
                }

                Spacer(modifier = Modifier.height(10.dp))

                SplitPriceText(
                    value = snapshot?.dolarBcv,
                    prefix = "Bs.",
                    palette = palette,
                    mainSize = 44.sp,
                    decSize = 26.sp,
                    prefixSize = 20.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = TasasRepository.formatFechaBcvEditorial(snapshot?.fechaBcv)
                            ?: "Tasa oficial Banco Central de Venezuela",
                        color = palette.faint,
                        fontFamily = JakartaFont,
                        fontSize = 12.sp
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copiar",
                        tint = palette.faint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.divider)
        }

        // 2. LISTA LIMPIA CON DIVISORES FINOS (Euro BCV y USDT Binance)
        item {
            RateListRow(
                code = "EUR",
                title = "Euro BCV",
                subtitle = if (snapshot?.bcvOk == false) "Referencia BCV · caché" else "Referencia oficial BCV",
                value = snapshot?.euroBcv,
                trend = snapshot?.trendEur ?: Tendencia(),
                palette = palette,
                onClick = {
                    copyWithHaptic(context, haptic, "Euro BCV", TasasRepository.formatBs(snapshot?.euroBcv))
                }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                thickness = 1.dp,
                color = palette.divider
            )
        }

        item {
            RateListRow(
                code = "USDT",
                title = "USDT Binance",
                subtitle = if (snapshot?.binanceOk == false) "Mediana P2P · caché" else "Mediana P2P · 5 anuncios",
                value = snapshot?.usdtBinance,
                trend = snapshot?.trendUsdt ?: Tendencia(),
                palette = palette,
                highlighted = true,
                onClick = {
                    copyWithHaptic(context, haptic, "USDT Binance", TasasRepository.formatBs(snapshot?.usdtBinance))
                }
            )
            HorizontalDivider(thickness = 1.dp, color = palette.divider)
        }

        // 3. BRECHA CAMBIARIA EDITORIAL CON BARRA VISUAL HORIZONTAL
        item {
            BrechaVisualSection(snapshot = snapshot, palette = palette)
            HorizontalDivider(thickness = 1.dp, color = palette.divider)
        }

        // 4. HISTORIAL 30 DÍAS ESTILO TERMINAL LIMPIO
        if (!snapshot?.historial.isNullOrEmpty()) {
            item {
                HistorialTerminalSection(historial = snapshot!!.historial, palette = palette)
            }
        }
    }
}

@Composable
private fun RateListRow(
    code: String,
    title: String,
    subtitle: String,
    value: Double?,
    trend: Tendencia,
    palette: VexPalette,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CurrencyBadge(code = code, palette = palette, highlighted = highlighted)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontFamily = JakartaFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.muted,
                fontFamily = JakartaFont,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            SplitPriceText(
                value = value,
                prefix = "Bs.",
                palette = palette,
                mainSize = 20.sp,
                decSize = 14.sp,
                prefixSize = 12.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            TrendTag(trend = trend, palette = palette)
        }
    }
}

@Composable
private fun BrechaVisualSection(snapshot: TasasSnapshot?, palette: VexPalette) {
    val usd = snapshot?.dolarBcv
    val usdt = snapshot?.usdtBinance
    val brechaUsd = snapshot?.brechaUsdPct
    val brechaEur = snapshot?.brechaEurPct

    // Proporción física BCV vs USDT para la barra visual
    val bcvRatio = if (usd != null && usdt != null && usdt > 0.0 && usd <= usdt) {
        (usd / usdt).toFloat().coerceIn(0.45f, 0.98f)
    } else {
        0.85f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BRECHA CAMBIARIA",
                color = palette.muted,
                fontFamily = JakartaFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp
            )
            Text(
                text = TasasRepository.formatPct(brechaUsd, 2),
                color = palette.brand,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        // Barra visual horizontal comparando BCV (base sólida) vs distancia hasta USDT (acento)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.surfaceSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(bcvRatio)
                        .background(palette.ink.copy(alpha = if (palette.isLight) 0.78f else 0.30f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight((1f - bcvRatio).coerceAtLeast(0.02f))
                        .background(palette.brand)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "BCV · Bs. ${TasasRepository.formatBs(usd)}",
                    color = palette.muted,
                    fontFamily = MonoFont,
                    fontSize = 11.sp
                )
                Text(
                    text = "USDT · Bs. ${TasasRepository.formatBs(usdt)}",
                    color = palette.ink,
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                )
            }
        }

        // Diferencia en bolívares + brecha EUR en una sola fila discreta
        val diffBs = if (usd != null && usdt != null) usdt - usd else null
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Diferencia: ${diffBs?.let { "Bs. ${TasasRepository.formatBs(it)}" } ?: "--"}",
                color = palette.faint,
                fontFamily = MonoFont,
                fontSize = 11.sp
            )
            val eurTxt = "vs EUR ${TasasRepository.formatPct(brechaEur, 2)}"
            Text(
                text = eurTxt,
                color = palette.faint,
                fontFamily = MonoFont,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun HistorialTerminalSection(historial: List<HistorialDia>, palette: VexPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "HISTORIAL · ${historial.size} ${if (historial.size == 1) "DÍA" else "DÍAS"}",
                color = palette.muted,
                fontFamily = JakartaFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("— BCV", color = palette.brand, fontFamily = MonoFont, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text("·· USDT", color = palette.muted, fontFamily = MonoFont, fontSize = 11.sp)
            }
        }

        if (historial.size >= 2) {
            val vals = historial.flatMap { listOfNotNull(it.usd, it.usdt) }
            val minV = vals.minOrNull() ?: 0.0
            val maxV = vals.maxOrNull() ?: 1.0
            val span = (maxV - minV).takeIf { it > 0.001 } ?: 1.0

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val stepX = size.width / (historial.size - 1).coerceAtLeast(1)

                // Línea guía media muy sutil
                drawLine(
                    color = palette.divider,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.5f
                )

                fun drawLineSeries(
                    selector: (HistorialDia) -> Double?,
                    color: Color,
                    dashed: Boolean
                ) {
                    val path = Path()
                    var started = false
                    historial.forEachIndexed { idx, item ->
                        val v = selector(item) ?: return@forEachIndexed
                        val x = idx * stepX
                        val y = size.height - ((v - minV) / span).toFloat() * (size.height - 16f) - 8f
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                    if (started) {
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = if (dashed) 2.6f else 3.5f,
                                cap = StrokeCap.Round,
                                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
                            )
                        )
                    }
                }

                drawLineSeries({ it.usdt }, palette.muted, dashed = true)
                drawLineSeries({ it.usd }, palette.brand, dashed = false)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(historial.first().fecha, color = palette.faint, fontFamily = MonoFont, fontSize = 10.sp)
                Text(
                    "Rango ${TasasRepository.formatBs(minV)} – ${TasasRepository.formatBs(maxV)}",
                    color = palette.faint,
                    fontFamily = MonoFont,
                    fontSize = 10.sp
                )
                Text(historial.last().fecha, color = palette.faint, fontFamily = MonoFont, fontSize = 10.sp)
            }
        } else {
            val hoy = historial.last()
            Text(
                text = "${hoy.fecha}  ·  BCV ${TasasRepository.formatBs(hoy.usd)}  ·  USDT ${TasasRepository.formatBs(hoy.usdt)}",
                color = palette.ink,
                fontFamily = MonoFont,
                fontSize = 12.sp
            )
            Text(
                text = "La curva se dibujará automáticamente al acumular días.",
                color = palette.faint,
                fontFamily = JakartaFont,
                fontSize = 11.sp
            )
        }
    }
}

private enum class CalcBase(val code: String, val label: String, val symbol: String) {
    BS("BS", "Bolívares", "Bs."),
    USD("BCV", "BCV", "$"),
    EUR("EUR", "Euro BCV", "€"),
    USDT("USDT", "USDT Binance", "₮")
}

@Composable
private fun CalculadoraEditorialTab(
    palette: VexPalette,
    snapshot: TasasSnapshot?,
    historicalOverride: FechaHistoricaResult?,
    requestedBase: Pair<CalcBase, Long>?,
    onClearHistorical: () -> Unit,
    context: Context,
    haptic: HapticFeedback
) {
    var base by remember { mutableStateOf(requestedBase?.first ?: CalcBase.USD) }
    var inputText by remember { mutableStateOf("10") }
    var copiedKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestedBase?.second) {
        requestedBase?.first?.let { base = it }
    }

    LaunchedEffect(copiedKey) {
        if (copiedKey != null) {
            delay(1100)
            copiedKey = null
        }
    }

    val amount = remember(inputText) {
        inputText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
    }

    val usdRate = historicalOverride?.dolarBcv ?: snapshot?.dolarBcv
    val eurRate = if (historicalOverride != null) historicalOverride.euroBcv else snapshot?.euroBcv
    val usdtRate = if (historicalOverride != null) historicalOverride.usdtBinance else snapshot?.usdtBinance

    // Conversión exacta al equivalente en bolívares según la moneda base
    val amountInBs: Double? = when (base) {
        CalcBase.BS -> amount
        CalcBase.USD -> usdRate?.let { amount * it }
        CalcBase.EUR -> eurRate?.let { amount * it }
        CalcBase.USDT -> usdtRate?.let { amount * it }
    }

    val quickAmounts = if (base == CalcBase.BS) {
        listOf("100", "500", "1000", "5000", "10000")
    } else {
        listOf("5", "10", "20", "50", "100")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Banner si estamos calculando con una fecha historica elegida desde Mercado
        if (historicalOverride != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.brandSoft)
                        .border(1.dp, palette.brand.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { onClearHistorical() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Usando tasa histórica del ${historicalOverride.fechaReal} · Volver a hoy",
                        color = palette.brand,
                        fontFamily = JakartaFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Volver a tasas de hoy",
                        tint = palette.brand,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Selector segmentado minimalista (mismo color esmeralda de marca)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceSubtle)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CalcBase.entries.forEach { itemBase ->
                    val selected = base == itemBase
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) palette.brand else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                base = itemBase
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = itemBase.code,
                            color = if (selected) Color.White else palette.muted,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Campo de monto limpio con tipografía Mono
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        if (raw.length <= 14 && raw.all { it.isDigit() || it == '.' || it == ',' }) {
                            inputText = raw
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            "Monto en ${base.label}",
                            fontFamily = JakartaFont,
                            fontSize = 12.sp
                        )
                    },
                    prefix = {
                        Text(
                            "${base.symbol} ",
                            color = palette.brand,
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            base = if (base == CalcBase.BS) CalcBase.USD else CalcBase.BS
                        }) {
                            Icon(
                                Icons.Rounded.SwapVert,
                                contentDescription = "Cambiar Bs / Divisa",
                                tint = palette.brand
                            )
                        }
                    },
                    textStyle = TextStyle(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = palette.ink,
                        fontFeatureSettings = "tnum"
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (palette.isLight) palette.brand else palette.brand.copy(alpha = 0.50f),
                        unfocusedBorderColor = palette.divider,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                        focusedLabelColor = if (palette.isLight) palette.brand else palette.brand.copy(alpha = 0.80f),
                        unfocusedLabelColor = palette.muted,
                        cursorColor = palette.brand
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickAmounts) { q ->
                        val isSelectedChip = kotlin.math.abs(amount - (q.toDoubleOrNull() ?: -1.0)) < 0.0001 && inputText.isNotBlank()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelectedChip) palette.brandSoft else palette.surfaceSubtle)
                                .border(
                                    1.dp,
                                    if (isSelectedChip) palette.brand.copy(alpha = 0.55f) else palette.divider,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    inputText = q
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${base.symbol} $q",
                                color = if (isSelectedChip) palette.brand else palette.muted,
                                fontFamily = MonoFont,
                                fontWeight = if (isSelectedChip) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = palette.divider)
        }

        // Lista única con divisores de 1dp (SIN duplicar la moneda base!)
        item {
            Text(
                text = "EQUIVALENCIAS · TOCA UNA FILA PARA COPIAR",
                color = palette.faint,
                fontFamily = JakartaFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.0.sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)
            )
        }

        if (base != CalcBase.BS) {
            item {
                CalcDividerRow(
                    code = "BS",
                    title = "Bolívares",
                    subtitle = "Tasa ${base.label}",
                    value = amountInBs,
                    prefix = "Bs.",
                    palette = palette,
                    highlighted = true,
                    justCopied = copiedKey == "BS",
                    onClick = {
                        copiedKey = "BS"
                        copyWithHaptic(context, haptic, "Bolívares", TasasRepository.formatBs(amountInBs))
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 1.dp,
                    color = palette.divider
                )
            }
        }

        if (base != CalcBase.USD) {
            val eqUsd = amountInBs?.let { bs -> usdRate?.let { bs / it } }
            item {
                CalcDividerRow(
                    code = "USD",
                    title = "BCV",
                    subtitle = "Tasa oficial BCV",
                    value = eqUsd,
                    prefix = "$",
                    palette = palette,
                    highlighted = base == CalcBase.BS,
                    justCopied = copiedKey == "USD",
                    onClick = {
                        copiedKey = "USD"
                        copyWithHaptic(context, haptic, "Dólar BCV", TasasRepository.formatBs(eqUsd))
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 1.dp,
                    color = palette.divider
                )
            }
        }

        if (base != CalcBase.EUR) {
            val eqEur = amountInBs?.let { bs -> eurRate?.let { bs / it } }
            item {
                CalcDividerRow(
                    code = "EUR",
                    title = "Euro BCV",
                    subtitle = "Tasa oficial BCV",
                    value = eqEur,
                    prefix = "€",
                    palette = palette,
                    justCopied = copiedKey == "EUR",
                    onClick = {
                        copiedKey = "EUR"
                        copyWithHaptic(context, haptic, "Euro BCV", TasasRepository.formatBs(eqEur))
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 1.dp,
                    color = palette.divider
                )
            }
        }

        if (base != CalcBase.USDT) {
            val eqUsdt = amountInBs?.let { bs -> usdtRate?.let { bs / it } }
            item {
                CalcDividerRow(
                    code = "USDT",
                    title = "USDT Binance",
                    subtitle = "Mediana P2P",
                    value = eqUsdt,
                    prefix = "₮",
                    palette = palette,
                    justCopied = copiedKey == "USDT",
                    onClick = {
                        copiedKey = "USDT"
                        copyWithHaptic(context, haptic, "USDT", TasasRepository.formatBs(eqUsdt))
                    }
                )
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
            }
        }

        // Comparativa práctica de brecha cuando conviertes USD o USDT (sin duplicar la fila principal)
        if ((base == CalcBase.USD || base == CalcBase.USDT) && usdRate != null && usdtRate != null && amount > 0) {
            val altBs = if (base == CalcBase.USD) amount * usdtRate else amount * usdRate
            val diffBs = altBs - (amountInBs ?: 0.0)
            val altLabel = if (base == CalcBase.USD) "Si cobras a USDT Binance" else "Si cobras a Dólar BCV"
            val sign = if (diffBs >= 0) "+" else "-"
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            copyWithHaptic(context, haptic, altLabel, TasasRepository.formatBs(altBs))
                        }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = altLabel,
                            color = palette.muted,
                            fontFamily = JakartaFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Diferencia: ${sign}Bs. ${TasasRepository.formatBs(kotlin.math.abs(diffBs))}",
                            color = if (diffBs >= 0) palette.brand else palette.negative,
                            fontFamily = MonoFont,
                            fontSize = 11.sp
                        )
                    }
                    SplitPriceText(
                        value = altBs,
                        prefix = "Bs.",
                        palette = palette,
                        mainSize = 17.sp,
                        decSize = 12.sp,
                        prefixSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CalcDividerRow(
    code: String,
    title: String,
    subtitle: String,
    value: Double?,
    prefix: String,
    palette: VexPalette,
    highlighted: Boolean = false,
    justCopied: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CurrencyBadge(code = code, palette = palette, highlighted = highlighted)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontFamily = JakartaFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (justCopied) "Copiado" else subtitle,
                color = if (justCopied) palette.brand else palette.muted,
                fontFamily = JakartaFont,
                fontWeight = if (justCopied) FontWeight.Medium else FontWeight.Normal,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        SplitPriceText(
            value = value,
            prefix = prefix,
            palette = palette,
            mainSize = 19.sp,
            decSize = 13.sp,
            prefixSize = 12.sp,
            mainColor = if (highlighted) palette.brand else palette.ink
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            contentDescription = "Copiar",
            tint = if (justCopied) palette.brand else palette.faint,
            modifier = Modifier.size(14.dp)
        )
    }
}

private fun copyWithHaptic(context: Context, haptic: HapticFeedback, label: String, value: String) {
    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "Copiado · $value", Toast.LENGTH_SHORT).show()
}
