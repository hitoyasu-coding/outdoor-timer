package com.outdoor.timer

import com.outdoor.timer.liquid.LiquidButton
import com.outdoor.timer.liquid.LiquidToggle

import android.Manifest
import android.util.Log
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.compositionLocalOf
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import rikka.shizuku.Shizuku
import com.outdoor.timer.R

class MainActivity : ComponentActivity() {

    private val notifLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val shizukuListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        if (grantResult == PackageManager.PERMISSION_GRANTED) refreshTrigger++
    }

    private var refreshTrigger by mutableIntStateOf(0)

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            refreshTrigger++
        }
    }
    private var receiverRegistered = false

    override fun onResume() {
        super.onResume()
        refreshTrigger++
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // True edge-to-edge: content draws behind status bar and navigation/taskbar.
        enableEdgeToEdge()
        if (!receiverRegistered) {
            registerReceiver(
                stateReceiver,
                IntentFilter(Actions.ACTION_STATE_CHANGED),
                android.content.Context.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }

        Shizuku.addRequestPermissionResultListener(shizukuListener)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val dark = isSystemInDarkTheme()
            val context = LocalContext.current

            val isActive = remember { mutableStateOf(false) }
            val endAt = remember { mutableLongStateOf(0L) }
            val activeDuration = remember { mutableIntStateOf(0) }
            val shizukuReady = remember { mutableStateOf(false) }
            val message = remember { mutableStateOf<String?>(null) }

            fun refresh() {
                refreshTrigger
                shizukuReady.value = SystemBridge.available()
                val s = TimerState.snapshot(context)
                // The system setting is the source of truth, but ONLY when the
                // read actually succeeded. A transient read failure must not be
                // mistaken for "switch is off" — doing so cancelled a live
                // timer's alarm while the switch was still ON.
                val readBack = if (shizukuReady.value) SystemBridge.readOn() else null
                val timerValid = s.active && System.currentTimeMillis() < s.endAt

                if (readBack == false && s.active) {
                    // Confirmed off externally (or by the alarm) -> reconcile.
                    TimerState.clear(context)
                    Scheduler.cancel(context)
                    TimerService.stop(context)
                } else if (readBack == true && !timerValid) {
                    // CRITICAL self-heal: system switch is ON but there is no
                    // valid timer (process was killed mid-timer, state lost,
                    // or timer expired without the off-write completing).
                    // Any time this app process comes back, it MUST turn the
                    // stale system switch off. This is the last line of defence
                    // against the screen staying bright until battery dies.
                    Log.w("OutdoorReconcile", "stale system switch ON without valid timer -> turning off")
                    Actions.stop(context)
                }
                // When the read fails (null), trust local state instead of
                // guessing: keep the timer and its auto-off alarm intact.
                isActive.value = (readBack ?: s.active) && timerValid
                endAt.longValue = s.endAt
                activeDuration.intValue = s.durationMin
            }

            // refreshTrigger starts at 0, so this effect also runs on first
            // composition — a separate LaunchedEffect(Unit) would run refresh()
            // twice and double-fire the self-heal (stop/clear) path.
            LaunchedEffect(refreshTrigger) { refresh() }

            OutdoorTheme(darkTheme = dark) {
                val sizeClass = calculateWindowSizeClass(this@MainActivity)
                OutdoorShell(
                    widthClass = sizeClass.widthSizeClass,
                    isActive = isActive.value,
                    endAt = endAt.longValue,
                    durationMin = activeDuration.intValue,
                    shizukuReady = shizukuReady.value,
                    message = message.value,
                    onDismissMessage = { message.value = null },
                    onRequestShizuku = {
                        try { Shizuku.requestPermission(1) } catch (_: Throwable) { }
                    },
                    onStart = { mins ->
                        Actions.start(context, mins) { ok, err ->
                            if (ok) { refresh(); message.value = "户外模式已开启 · ${mins} 分钟" }
                            else message.value = "失败：$err"
                        }
                    },
                    onStop = {
                        Actions.stop(context) { ok ->
                            refresh()
                            message.value = if (ok) "户外模式已关闭" else "关闭失败，正在自动重试"
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            unregisterReceiver(stateReceiver)
            receiverRegistered = false
        }
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
        super.onDestroy()
    }
}

// Use the platform's built-in font (Noto Sans CJK on Android). It has full
// glyph coverage and correct weights for every character, with zero APK cost.
// A bundled font previously inflated the APK by 17MB (and an early 144-glyph
// subset caused mixed weights inside single words).
private val NotoFamily = FontFamily.Default

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Bold),
    displayMedium = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Bold),
    displaySmall = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = NotoFamily, fontWeight = FontWeight.Medium)
)

