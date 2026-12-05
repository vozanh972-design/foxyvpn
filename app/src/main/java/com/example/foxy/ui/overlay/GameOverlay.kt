package com.example.foxy.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.foxy.R
import com.example.foxy.ui.home.CountryFlag
import com.example.foxy.ui.home.SignalBars
import com.example.foxy.ui.theme.VeilColors
import com.example.foxy.ui.theme.VeilTheme
import java.util.Locale
import kotlin.math.roundToInt

/** Tỉ lệ thu nhỏ mặc định của bảng (700x350 dp * 0.80 = 560x280 dp). */
const val PANEL_SCALE = 0.80f

private val CardBg = Color.White.copy(alpha = 0.07f)
private val Soft = Color(0xFF9FB3B6)
private val HeroInk = Color(0xFF10282B)
private val HeroInkSoft = Color(0xFF12423B)

data class GameOverlayState(
    val serverName: String = "Free Fire",
    val serverCountryCode: String = "FF",
    val signalLevel: Int = 3,
    val pingMs: Int = 38,
    val pingHistory: List<Int> = listOf(41, 37, 45, 33, 39, 31, 36, 34, 38),
    val expiryLabel: String = "—",
    val downloadMbps: Float = 13.5f,
    val uploadMbps: Float = 15.5f,
    val gamePriority: Boolean = true,
    val eagleEyeEnabled: Boolean = true,
    val distanceEnabled: Boolean = true,
    val boxEnabled: Boolean = false,
    val radarEnabled: Boolean = false,
    val radarV2Enabled: Boolean = false,
    val fovEnabled: Boolean = false,
    val fovRadiusDp: Float = 60f,
    val lineEnabled: Boolean = false,
    val playerCountEnabled: Boolean = false,
    val languageLabel: String = "Tiếng Việt",
    val isConnected: Boolean = true,
)

private val SkullIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Skull",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString(
            "M12 2C7.58 2 4 5.36 4 9.5c0 2.58 1.24 4.86 3.14 6.23V19c0 .55.45 1 1 1h1.2v-2.2h1.4V20h2.5v-2.2h1.4V20h1.2c.55 0 1-.45 1-1v-3.27C18.76 14.36 20 12.08 20 9.5 20 5.36 16.42 2 12 2zM8.8 13.2a1.7 1.7 0 1 1 0-3.4 1.7 1.7 0 0 1 0 3.4zm6.4 0a1.7 1.7 0 1 1 0-3.4 1.7 1.7 0 0 1 0 3.4z"
        ).toNodes(),
        fill = androidx.compose.ui.graphics.SolidColor(Color.White),
    ).build()
}

enum class OverlayTab(val icon: ImageVector, val label: String) {
    Home(Icons.Rounded.Home, "Trang chủ"),
    Aim(SkullIcon, "Aim"),
    Boost(Icons.Rounded.Bolt, "Tăng tốc"),
    EagleEye(Icons.Rounded.Visibility, "Mắt thần"),
    Settings(Icons.Rounded.Settings, "Cài đặt"),
}

/**
 * Bảng điều khiển VPN hiện trên game.
 * - expanded = false: chỉ hiện chip độ trễ nhỏ (chạm để mở, kéo để di chuyển).
 * - expanded = true: hiện bảng đầy đủ 700x350 dp theo tỉ lệ panelScale, widthScale, heightScale.
 */
