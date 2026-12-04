package com.example.foxy.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.foxy.R
import com.example.foxy.ui.theme.FoxyColors
import com.example.foxy.ui.theme.VeilTheme
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

enum class HomeTab(val label: String, val icon: ImageVector) {
    Home("Trang chủ", Icons.Rounded.Home),
    Servers("Máy chủ", Icons.Rounded.Public),
    Account("Tài khoản", Icons.Rounded.Person),
}

@Composable
fun HomeRoute(
    viewModel: HomeViewModel = viewModel(),
    onMenuClick: () -> Unit = {},
    onUpgradeClick: () -> Unit = {},
    onServerClick: () -> Unit = {},
    onTabSelected: (HomeTab) -> Unit = {},
    showBottomNav: Boolean = false,
    isDarkTheme: Boolean = true,
) {
    val state by viewModel.state.collectAsState()
    HomeScreen(
        state = state,
        onPowerClick = viewModel::onPowerClick,
        onMenuClick = onMenuClick,
        onUpgradeClick = onUpgradeClick,
        onServerClick = onServerClick,
        onTabSelected = onTabSelected,
        showBottomNav = showBottomNav,
        isDarkTheme = isDarkTheme,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onPowerClick: () -> Unit,
    onMenuClick: () -> Unit = {},
    onUpgradeClick: () -> Unit = {},
    onServerClick: () -> Unit = {},
    onTabSelected: (HomeTab) -> Unit = {},
    showBottomNav: Boolean = false,
    isDarkTheme: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val isOn = state.status == ConnectionStatus.Connected
    val isBusy = state.status == ConnectionStatus.Connecting

    val accentColor by animateColorAsState(
        targetValue = when {
            isOn -> FoxyColors.Orange
            isBusy -> FoxyColors.OrangeBright
            else -> FoxyColors.Muted
        },
        label = "hudAccent",
    )

    val inf = rememberInfiniteTransition(label = "hudPulse")
    val sweepAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep",
    )

    val cardShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
    val ctaShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FoxyColors.Bg)
            .statusBarsPadding()
            .padding(horizontal = 18.dp),
    ) {
        // ─── Top Header: HOME + Game Pill + Menu ───────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "HOME",
                    color = FoxyColors.Ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(FoxyColors.OrangeTint)
                        .border(1.dp, FoxyColors.Orange.copy(alpha = 0.5f), CutCornerShape(4.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "FOXY",
                        color = FoxyColors.Orange,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                    )
                }
            }

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(FoxyColors.Surface)
                        .border(1.dp, FoxyColors.Border, CutCornerShape(4.dp))
                        .clickable(onClick = onServerClick)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = state.serverCountryCode,
                        color = FoxyColors.Ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                    )
                }
            }
        }

        // ─── Status Strip: OFFLINE/CONNECTED + UPTIME ──────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(accentColor),
                )
                Text(
                    text = when {
                        isOn -> "ONLINE · PROTECTED"
                        isBusy -> "CONNECTING..."
                        else -> "OFFLINE"
                    },
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.4.sp,
                )
            }
            Text(
                text = if (state.elapsedSeconds > 0) formatDuration(state.elapsedSeconds) else "NEVER CONNECTED",
                color = FoxyColors.Muted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
            )
        }

        Spacer(Modifier.height(10.dp))

        // ─── Central HUD Corner-Bracket Frame ──────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable(enabled = !isBusy, onClick = onPowerClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bracketLen = 20.dp.toPx()
                val stroke = 1.8.dp.toPx()
                val bColor = if (isOn) FoxyColors.Orange.copy(alpha = 0.85f) else FoxyColors.Border

                // Top-left
                drawLine(bColor, Offset(0f, 0f), Offset(bracketLen, 0f), stroke, StrokeCap.Square)
                drawLine(bColor, Offset(0f, 0f), Offset(0f, bracketLen), stroke, StrokeCap.Square)
                // Top-right
                drawLine(bColor, Offset(size.width - bracketLen, 0f), Offset(size.width, 0f), stroke, StrokeCap.Square)
                drawLine(bColor, Offset(size.width, 0f), Offset(size.width, bracketLen), stroke, StrokeCap.Square)
                // Bottom-left
                drawLine(bColor, Offset(0f, size.height - bracketLen), Offset(0f, size.height), stroke, StrokeCap.Square)
                drawLine(bColor, Offset(0f, size.height), Offset(bracketLen, size.height), stroke, StrokeCap.Square)
                // Bottom-right
                drawLine(bColor, Offset(size.width - bracketLen, size.height), Offset(size.width, size.height), stroke, StrokeCap.Square)
                drawLine(bColor, Offset(size.width, size.height - bracketLen), Offset(size.width, size.height), stroke, StrokeCap.Square)

                // Radial HUD tick ring around emblem
                val cx = size.width / 2f
                val cy = size.height / 2f - 18.dp.toPx()
                val radius = minOf(size.width, size.height) * 0.34f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isOn) FoxyColors.Orange else Color.White).copy(alpha = if (isOn) 0.18f else 0.05f),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = radius * 1.45f,
                    ),
                    radius = radius * 1.45f,
                    center = Offset(cx, cy),
                )

                val tickCount = 36
                for (i in 0 until tickCount) {
                    val deg = i * (360f / tickCount) + if (isOn || isBusy) sweepAngle else 0f
                    val rad = Math.toRadians(deg.toDouble())
                    val inner = radius * 0.88f
                    val outer = if (i % 3 == 0) radius else radius * 0.94f
                    val tickColor = if (isOn) {
                        FoxyColors.Orange.copy(alpha = if (i % 3 == 0) 0.8f else 0.35f)
                    } else {
                        FoxyColors.Border.copy(alpha = if (i % 3 == 0) 0.9f else 0.45f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(cx + (cos(rad) * inner).toFloat(), cy + (sin(rad) * inner).toFloat()),
                        end = Offset(cx + (cos(rad) * outer).toFloat(), cy + (sin(rad) * outer).toFloat()),
                        strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.dp.toPx(),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_foxy_mark),
                    contentDescription = "Foxy Core",
                    modifier = Modifier.size(84.dp),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(if (isOn) FoxyColors.Orange else FoxyColors.Ink),
                )

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(3.dp)
                        .background(if (isOn) FoxyColors.Orange else FoxyColors.Ink),
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = state.serverName.uppercase(Locale.US),
                    color = FoxyColors.Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = when {
                        isOn -> "TUNNEL ACTIVE · OVERLAY READY"
                        isBusy -> "INITIALIZING VPN INTERFACE..."
                        else -> "TAP CORE OR BUTTON BELOW TO CONNECT"
                    },
                    color = FoxyColors.Muted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // ─── Target Row (matching KEY row in PHANTOM) ──────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(FoxyColors.Surface)
                .border(1.dp, FoxyColors.Border, cardShape)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "TARGET",
                    color = FoxyColors.Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = "${state.serverName} · ${state.serverHint}",
                    color = FoxyColors.Ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Box(
                modifier = Modifier
                    .clip(CutCornerShape(4.dp))
                    .background(FoxyColors.SurfaceElevated)
                    .border(1.dp, FoxyColors.Border, CutCornerShape(4.dp))
                    .clickable(onClick = onServerClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "SWITCH",
                    color = FoxyColors.OrangeBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // ─── 3-Column Tactical Stat Cards ──────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TacticalStatCard(
                label = "DOWNLINK",
                value = String.format(Locale.US, "%.1f Mbps", state.downMbps),
                modifier = Modifier.weight(1f),
            )
            TacticalStatCard(
                label = "UPLINK",
                value = String.format(Locale.US, "%.1f Mbps", state.upMbps),
                modifier = Modifier.weight(1f),
            )
            TacticalStatCard(
                label = "ENGINE",
                value = if (isOn) "ACTIVE" else "IDLE",
                valueColor = if (isOn) FoxyColors.Orange else FoxyColors.Muted,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(14.dp))

        // ─── Bottom Chamfered Orange CTA Bar ───────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ctaShape)
                .background(if (isOn) FoxyColors.SurfaceElevated else FoxyColors.Orange)
                .border(
                    width = if (isOn) 1.dp else 0.dp,
                    color = if (isOn) FoxyColors.Orange else Color.Transparent,
                    shape = ctaShape,
                )
                .clickable(enabled = !isBusy, onClick = onPowerClick)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(
                    text = when {
                        isOn -> "DISCONNECT VPN"
                        isBusy -> "CONNECTING..."
                        else -> "CONNECT FOXY VPN"
                    },
                    color = if (isOn) FoxyColors.Orange else FoxyColors.Bg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isOn) "tap to stop tunnel & floating overlay" else "starts protected tunnel & in-game hud",
                    color = if (isOn) FoxyColors.Muted else FoxyColors.Bg.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isOn) FoxyColors.Orange else FoxyColors.Bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = "Power",
                    tint = if (isOn) FoxyColors.Bg else FoxyColors.Orange,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TacticalStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = FoxyColors.Ink,
) {
    val shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(FoxyColors.Surface)
            .border(1.dp, FoxyColors.Border, shape)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            color = FoxyColors.Muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp,
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

@Composable
fun CountryFlag(code: String, size: Dp = 28.dp, modifier: Modifier = Modifier) {
    val shape = CutCornerShape(4.dp)
    Box(
        modifier = modifier
            .size(width = size, height = (size.value * 0.65f).dp)
            .clip(shape)
            .background(FoxyColors.OrangeTint)
            .border(1.dp, FoxyColors.Orange.copy(alpha = 0.65f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = code.uppercase(Locale.US),
            color = FoxyColors.Orange,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
fun SignalBars(level: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 1..4) {
            val active = i <= level
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((4 + i * 3).dp)
                    .background(if (active) FoxyColors.Orange else FoxyColors.Border),
            )
        }
    }
}

@Composable
fun FoxyBottomNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        Triple(0, "HOME", Icons.Rounded.Home),
        Triple(1, "FEATURES", Icons.Rounded.Tune),
        Triple(2, "MANAGE", Icons.Rounded.ViewAgenda),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0E12))
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(FoxyColors.Border),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (idx, label, icon) ->
                val selected = selectedTab == idx
                val tint = if (selected) FoxyColors.Orange else FoxyColors.Muted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .clickable { onSelectTab(idx) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(2.5.dp)
                            .background(if (selected) FoxyColors.Orange else Color.Transparent),
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = label,
                            color = tint,
                            fontSize = 9.5.sp,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
fun FeaturesScreen(
    boost: com.example.foxy.ui.overlay.BoostState,
    onBoostChange: (com.example.foxy.ui.overlay.BoostState) -> Unit,
    onTeleportTrigger: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FoxyColors.Bg)
            .statusBarsPadding()
            .padding(horizontal = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "FEATURES",
                color = FoxyColors.Ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
            )
            Box(
                modifier = Modifier
                    .clip(CutCornerShape(4.dp))
                    .background(FoxyColors.OrangeTint)
                    .border(1.dp, FoxyColors.Orange.copy(alpha = 0.5f), CutCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "PIGBOY ENGINE",
                    color = FoxyColors.Orange,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                )
            }
        }
        Text(
            text = "changes apply in real-time to active tunnel",
            color = FoxyColors.Muted,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        com.example.foxy.ui.overlay.BoostContent(
            boost = boost,
            onChange = onBoostChange,
            onTeleportTrigger = onTeleportTrigger,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        )
    }
}