@Composable
fun OutdoorTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFF0A84FF),
            background = Color(0xFF000000),
            surface = Color(0xFF1C1C1E),
            surfaceVariant = Color(0xFF2C2C2E),
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = Color(0xFFAEAEB2)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF007AFF),
            background = Color(0xFFF2F2F7),
            surface = Color.White,
            surfaceVariant = Color(0xFFE5E5EA),
            onBackground = Color(0xFF1C1C1E),
            onSurface = Color(0xFF1C1C1E),
            onSurfaceVariant = Color(0xFF6E6E73)
        )
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
}

private val DURATIONS = listOf(15, 30, 60, 120, 180)

// ---- Design tokens (HarmonyOS-inspired semantic colors) ----
private object T {
    val Brand = Color(0xFF0A84FF)
    val BrandDeep = Color(0xFF0066CC)
    val Green = Color(0xFF34C759)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)

    // Light: "snow grey" background with a faint blue cast, not pure white/black
    val BgLight = Color(0xFFF5F7FA)
    val CardLight = Color(0xFFFFFFFF)
    val DividerLight = Color(0xFFE8EBF0)
    val TextLight = Color(0xFF1C1C1E)
    val SubLight = Color(0xFF6E6E73)

    // Dark: layered surfaces (#101318 / #1A1F27 / border #364050)
    val BgDark = Color(0xFF101318)
    val CardDark = Color(0xFF1A1F27)
    val DividerDark = Color(0xFF364050)
    val TextDark = Color(0xFFE8EAF0)
    val SubDark = Color(0xFF9BA3B0)
}

/**
 * HarmonyOS / iOS-native style settings page.
 *
 * Phone -> single column of grouped cards.
 * Tablet (expanded) -> a single centered detail column with a window-class
 * driven max width (HarmonyOS "no empty page for split view" guidance);
 * navigation stays in the floating LiquidBottomTabs bar.
 * The selected category is held at this level so layout switches keep it.
 */
// One shared backdrop for ALL glass elements (Apple GlassEffectContainer rule).
private val LocalGlass = compositionLocalOf<Backdrop?> { null }