@Composable
fun GameOverlay(
    state: GameOverlayState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onDismissOverlay: () -> Unit = {},
    onPriorityChange: (Boolean) -> Unit,
    onServerClick: () -> Unit,
    onLanguageClick: () -> Unit,
    tab: OverlayTab = OverlayTab.Home,
    onTabSelected: (OverlayTab) -> Unit = {},
    boost: BoostState = BoostState(),
    onBoostChange: (BoostState) -> Unit = {},
    onTeleportTrigger: () -> Unit = {},
    onEagleEyeChange: (Boolean) -> Unit = {},
    onDistanceChange: (Boolean) -> Unit = {},
    onBoxChange: (Boolean) -> Unit = {},
    onRadarChange: (Boolean) -> Unit = {},
    onRadarV2Change: (Boolean) -> Unit = {},
    onFovChange: (Boolean) -> Unit = {},
    onFovRadiusChange: (Float) -> Unit = {},
    onLineChange: (Boolean) -> Unit = {},
    onPlayerCountChange: (Boolean) -> Unit = {},
    widthScale: Float = 1.00f,
    heightScale: Float = 1.25f,
    onSizeChange: (Float, Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    panelScale: Float = PANEL_SCALE,
) {
    if (!expanded) {
        PingChip(state.pingMs, { onExpandedChange(true) }, modifier)
        return
    }
    val d = LocalDensity.current
    val panelW = (700f * widthScale).dp
    val panelH = (350f * heightScale).dp
    // Thu nhỏ cả dp lẫn sp theo panelScale và giữ kích thước chuẩn theo widthScale/heightScale.
    CompositionLocalProvider(LocalDensity provides Density(d.density * panelScale, d.fontScale)) {
        Row(
            modifier
                .requiredSize(panelW, panelH)
                .clip(androidx.compose.foundation.shape.CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp))
                .background(Color(0xFF0B0B0D).copy(alpha = 0.96f))
                .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Rail(tab, onTabSelected)
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TopBar(
                    state = state,
                    onCollapse = { onExpandedChange(false) },
                    onDismiss = onDismissOverlay,
                )
                val content = Modifier.weight(1f).fillMaxWidth()
                var aimEnabled by remember { mutableStateOf(false) }
                var aimPercent by remember { mutableIntStateOf(30) }
                var highAimConfirmed by remember { mutableStateOf(false) }
                when (tab) {
                    OverlayTab.Home -> HomeContent(state, onDisconnect, onPriorityChange, onServerClick, onLanguageClick, content)
                    OverlayTab.Aim -> AimContent(
                        enabled = aimEnabled,
                        percent = aimPercent,
                        highAimConfirmed = highAimConfirmed,
                        onToggle = { aimEnabled = it },
                        onPercentChange = { aimPercent = it },
                        onConfirmHighAim = { highAimConfirmed = true },
                        modifier = content,
                    )
                    OverlayTab.Boost -> BoostContent(boost, onBoostChange, onTeleportTrigger, content)
                    OverlayTab.EagleEye -> EagleEyeContent(
                        enabled = state.eagleEyeEnabled,
                        distanceEnabled = state.distanceEnabled,
                        boxEnabled = state.boxEnabled,
                        radarEnabled = state.radarEnabled,
                        radarV2Enabled = state.radarV2Enabled,
                        fovEnabled = state.fovEnabled,
                        fovRadiusDp = state.fovRadiusDp,
                        lineEnabled = state.lineEnabled,
                        playerCountEnabled = state.playerCountEnabled,
                        onToggle = onEagleEyeChange,
                        onDistanceToggle = onDistanceChange,
                        onBoxToggle = onBoxChange,
                        onRadarToggle = onRadarChange,
                        onRadarV2Toggle = onRadarV2Change,
                        onFovToggle = onFovChange,
                        onFovRadiusChange = onFovRadiusChange,
                        onLineToggle = onLineChange,
                        onPlayerCountToggle = onPlayerCountChange,
                        modifier = content,
                    )
                    OverlayTab.Settings -> SettingsContent(widthScale, heightScale, onSizeChange, content)
                }
            }
        }
    }
}

