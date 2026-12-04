package com.example.foxy.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.foxy.ui.theme.VeilColors

private val CardBg = Color.White.copy(alpha = 0.07f)
private val Soft = Color(0xFF9FB3B6)

/**
 * Toàn bộ tính năng network / freeze port từ Pigboy Proxy 3.3.10.
 */
data class BoostState(
    val manualFreeze: Boolean = false,
    val autoFreeze: Boolean = false,
    val aimLag: Boolean = false,
    val scopeFreeze: Boolean = false,
    val ghost: Boolean = false,
    val under: Boolean = false,
    val wall: Boolean = false,
    val magnet: Boolean = false,
    val teleport: Boolean = false,
    val speed: Int = 3,
    val teleportState: Int = 0,
)

/** Nội dung tab "Tăng tốc" — thay thế Chế độ ghim bằng bộ Features của Pigboy. */
@Composable
internal fun BoostContent(
    boost: BoostState,
    onChange: (BoostState) -> Unit,
    onTeleportTrigger: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    Column(
        modifier
            .fillMaxSize()
            .clip(androidx.compose.foundation.shape.CutCornerShape(8.dp))
            .background(Color(0xFF0B0B0D).copy(alpha = 0.85f))
            .border(1.dp, Color(0xFF26262F), androidx.compose.foundation.shape.CutCornerShape(8.dp))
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
        SectionHeader("01–04 · FREEZE PROTOCOL")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FeatureToggleCard(
                index = "01",
                title = "FREEZE",
                subtitle = "Nút nổi khóa vị trí",
                checked = boost.manualFreeze,
                onToggle = { onChange(boost.copy(manualFreeze = it)) },
                modifier = Modifier.weight(1f),
            )
            FeatureToggleCard(
                index = "02",
                title = "AUTO FREEZE",
                subtitle = "Tự động đóng băng",
                checked = boost.autoFreeze,
                onToggle = { onChange(boost.copy(autoFreeze = it)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FeatureToggleCard(
                index = "03",
                title = "AIM LAG",
                subtitle = "Giữ vị trí khi bắn",
                checked = boost.aimLag,
                onToggle = { onChange(boost.copy(aimLag = it)) },
                modifier = Modifier.weight(1f),
            )
            FeatureToggleCard(
                index = "04",
                title = "SCOPE FREEZE",
                subtitle = "Giữ vị trí khi ngắm",
                checked = boost.scopeFreeze,
                onToggle = { onChange(boost.copy(scopeFreeze = it)) },
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader("05–08 · NETWORK")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FeatureToggleCard(
                index = "05",
                title = "MAGNETIC",
                subtitle = "Kéo hướng ngắm bắn/scope",
                checked = boost.magnet,
                onToggle = { onChange(boost.copy(magnet = it)) },
                modifier = Modifier.weight(1f),
            )
            FeatureToggleCard(
                index = "06",
                title = "GHOST HACKER",
                subtitle = "LOCK POS.",
                checked = boost.ghost,
                onToggle = { onChange(boost.copy(ghost = it)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FeatureToggleCard(
                index = "07",
                title = "UNDER PLAYER",
                subtitle = "Chui đất (nhả khi bắn)",
                checked = boost.under,
                onToggle = { onChange(boost.copy(under = it)) },
                modifier = Modifier.weight(1f),
            )
            FeatureToggleCard(
                index = "08",
                title = "WALL PASS",
                subtitle = "Xuyên tường theo hướng nhìn",
                checked = boost.wall,
                onToggle = { onChange(boost.copy(wall = it)) },
                modifier = Modifier.weight(1f),
            )
        }

        val tpStatusLabel = when (boost.teleportState) {
            1 -> "HOLDING (${boost.speed}x)"
            2 -> "REPLAYING..."
            else -> "READY (${boost.speed}x)"
        }
        FeatureToggleCard(
            index = "09",
            title = "TELEPORT",
            subtitle = "Giữ & phát lại · $tpStatusLabel",
            checked = boost.teleport,
            onToggle = { onChange(boost.copy(teleport = it, teleportState = if (it) boost.teleportState else 0)) },
            modifier = Modifier.fillMaxWidth(),
        )

        if (boost.teleport) {
            val tpButtonText = when (boost.teleportState) {
                1 -> "Phát lại (${boost.speed}x)"
                2 -> "Hủy phát lại"
                else -> "Bắt đầu giữ"
            }
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CardBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tốc độ phát lại", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${boost.speed}x", color = VeilColors.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (boost.teleportState == 1) Color(0xFFEF4444) else VeilColors.Accent)
                                .clickable(role = Role.Button, onClick = onTeleportTrigger)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                tpButtonText,
                                color = if (boost.teleportState == 1) Color.White else VeilColors.Ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Slider(
                    value = boost.speed.toFloat(),
                    onValueChange = { onChange(boost.copy(speed = it.toInt().coerceIn(1, 10))) },
                    valueRange = 1f..10f,
                    steps = 8,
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
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 10.sp,
        letterSpacing = 0.8.sp,
        fontWeight = FontWeight.Bold,
        color = Soft,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
    )
}

@Composable
private fun FeatureToggleCard(
    index: String,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = androidx.compose.foundation.shape.CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp)
    Row(
        modifier
            .heightIn(min = 46.dp)
            .clip(cardShape)
            .background(if (checked) Color(0xFF1A120D) else Color(0xFF121216))
            .border(
                1.dp,
                if (checked) VeilColors.Accent.copy(alpha = 0.85f) else Color(0xFF26262F),
                cardShape,
            )
            .toggleable(value = checked, role = Role.Switch, onValueChange = onToggle)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    index,
                    color = if (checked) VeilColors.Accent else Color(0xFF6B6B78),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                )
                Text(
                    title,
                    color = Color(0xFFF4F4F6),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                )
            }
            Text(subtitle, color = Color(0xFF7E7E8C), fontSize = 9.5.sp)
        }
        // Blocky industrial toggle switch (matching PHANTOM screenshots 3 & 4)
        Box(
            Modifier
                .size(34.dp, 18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (checked) VeilColors.Accent else Color(0xFF1E1E26))
                .border(1.dp, if (checked) VeilColors.Accent else Color(0xFF32323D), RoundedCornerShape(2.dp))
                .padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .size(14.dp)
                    .background(if (checked) Color(0xFF0B0B0D) else Color(0xFF6B6B78), RoundedCornerShape(1.dp)),
            )
        }
    }
}