@Composable
fun OutdoorShell(
    widthClass: WindowWidthSizeClass,
    isActive: Boolean,
    endAt: Long,
    durationMin: Int,
    shizukuReady: Boolean,
    message: String?,
    onDismissMessage: () -> Unit,
    onRequestShizuku: () -> Unit,
    onStart: (Int) -> Unit,
    onStop: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val bg = if (dark) T.BgDark else T.BgLight
    val text = if (dark) T.TextDark else T.TextLight
    val sub = if (dark) T.SubDark else T.SubLight
    val card = if (dark) T.CardDark else T.CardLight
    val divider = if (dark) T.DividerDark else T.DividerLight

    var selectedGroup by rememberSaveable { mutableIntStateOf(0) }
    var selectedMinutes by rememberSaveable { mutableIntStateOf(30) }
    var customMinutes by rememberSaveable { mutableIntStateOf(0) }
    var showCustom by remember { mutableStateOf(false) }

    // Predictive back: Compose BackHandler draws the system back preview and
    // lets us dismiss the dialog first instead of exiting the app.
    BackHandler(enabled = showCustom) { showCustom = false }

    val glass = rememberGlassBackdrop()

    // Google foldable guidance: observe FoldingFeature posture and keep key
    // content off the fold line. Fold/unfold recreates the Activity; the
    // rememberSaveable state above guarantees tab/selection continuity.
    val foldPosture = rememberFoldPosture()
    val foldBottomPadding: androidx.compose.ui.unit.Dp =
        if (foldPosture.isTabletop) 48.dp else 0.dp

    val groups = listOf(
        SettingsGroup(0, "控制", "开启与时长", Icons.Filled.PowerSettingsNew),
        SettingsGroup(1, "状态", "运行信息", Icons.Filled.Info),
        SettingsGroup(2, "关于", "授权与说明", Icons.Filled.Settings)
    )

    Box(Modifier.fillMaxSize().background(bg)) {
        // Ambient fluid light is the content that glass elements refract.
        GlassBackdropHost(glass, ambientDark = dark, modifier = Modifier.fillMaxSize()) {
            // Glass cards are composed here as siblings of the backdrop source.
        }

        CompositionLocalProvider(LocalGlass provides glass) {
        if (widthClass == WindowWidthSizeClass.Expanded) {
            DuoExpandedLayout(
                widthClass = widthClass,
                foldBottomPadding = foldBottomPadding,
                foldBookMode = foldPosture.isBook,
                dark = dark,
                selectedGroup = selectedGroup,
                onSelectGroup = { selectedGroup = it },
                headerTitle = groups[selectedGroup].title,
                headerSubtitle = groups[selectedGroup].desc,
                headerIcon = groups[selectedGroup].icon
            ) {
                when (selectedGroup) {
                    0 -> DetailControl(
                        isActive, shizukuReady, selectedMinutes, customMinutes,
                        card, divider, text, sub, dark,
                        onRequestShizuku, onStart,
                        onSelect = { selectedMinutes = it },
                        onCustom = { showCustom = true },
                        onToggle = { on -> if (on) onStart(selectedMinutes) else onStop() }
                    )
                    1 -> DetailStatus(isActive, endAt, durationMin, card, divider, text, sub,
                        wide = widthClass == WindowWidthSizeClass.Expanded)
                    2 -> DetailAbout(shizukuReady, card, divider, text, sub)
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    // edge-to-edge: content draws under transparent system bars;
                    // fixed insets keep text clear of status/nav bar.
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.height(48.dp))
                // Phone branch MUST switch pages on selectedGroup too. It used
                // to render all three pages stacked, so tapping a tab moved the
                // capsule but the visible content never changed.
                Text(
                    groups[selectedGroup].title,
                    fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    fontFamily = NotoFamily, color = text
                )
                Text(
                    groups[selectedGroup].desc,
                    fontSize = 14.sp, fontFamily = NotoFamily,
                    color = sub, modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(20.dp))

                when (selectedGroup) {
                    0 -> DetailControl(
                        isActive, shizukuReady, selectedMinutes, customMinutes,
                        card, divider, text, sub, dark,
                        onRequestShizuku, onStart,
                        onSelect = { selectedMinutes = it },
                        onCustom = { showCustom = true },
                        onToggle = { on -> if (on) onStart(selectedMinutes) else onStop() }
                    )
                    1 -> DetailStatus(isActive, endAt, durationMin, card, divider, text, sub,
                        wide = widthClass == WindowWidthSizeClass.Expanded)
                    2 -> DetailAbout(shizukuReady, card, divider, text, sub)
                }
                // Extra bottom room for the floating tab bar (72dp offset +
                // 56dp bar height) so it never overlaps the last card.
                Spacer(Modifier.height(200.dp + foldBottomPadding))
            }
        }

        } // end LocalGlass provider

        // Official Kyant0 liquid-glass floating tab bar (Backdrop Catalog component)
        if (glass != null) {
            AppBottomTabs(
                backdrop = glass,
                selected = selectedGroup,
                onSelect = { selectedGroup = it }
            )
        }

        if (message != null) {
            LaunchedEffect(message) {
                kotlinx.coroutines.delay(2400)
                onDismissMessage()
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .clip(g2Shape(20.dp))
                    .background(text.copy(alpha = 0.88f))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(message, color = bg, fontSize = 14.sp,
                    fontFamily = NotoFamily, fontWeight = FontWeight.Medium)
            }
        }

        // Dialog MUST be composed last inside the root Box. Previously it was
        // a sibling composed BEFORE the root Box, whose opaque background
        // (bg) painted over it — so onClick fired and the dialog composed,
        // but it was never visible.
        if (showCustom) {
            GlassCustomTimeDialog(
                backdrop = glass,
                dark = dark,
                initial = if (customMinutes > 0) customMinutes else 45,
                onDismiss = { showCustom = false },
                onConfirm = { mins -> customMinutes = mins; selectedMinutes = mins; showCustom = false }
            )
        }
    }
}