@Composable
private fun AimContent(
    enabled: Boolean,
    percent: Int,
    highAimConfirmed: Boolean,
    onToggle: (Boolean) -> Unit,
    onPercentChange: (Int) -> Unit,
    onConfirmHighAim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    var showWarning by remember { mutableStateOf(false) }
    var pendingPercent by remember { mutableIntStateOf(50) }
    val cardShape = androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)

    fun requestPercent(target: Int) {
        val snapped = target.coerceIn(0, 100)
        if (snapped >= 50 && !highAimConfirmed) {
            pendingPercent = snapped
            if (percent >= 50) onPercentChange(40)
            showWarning = true
        } else {
            showWarning = false
            onPercentChange(snapped)
        }
    }

    Column(
        modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(52.dp)
                .clip(cardShape)
                .background(if (enabled) Color(0xFF1A120D) else Color(0xFF121216))
                .border(1.dp, if (enabled) VeilColors.Accent else Color(0xFF26262F), cardShape)
                .toggleable(value = enabled, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("01 · AIM", color = Color(0xFFF4F4F6), fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                Text(
                    if (enabled) "Đang bật · Kéo tâm $percent%" else "Bật để chỉnh mức độ kéo tâm (%)",
                    color = Color(0xFF7E7E8C),
                    fontSize = 10.sp,
                )
            }
            Box(
                Modifier.size(34.dp, 18.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (enabled) VeilColors.Accent else Color(0xFF1E1E26))
                    .border(1.dp, if (enabled) VeilColors.Accent else Color(0xFF32323D), RoundedCornerShape(2.dp))
                    .padding(2.dp),
                contentAlignment = if (enabled) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.size(14.dp).background(if (enabled) Color(0xFF0B0B0D) else Color(0xFF6B6B78), RoundedCornerShape(1.dp)))
            }
        }

        if (enabled) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(cardShape)
                    .background(Color(0xFF121216))
                    .border(1.dp, Color(0xFF26262F), cardShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("MỨC ĐỘ AIM", color = Color(0xFFF4F4F6), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                    Text("$percent%", color = VeilColors.Accent, fontSize = 16.sp, fontWeight = FontWeight.Black)
                }
                Slider(
                    value = percent.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 10f).roundToInt() * 10).coerceIn(0, 100)
                        requestPercent(snapped)
                    },
                    valueRange = 0f..100f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = VeilColors.Accent,
                        activeTrackColor = VeilColors.Accent,
                        inactiveTrackColor = Color(0xFF26262F),
                        activeTickColor = Color(0xFF0B0B0D),
                        inactiveTickColor = Color(0xFF3A3A46),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                        },
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(0, 30, 50, 80, 100).forEach { p ->
                        val active = percent == p
                        Box(
                            Modifier.weight(1f)
                                .clip(androidx.compose.foundation.shape.CutCornerShape(4.dp))
                                .background(if (active) VeilColors.Accent else Color(0xFF18181E))
                                .border(1.dp, if (active) VeilColors.Accent else Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(4.dp))
                                .clickable { requestPercent(p) }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$p%",
                                color = if (active) Color(0xFF0B0B0D) else Color(0xFF9A9AA6),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }

            if (showWarning && !highAimConfirmed) {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(cardShape)
                        .background(Color(0xFF23130E))
                        .border(1.dp, Color(0xFFEF4444), cardShape)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "⚠ CẢNH BÁO MỨC CAO (≥ 50%)",
                        color = Color(0xFFEF4444),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        "Kéo lên $pendingPercent% có thể gây rung/giật tâm mạnh. Bạn có chắc muốn tiếp tục?",
                        color = Color(0xFFF4F4F6),
                        fontSize = 10.5.sp,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier.weight(1f)
                                .clip(androidx.compose.foundation.shape.CutCornerShape(4.dp))
                                .background(Color(0xFF18181E))
                                .border(1.dp, Color(0xFF3A3A46), androidx.compose.foundation.shape.CutCornerShape(4.dp))
                                .clickable { showWarning = false }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("HỦY", color = Color(0xFF9A9AA6), fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                        Box(
                            Modifier.weight(1f)
                                .clip(androidx.compose.foundation.shape.CutCornerShape(4.dp))
                                .background(VeilColors.Accent)
                                .clickable {
                                    onConfirmHighAim()
                                    showWarning = false
                                    onPercentChange(pendingPercent)
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("XÁC NHẬN", color = Color(0xFF0B0B0D), fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: GameOverlayState,
    onDisconnect: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onPriorityChange: (Boolean) -> Unit,
    onServerClick: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onLanguageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ServerCard(state, onServerClick)
        StatsCard(state, Modifier.weight(1f))
        DisconnectButton(state.isConnected, onDisconnect)
    }
}

@Composable
fun PingChip(
    @Suppress("UNUSED_PARAMETER") pingMs: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(44.dp)
            .clip(androidx.compose.foundation.shape.CutCornerShape(8.dp))
            .background(Color(0xFF0B0B0D).copy(alpha = 0.94f))
            .border(1.dp, VeilColors.Accent.copy(alpha = 0.8f), androidx.compose.foundation.shape.CutCornerShape(8.dp))
            .clickable(onClickLabel = "Mở bảng điều khiển", role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_foxy_logo),
            contentDescription = "Foxy VPN",
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun Rail(selected: OverlayTab, onSelect: (OverlayTab) -> Unit) {
    Column(
        Modifier.width(50.dp).fillMaxHeight()
            .clip(androidx.compose.foundation.shape.CutCornerShape(8.dp))
            .background(Color(0xFF121216))
            .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(8.dp))
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Tạm thời ẩn tab hình đầu lâu (Aim) theo yêu cầu
        OverlayTab.entries.filter { it != OverlayTab.Aim }.forEach { t ->
            val on = t == selected
            Box(
                Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CutCornerShape(5.dp))
                    .background(if (on) VeilColors.Accent.copy(alpha = 0.18f) else Color.Transparent)
                    .border(1.dp, if (on) VeilColors.Accent.copy(alpha = 0.65f) else Color.Transparent, androidx.compose.foundation.shape.CutCornerShape(5.dp))
                    .clickable(role = Role.Tab) { onSelect(t) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(t.icon, t.label, Modifier.size(20.dp), tint = if (on) VeilColors.Accent else Soft)
            }
        }
    }
}

@Composable
private fun TopBar(state: GameOverlayState, onCollapse: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(
                Modifier
                    .clip(androidx.compose.foundation.shape.CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp))
                    .background(Color(0xFF121216))
                    .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dotColor = if (state.isConnected) VeilColors.Accent else Color(0xFF7E7E8C)
                Box(Modifier.size(7.dp).background(dotColor))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Black)) {
                            append(if (state.isConnected) "ONLINE" else "OFFLINE")
                        }
                        append(" · " + state.serverName.uppercase(Locale.US))
                    },
                    color = Color(0xFFF4F4F6),
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp)
                    .clip(androidx.compose.foundation.shape.CutCornerShape(6.dp))
                    .background(Color(0xFF121216))
                    .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onCollapse),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Remove, "Thu gọn thành chip", Modifier.size(18.dp), tint = Color(0xFFF4F4F6)) }
            Box(
                Modifier.size(36.dp)
                    .clip(androidx.compose.foundation.shape.CutCornerShape(6.dp))
                    .background(Color(0xFF121216))
                    .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Tắt menu", Modifier.size(18.dp), tint = VeilColors.Accent) }
        }
    }
}