@Composable
fun ManageScreen(
    selectedGame: GameOption,
    onSelectGame: (GameOption) -> Unit,
    isVip: Boolean,
    licenseKey: String,
    onAccountClick: () -> Unit,
    onAdvancedClick: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FoxyColors.Bg)
            .statusBarsPadding()
            .padding(horizontal = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "MANAGE",
                color = FoxyColors.Ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
            )
            Box(
                modifier = Modifier
                    .clip(CutCornerShape(4.dp))
                    .background(FoxyColors.Surface)
                    .border(1.dp, FoxyColors.Border, CutCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (isVip) "VIP" else "FREE",
                    color = FoxyColors.Orange,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                )
            }
        }

        // THIS DEVICE / KEY STATUS card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(FoxyColors.Surface)
                .border(1.dp, FoxyColors.Border, cardShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "THIS DEVICE",
                    color = FoxyColors.Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "BOUND",
                    color = FoxyColors.Orange,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Text(
                text = if (licenseKey.isBlank()) "NO ACTIVE KEY" else licenseKey,
                color = FoxyColors.Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
            )
        }

        Spacer(Modifier.height(12.dp))

        // TARGET GAME selector
        Text(
            text = "TARGET GAME",
            color = FoxyColors.Muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GameOption.entries.forEach { game ->
                val selected = game == selectedGame
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CutCornerShape(6.dp))
                        .background(if (selected) FoxyColors.OrangeTint else FoxyColors.Surface)
                        .border(
                            1.dp,
                            if (selected) FoxyColors.Orange else FoxyColors.Border,
                            CutCornerShape(6.dp),
                        )
                        .clickable { onSelectGame(game) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = game.code,
                        color = if (selected) FoxyColors.Orange else FoxyColors.Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ACCOUNT & SETTINGS rows
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ManageActionRow(
                tag = "A",
                title = "ACCOUNT & LICENSE",
                subtitle = "Xem thông tin gói và key kích hoạt",
                onClick = onAccountClick,
            )
            ManageActionRow(
                tag = "S",
                title = "SETTINGS & LANGUAGE",
                subtitle = "Ngôn ngữ, giao diện, tùy chọn kết nối",
                onClick = onAdvancedClick,
            )
        }

        Spacer(Modifier.weight(1f))

        // LOG OUT button (red tactical button matching PHANTOM Screenshot 5)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Color(0x22EF4444))
                .border(1.dp, FoxyColors.Danger.copy(alpha = 0.65f), cardShape)
                .clickable(onClick = onLogout)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "LOG OUT",
                color = FoxyColors.Danger,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp,
            )
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ManageActionRow(
    tag: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(FoxyColors.Surface)
            .border(1.dp, FoxyColors.Border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CutCornerShape(4.dp))
                .background(FoxyColors.SurfaceElevated)
                .border(1.dp, FoxyColors.Border, CutCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tag,
                color = FoxyColors.Orange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = FoxyColors.Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
            )
            Text(
                text = subtitle,
                color = FoxyColors.Muted,
                fontSize = 11.sp,
            )
        }
        Text(
            text = "›",
            color = FoxyColors.Muted,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewHomeScreen() = VeilTheme {
    HomeScreen(
        state = HomeUiState(status = ConnectionStatus.Idle),
        onPowerClick = {},
    )
}