data class SettingsGroup(
    val id: Int,
    val title: String,
    val desc: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun PageTitle(dark: Boolean) {
    Text(
        "户外模式",
        fontSize = 30.sp, fontWeight = FontWeight.Bold,
        fontFamily = NotoFamily, color = if (dark) T.TextDark else T.TextLight
    )
    Text(
        "定时提升屏幕亮度",
        fontSize = 14.sp, fontFamily = NotoFamily,
        color = if (dark) T.SubDark else T.SubLight,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
fun CategoryItem(
    group: SettingsGroup,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit
) {
    // iOS sidebar: selected = system blue fill + white label, idle = transparent.
    val fg = if (selected) Color.White else if (dark) T.TextDark else T.TextLight
    val sd = if (selected) Color.White.copy(0.85f) else if (dark) T.SubDark else T.SubLight
    val rowContent: @Composable RowScope.() -> Unit = {
        Icon(group.icon, null, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(group.title, fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontFamily = NotoFamily, color = fg)
            Text(group.desc, fontSize = 12.sp, fontFamily = NotoFamily, color = sd)
        }
    }

    val mod = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(if (selected) T.Brand else Color.Transparent)
        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClick)
        .padding(horizontal = 14.dp)
    Row(mod, verticalAlignment = Alignment.CenterVertically, content = rowContent)
}

/** A grouped card: section label + white/dark rounded container with divided rows. */
@Composable
fun GroupCard(
    title: String,
    card: Color,
    divider: Color,
    maxWidth: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Infinity,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Column(Modifier.widthIn(max = maxWidth)) {
        Text(
            title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = NotoFamily,
            color = if (card == T.CardLight) T.SubLight else T.SubDark,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        // G2 continuous-curvature corners + liquid glass + flowing light.
        val glass = LocalGlass.current
        if (glass != null) {
            LiquidGlassCard(
                backdrop = glass,
                modifier = Modifier.fillMaxWidth(),
                corner = 40.dp,
                tint = if (card == T.CardDark) Color(0xFF1A1F27) else Color.White,
                tintAlpha = 0.34f
            ) {
                Column(content = content)
            }
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(card), content = content)
        }
    }
    }
}

@Composable
fun SettingRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(
                enabled = onClick != null,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onClick?.invoke() }
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Minimal (Duo/iOS): pure icon, no tinted backing shape
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                fontFamily = NotoFamily, color = LocalContentColor.current)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 12.sp, fontFamily = NotoFamily,
                    color = if (iconTint == T.Green || iconTint == T.Orange) iconTint
                            else LocalContentColor.current.copy(alpha = 0.55f))
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) trailing()
        else if (value != null) {
            Text(value, fontSize = 14.sp, fontFamily = NotoFamily,
                modifier = Modifier.padding(start = 4.dp),
                color = valueColor ?: LocalContentColor.current.copy(alpha = 0.6f))
        }
    }
}