@Composable
private fun PingHero(state: GameOverlayState, modifier: Modifier = Modifier) {
    val quality = when {
        state.pingMs < 60 -> "Mạng ổn định"
        state.pingMs < 120 -> "Mạng trung bình"
        else -> "Mạng chậm"
    }
    Row(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF46C4AE), Color(0xFF2C8FA6))))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column {
            Text("ĐỘ TRỄ HIỆN TẠI", color = HeroInkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 60.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp)) { append(state.pingMs.toString()) }
                    withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold)) { append(" ms") }
                },
                color = HeroInk, lineHeight = 60.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                quality, color = HeroInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
        Sparkline(state.pingHistory, Modifier.size(130.dp, 50.dp))
    }
}

@Composable
private fun Sparkline(values: List<Int>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val lo = values.min(); val hi = values.max(); val span = (hi - lo).coerceAtLeast(1)
        val pad = 4.dp.toPx()
        val w = size.width - pad * 2; val h = size.height - pad * 2
        val pts = values.mapIndexed { i, v -> Offset(pad + w * i / (values.size - 1), pad + h * (1f - (v - lo).toFloat() / span)) }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, HeroInkSoft.copy(alpha = 0.75f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(HeroInkSoft, 4.dp.toPx(), pts.last())
    }
}

@Composable
private fun PriorityCard(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(CardBg)
            .border(BorderStroke(1.5.dp, if (checked) VeilColors.Accent.copy(alpha = 0.7f) else Color.Transparent), RoundedCornerShape(18.dp))
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).then(if (checked) Modifier.background(VeilColors.Accent) else Modifier.border(2.dp, Color(0xFF5B6E72), CircleShape)),
            contentAlignment = Alignment.Center,
        ) { if (checked) Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = VeilColors.Ink) }
        Column {
            Text("Ưu tiên gói game", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Giảm trễ khi giao tranh", color = Soft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LanguageCard(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(CardBg)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(28.dp).background(Color.White.copy(alpha = 0.1f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Public, null, Modifier.size(16.dp), tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text("Ngôn ngữ", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, color = Soft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp), tint = Soft)
    }
}

@Composable
private fun ServerCard(state: GameOverlayState, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .background(Color(0xFF121216))
            .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CountryFlag(state.serverCountryCode, 36.dp)
        Column(Modifier.weight(1f)) {
            Text(state.serverName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Tự động", color = Soft, fontSize = 12.sp)
        }
        SignalBars(level = state.signalLevel)
    }
}

@Composable
private fun EagleEyeContent(
    enabled: Boolean,
    distanceEnabled: Boolean,
    boxEnabled: Boolean,
    radarEnabled: Boolean,
    radarV2Enabled: Boolean,
    fovEnabled: Boolean,
    fovRadiusDp: Float,
    lineEnabled: Boolean,
    playerCountEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onDistanceToggle: (Boolean) -> Unit,
    onBoxToggle: (Boolean) -> Unit,
    onRadarToggle: (Boolean) -> Unit,
    onRadarV2Toggle: (Boolean) -> Unit,
    onFovToggle: (Boolean) -> Unit,
    onFovRadiusChange: (Float) -> Unit,
    onLineToggle: (Boolean) -> Unit,
    onPlayerCountToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val anyActive = enabled && (distanceEnabled || boxEnabled || radarEnabled || radarV2Enabled || fovEnabled || lineEnabled || playerCountEnabled)
    val view = LocalView.current
    val masterShape = androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
    val boxShape = androidx.compose.foundation.shape.CutCornerShape(8.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().height(50.dp)
                .clip(masterShape)
                .background(if (enabled) Color(0xFF1A120D) else Color(0xFF121216))
                .border(1.dp, if (enabled) VeilColors.Accent else Color(0xFF26262F), masterShape)
                .toggleable(value = enabled, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("00 · MẮT THẦN (ESP MOCO)", color = Color(0xFFF4F4F6), fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                Text(if (enabled) "Đang mở các chức năng bên dưới" else "Bật để sử dụng các mục bên dưới", color = Color(0xFF7E7E8C), fontSize = 10.sp)
            }
            Box(
                Modifier.size(34.dp, 18.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (enabled) VeilColors.Accent else Color(0xFF1E1E26))
                    .border(1.dp, if (enabled) VeilColors.Accent else Color(0xFF32323D), RoundedCornerShape(2.dp))
                    .padding(2.dp),
                contentAlignment = if (enabled) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.size(14.dp).background(if (enabled) Color(0xFF0B0B0D) else Color(0xFF6B6B78), RoundedCornerShape(1.dp)))
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(boxShape)
                .background(Color(0xFF0B0B0D).copy(alpha = 0.78f))
                .border(1.dp, if (anyActive) VeilColors.Accent.copy(alpha = 0.35f) else Color(0xFF26262F), boxShape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            EagleEyeOptionRow(
                index = "01",
                title = "KHOẢNG CÁCH",
                subtitle = "Hiện khoảng cách [ID] Xm và thanh máu",
                checked = distanceEnabled,
                onToggle = onDistanceToggle,
            )
            EagleEyeOptionRow(
                index = "02",
                title = "BÁO PLAYER",
                subtitle = "Hiện số lượng địch căn giữa phía trên",
                checked = playerCountEnabled,
                onToggle = onPlayerCountToggle,
            )
            EagleEyeOptionRow(
                index = "03",
                title = "KHUNG BOX",
                subtitle = "Hiện khung hộp phát sáng quanh mục tiêu",
                checked = boxEnabled,
                onToggle = onBoxToggle,
            )
            EagleEyeOptionRow(
                index = "04",
                title = "RADAR",
                subtitle = "Gom chấm tròn mục tiêu vào vòng radar",
                checked = radarEnabled,
                onToggle = onRadarToggle,
            )
            EagleEyeOptionRow(
                index = "05",
                title = "RADAR V2",
                subtitle = "Mũi tên + mét quanh vòng tâm FOV (360°)",
                checked = radarV2Enabled,
                onToggle = onRadarV2Toggle,
            )
            EagleEyeOptionRow(
                index = "06",
                title = "VÒNG TÂM FOV",
                subtitle = "Vòng tròn căn giữa màn hình",
                checked = fovEnabled,
                onToggle = onFovToggle,
            )
            if (fovEnabled) {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.CutCornerShape(6.dp))
                        .background(Color(0xFF121216))
                        .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(6.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("KÍCH THƯỚC VÒNG TÂM", color = Color(0xFFF4F4F6), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("${fovRadiusDp.roundToInt()} dp", color = VeilColors.Accent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                    Slider(
                        value = fovRadiusDp,
                        onValueChange = onFovRadiusChange,
                        valueRange = 20f..180f,
                        colors = SliderDefaults.colors(
                            thumbColor = VeilColors.Accent,
                            activeTrackColor = VeilColors.Accent,
                            inactiveTrackColor = Color(0xFF26262F),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    view.parent?.requestDisallowInterceptTouchEvent(true)
                                }
                            },
                    )
                }
            }
            EagleEyeOptionRow(
                index = "07",
                title = "ĐƯỜNG CHỈ (LINE)",
                subtitle = "Kẻ đường nối tới mục tiêu",
                checked = lineEnabled,
                onToggle = onLineToggle,
            )
        }
    }
}

@Composable
private fun EagleEyeOptionRow(
    index: String,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val rowShape = androidx.compose.foundation.shape.CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp)
            .clip(rowShape)
            .background(if (checked) Color(0xFF1A120D) else Color(0xFF121216))
            .border(1.dp, if (checked) VeilColors.Accent.copy(alpha = 0.85f) else Color(0xFF26262F), rowShape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onToggle)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    index,
                    color = if (checked) VeilColors.Accent else Color(0xFF6B6B78),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                )
                Text(title, color = Color(0xFFF4F4F6), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
            }
            Text(subtitle, color = Color(0xFF7E7E8C), fontSize = 10.sp)
        }
        Box(
            Modifier.size(34.dp, 18.dp).clip(RoundedCornerShape(2.dp))
                .background(if (checked) VeilColors.Accent else Color(0xFF1E1E26))
                .border(1.dp, if (checked) VeilColors.Accent else Color(0xFF32323D), RoundedCornerShape(2.dp))
                .padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(14.dp).background(if (checked) Color(0xFF0B0B0D) else Color(0xFF6B6B78), RoundedCornerShape(1.dp)))
        }
    }
}