@Composable
fun RowDivider(divider: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .padding(start = 60.dp)
            .background(divider)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailControl(
    isActive: Boolean,
    shizukuReady: Boolean,
    selectedMinutes: Int,
    customMinutes: Int,
    card: Color,
    divider: Color,
    text: Color,
    sub: Color,
    dark: Boolean,
    onRequestShizuku: () -> Unit,
    onStart: (Int) -> Unit,
    onSelect: (Int) -> Unit,
    onCustom: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val detailGlass = LocalGlass.current
    CompositionLocalProvider(LocalContentColor provides text) {
        Column {
            // Status hero row inside the card
            GroupCard("当前状态", card, divider) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(T.Brand.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.WbSunny, null, tint = T.Brand,
                            modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (isActive) "户外模式运行中" else "户外模式未开启",
                            fontSize = 16.sp, fontWeight = FontWeight.Medium,
                            fontFamily = NotoFamily, color = text
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (isActive) "屏幕保持最高亮度" else "开启后屏幕提升至最高亮度",
                            fontSize = 12.sp, fontFamily = NotoFamily, color = sub
                        )
                    }
                    if (detailGlass != null) {
                        LiquidToggle(
                            selected = { isActive },
                            onSelect = onToggle,
                            backdrop = detailGlass
                        )
                    } else if (isActive) {
                        Text(
                            "ON", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            fontFamily = NotoFamily, color = T.Brand
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Duration selection
            GroupCard("持续时间", card, divider) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text(
                        "选择自动关闭时间", fontSize = 14.sp,
                        fontFamily = NotoFamily, color = sub
                    )
                    Spacer(Modifier.height(12.dp))
                    // Liquid Glass: adjacent pills fuse into one metaball surface.
                    if (detailGlass != null) FusedDurationRow(
                        backdrop = detailGlass,
                        durations = DURATIONS.take(3),
                        selectedMinutes = selectedMinutes,
                        dark = dark,
                        onSelect = { onSelect(it) }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (detailGlass != null) FusedDurationRow(
                        backdrop = detailGlass,
                        durations = DURATIONS.drop(3),
                        selectedMinutes = selectedMinutes,
                        dark = dark,
                        onSelect = { onSelect(it) }
                    )
                    Spacer(Modifier.height(8.dp))
                    CustomChip(
                        active = customMinutes > 0 && selectedMinutes == customMinutes,
                        label = if (customMinutes > 0) "自定义 ${customMinutes}分" else "自定义",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCustom
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Authorization + action
            GroupCard("权限", card, divider) {
                SettingRow(
                    icon = Icons.Filled.Key,
                    iconTint = T.Orange,
                    title = if (shizukuReady) "Shizuku 已授权" else "需要 Shizuku 授权",
                    subtitle = if (shizukuReady) "以 shell 身份写入系统亮度开关" else "点击授权以写入系统设置",
                    value = if (shizukuReady) "已授权" else "去授权",
                    valueColor = if (shizukuReady) T.Green else T.Orange,
                    onClick = if (shizukuReady) null else onRequestShizuku
                )
            }
        }
    }
}

@Composable
fun CustomChip(active: Boolean, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val glass = LocalGlass.current
    val base = modifier.heightIn(min = 44.dp)
    if (glass != null) {
        LiquidButton(
            onClick = onClick,
            backdrop = glass,
            modifier = base.fillMaxWidth(),
            tint = if (active) Color(0xFFFF9F0A) else Color.Unspecified,
            surfaceColor = if (active) Color.Unspecified else ChipColors.unselectedSurface(isSystemInDarkTheme())
        ) {
            Icon(Icons.Filled.Edit, null,
                tint = if (active) Color.White else LocalContentColor.current.copy(0.6f),
                modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 14.sp, fontFamily = NotoFamily,
                color = if (active) Color.White else LocalContentColor.current)
        }
    } else {
        Box(base.clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClick)
            .clip(RoundedCornerShape(22.dp)).background(if (active) T.Brand.copy(0.3f) else Color.Transparent),
            contentAlignment = Alignment.Center) { Text(label, fontSize = 14.sp, fontFamily = NotoFamily) }
    }
}

@Composable
fun GlassProgressRing(progress: Float, color: Color, track: Color) {
    val glass = LocalGlass.current
    val ringShape = CircleShape
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (glass != null) Modifier.drawBackdrop(
                        backdrop = glass,
                        shape = { ringShape },
                        effects = {
                            vibrancy()
                            lens(12.dp.toPx(), 20.dp.toPx())
                        },
                        onDrawSurface = { drawRect(Color.White.copy(alpha = 0.06f)) }
                    ) else Modifier
                )
                .clip(ringShape)
                .background(track)
        )
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
    }
}

@Composable
fun DetailStatus(
    isActive: Boolean,
    endAt: Long,
    durationMin: Int,
    card: Color,
    divider: Color,
    text: Color,
    sub: Color,
    wide: Boolean = false
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isActive) {
        while (isActive) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }
    val remainMs = if (isActive) (endAt - now).coerceAtLeast(0) else 0L

    CompositionLocalProvider(LocalContentColor provides text) {
        // Wide screens: two cards side by side with top-aligned edges, each
        // taking half the width. Narrow screens: keep the stacked layout.
        // The ring+readout go back to stacked inside the now-narrower card.
        if (wide) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(Modifier.weight(1f)) {
                    GroupCard("运行状态", card, divider) {
                        StatusCardBody(isActive, remainMs, durationMin, text, sub, stacked = true)
                    }
                }
                Box(Modifier.weight(1f)) {
                    GroupCard("详细信息", card, divider) {
                        DetailInfoRows(isActive, durationMin, divider)
                    }
                }
            }
        } else {
            Column {
                GroupCard("运行状态", card, divider) {
                    StatusCardBody(isActive, remainMs, durationMin, text, sub, stacked = true)
                }
                Spacer(Modifier.height(20.dp))
                GroupCard("详细信息", card, divider) {
                    DetailInfoRows(isActive, durationMin, divider)
                }
            }
        }
    }
}