@Composable
private fun SettingsContent(
    widthScale: Float,
    heightScale: Float,
    onSizeChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("KÍCH THƯỚC MENU", fontSize = 11.sp, letterSpacing = 0.8.sp, color = Soft)
            Text(
                "Đặt lại",
                color = VeilColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { onSizeChange(1.00f, 1.25f) }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        SizeSliderCard(
            label = "Chiều ngang",
            value = widthScale,
            onValueChange = { onSizeChange(it, heightScale) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        SizeSliderCard(
            label = "Chiều cao",
            value = heightScale,
            onValueChange = { onSizeChange(widthScale, it) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun SizeSliderCard(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val pct = (value * 100f).roundToInt()
    Column(
        modifier
            .clip(androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .background(Color(0xFF121216))
            .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("$pct%", color = VeilColors.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.75f..1.25f,
            colors = SliderDefaults.colors(
                thumbColor = VeilColors.Accent,
                activeTrackColor = VeilColors.Accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                },
        )
    }
}

@Composable
private fun StatsCard(state: GameOverlayState, modifier: Modifier = Modifier) {
    fun mbps(v: Float) = String.format(Locale.forLanguageTag("vi"), "%.1f Mb/s", v)
    Column(
        modifier.fillMaxWidth()
            .clip(androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .background(Color(0xFF121216))
            .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        StatRow("Còn lại", state.expiryLabel)
        StatRow("Tốc độ tải xuống", mbps(state.downloadMbps))
        StatRow("Tốc độ tải lên", mbps(state.uploadMbps))
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Soft, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DisconnectButton(isConnected: Boolean, onClick: () -> Unit) {
    val bg = if (isConnected) Color.Transparent else VeilColors.Accent
    val textAndIconColor = if (isConnected) Color.White else HeroInk
    val borderStroke = if (isConnected) Color.White.copy(alpha = 0.22f) else Color.Transparent

    Row(
        Modifier.fillMaxWidth().height(48.dp)
            .clip(androidx.compose.foundation.shape.CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
            .background(bg)
            .border(1.5.dp, borderStroke, androidx.compose.foundation.shape.CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(18.dp), tint = textAndIconColor)
        Text(
            if (isConnected) "Ngắt kết nối" else "Bật kết nối",
            color = textAndIconColor,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Preview(widthDp = 844, heightDp = 390)
@Composable
private fun PreviewExpanded() = VeilTheme {
    Box(Modifier.fillMaxSize().background(Color(0xFF101619)), contentAlignment = Alignment.Center) {
        GameOverlay(GameOverlayState(), true, {}, {}, {}, {}, {}, {})
    }
}

@Preview(widthDp = 300, heightDp = 100)
@Composable
private fun PreviewCollapsed() = VeilTheme {
    Box(Modifier.fillMaxSize().background(Color(0xFF101619)).padding(14.dp)) {
        GameOverlay(GameOverlayState(), false, {}, {}, {}, {}, {}, {})
    }
}

@Preview(widthDp = 844, heightDp = 390)
@Composable
private fun PreviewBoost() = VeilTheme {
    Box(Modifier.fillMaxSize().background(Color(0xFF101619)), contentAlignment = Alignment.Center) {
        GameOverlay(GameOverlayState(), true, {}, {}, {}, {}, {}, {}, tab = OverlayTab.Boost)
    }
}