/** Ring + countdown body of the status card. Currently always stacked. */
@Composable
private fun StatusCardBody(
    isActive: Boolean,
    remainMs: Long,
    durationMin: Int,
    text: Color,
    sub: Color,
    stacked: Boolean
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            GlassProgressRing(
                progress = if (isActive && durationMin > 0)
                    (remainMs.toFloat() / (durationMin * 60_000L)).coerceIn(0f, 1f)
                else 0f,
                color = T.Brand,
                track = text.copy(alpha = 0.10f)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.WbSunny, null,
                    tint = if (isActive) T.Orange else sub,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    if (isActive) "运行中" else "未开启",
                    fontSize = 12.sp, fontFamily = NotoFamily, color = sub
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (isActive) formatRemain(remainMs) else "--:--",
            fontSize = 36.sp, fontWeight = FontWeight.Light,
            fontFamily = NotoFamily,
            color = if (isActive) T.Brand else sub.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(4.dp))
        Text("剩余时间", fontSize = 12.sp, fontFamily = NotoFamily, color = sub)
    }
}

/** The three detail rows, extracted for reuse in both layout branches. */
@Composable
private fun DetailInfoRows(isActive: Boolean, durationMin: Int, divider: Color) {
    SettingRow(
        icon = Icons.Filled.AccessTime,
        iconTint = T.Brand,
        title = "已选时长",
        value = if (durationMin > 0) "$durationMin 分钟" else "—"
    )
    RowDivider(divider)
    SettingRow(
        icon = Icons.Filled.BrightnessHigh,
        iconTint = T.Orange,
        title = "屏幕亮度",
        value = if (isActive) "最高" else "系统自动"
    )
    RowDivider(divider)
    SettingRow(
        icon = Icons.Filled.TimerOff,
        iconTint = T.Green,
        title = "自动关闭",
        value = "到点准时"
    )
}

@Composable
fun DetailAbout(shizukuReady: Boolean, card: Color, divider: Color, text: Color, sub: Color) {
    val context = LocalContext.current
    val version = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
    } catch (_: Throwable) { "1.0" }

    CompositionLocalProvider(LocalContentColor provides text) {
        Column {
            GroupCard("授权", card, divider) {
                SettingRow(
                    icon = Icons.Filled.Key,
                    iconTint = if (shizukuReady) T.Green else T.Orange,
                    title = "Shizuku 状态",
                    value = if (shizukuReady) "已授权" else "未授权",
                    valueColor = if (shizukuReady) T.Green else T.Orange
                )
                RowDivider(divider)
                SettingRow(
                    icon = Icons.Filled.Person,
                    iconTint = T.Brand,
                    title = "执行身份",
                    value = when (SystemBridge.uid()) { 2000 -> "Shell"; -1 -> "未知"; else -> "Root" }
                )
                RowDivider(divider)
                SettingRow(
                    icon = Icons.Filled.Tune,
                    iconTint = T.Brand,
                    title = "系统开关",
                    value = "display_outdoor_mode"
                )
            }

            Spacer(Modifier.height(20.dp))

            GroupCard("关于", card, divider) {
                SettingRow(
                    icon = Icons.Filled.Info,
                    iconTint = T.Brand,
                    title = "版本",
                    value = version
                )
                RowDivider(divider)
                SettingRow(
                    icon = Icons.Filled.Description,
                    iconTint = T.Brand,
                    title = "字体",
                    value = "Noto Sans SC"
                )
                RowDivider(divider)
                SettingRow(
                    icon = Icons.Filled.Gavel,
                    iconTint = T.Brand,
                    title = "字体授权",
                    value = "SIL OFL 1.1"
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "通过 Shizuku 以 shell 身份写入系统户外亮度开关",
                fontSize = 11.sp, fontFamily = NotoFamily, color = sub,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun formatRemain(ms: Long): String {
    val t = ms / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    return if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
