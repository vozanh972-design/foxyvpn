package com.example.foxy.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Masks
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.foxy.ui.theme.VeilColors

enum class SkinCategory(val label: String, val icon: ImageVector) {
    HEAD("HEAD", Icons.Rounded.Face),
    FACE("FACE", Icons.Rounded.Face),
    GLASS("GLASS", Icons.Rounded.Visibility),
    SHOES("SHOES", Icons.Rounded.AccessibilityNew),
    MASK("MASK", Icons.Rounded.Masks),
    SHIRT("SHIRT", Icons.Rounded.Checkroom),
    PANTS("PANTS", Icons.Rounded.AccessibilityNew),
}

enum class SkinGender(val label: String) {
    MALE("MALE"),
    FEMALE("FEMALE"),
}

data class SkinItem(
    val id: Int,
    val name: String,
    val category: SkinCategory,
    val gender: SkinGender? = null,
    val tag: String = "",
)

data class SkinChangerState(
    val gender: SkinGender = SkinGender.MALE,
    val activeCategory: SkinCategory = SkinCategory.HEAD,
    val selectedByCategory: Map<SkinCategory, SkinItem> = emptyMap(),
    val appliedCount: Int = 0,
    val lastAppliedLabel: String = "",
) {
    val selectedCount: Int get() = selectedByCategory.size
}

/** Danh sách mẫu cho khung UI (sẽ nạp danh sách đầy đủ khi gắn Proxy/Data). */
private object SkinPreviewCatalog {
    val items: List<SkinItem> = listOf(
        // HEAD
        SkinItem(211000001, "Tóc Bạch Hổ", SkinCategory.HEAD, tag = "OB55"),
        SkinItem(211000002, "Mũ Rơm Vàng", SkinCategory.HEAD),
        SkinItem(211000003, "Tóc Quỷ Đỏ", SkinCategory.HEAD),
        SkinItem(211000004, "Mũ Lưỡi Trai Đỏ", SkinCategory.HEAD),
        SkinItem(211000005, "Tóc Bạc Samurai", SkinCategory.HEAD),
        SkinItem(211000006, "Mũ Cao Bồi Đen", SkinCategory.HEAD),
        SkinItem(211000007, "Tóc Ben 10", SkinCategory.HEAD, SkinGender.MALE, "NEW"),
        SkinItem(211000008, "Tóc Gwen", SkinCategory.HEAD, SkinGender.FEMALE, "NEW"),
        // FACE
        SkinItem(212000001, "Sơn Mặt Rồng", SkinCategory.FACE),
        SkinItem(212000002, "Vết Sẹo Chiến Binh", SkinCategory.FACE),
        SkinItem(212000003, "Mặt Nạ Băng", SkinCategory.FACE),
        // GLASS
        SkinItem(213000001, "Kính Râm Đen", SkinCategory.GLASS),
        SkinItem(213000002, "Kính Công Nghệ", SkinCategory.GLASS),
        SkinItem(213000003, "Kính Hồng Neon", SkinCategory.GLASS),
        // SHOES
        SkinItem(205000001, "Giày Ben 10", SkinCategory.SHOES, SkinGender.MALE, "NEW"),
        SkinItem(205000002, "Giày Đỏ Đen", SkinCategory.SHOES),
        SkinItem(205000003, "Ủng Thần Tốc", SkinCategory.SHOES),
        // MASK
        SkinItem(214000001, "Mặt Nạ Quỷ", SkinCategory.MASK),
        SkinItem(214000002, "Khẩu Trang Đen", SkinCategory.MASK),
        SkinItem(214000003, "Mặt Nạ Grey Matter", SkinCategory.MASK, tag = "NEW"),
        // SHIRT
        SkinItem(203000001, "Áo Ben Tennyson", SkinCategory.SHIRT, SkinGender.MALE, "NEW"),
        SkinItem(203000002, "Áo Gwen Tennyson", SkinCategory.SHIRT, SkinGender.FEMALE, "NEW"),
        SkinItem(203000003, "Áo Cao Bồi Hiện Đại", SkinCategory.SHIRT),
        SkinItem(203000004, "Áo Tình Yêu Vĩnh Cửu", SkinCategory.SHIRT),
        SkinItem(203000005, "Áo Khoác Hắc Ám", SkinCategory.SHIRT, tag = "OB55"),
        SkinItem(203000006, "Áo Sát Thủ Đỏ", SkinCategory.SHIRT),
        SkinItem(203000007, "Áo Giáp Thiên Hà", SkinCategory.SHIRT),
        // PANTS
        SkinItem(204000001, "Quần Ben Tennyson", SkinCategory.PANTS, SkinGender.MALE, "NEW"),
        SkinItem(204000002, "Quần Gwen Tennyson", SkinCategory.PANTS, SkinGender.FEMALE, "NEW"),
        SkinItem(204000003, "Quần Bò Đen", SkinCategory.PANTS),
        SkinItem(204000004, "Quần Thiên Thần", SkinCategory.PANTS),
    )

    fun forCategory(cat: SkinCategory, gender: SkinGender): List<SkinItem> =
        items.filter { it.category == cat && (it.gender == null || it.gender == gender) }
}

private val SkinCardBg = Color(0xFF141E21)
private val SkinAccent = Color(0xFFE03144)
private val SkinAccentSoft = Color(0x33E03144)

@Composable
fun SkinChangerContent(
    state: SkinChangerState,
    onStateChange: (SkinChangerState) -> Unit,
    onApplySkin: (SkinChangerState) -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by remember(state.activeCategory, state.gender) { mutableIntStateOf(0) }
    val filtered = remember(state.activeCategory, state.gender) {
        SkinPreviewCatalog.forCategory(state.activeCategory, state.gender)
    }
    val pageSize = 6
    val totalPages = ((filtered.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = page.coerceIn(0, totalPages - 1)
    val startIdx = safePage * pageSize
    val pageItems = filtered.drop(startIdx).take(pageSize)
    val rangeStart = if (filtered.isEmpty()) 0 else startIdx + 1
    val rangeEnd = startIdx + pageItems.size

    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // ── Thanh tiêu đề: SKIN CHANGER | 0/7 | MALE / FEMALE ──
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "SKIN CHANGER",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                )
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(SkinAccentSoft)
                        .border(1.dp, SkinAccent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        "${state.selectedCount}/7",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (state.lastAppliedLabel.isNotEmpty()) {
                    Text(
                        state.lastAppliedLabel,
                        color = VeilColors.Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SkinGender.entries.forEach { g ->
                    val on = g == state.gender
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp))
                            .background(if (on) SkinAccent else SkinCardBg)
                            .border(
                                1.dp,
                                if (on) SkinAccent else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(8.dp),
                            )
                            .clickable(role = Role.RadioButton) {
                                onStateChange(state.copy(gender = g))
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            g.label,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // ── 7 danh mục: HEAD / FACE / GLASS / SHOES / MASK / SHIRT / PANTS ──
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SkinCategory.entries.forEach { cat ->
                val active = cat == state.activeCategory
                val hasSelected = state.selectedByCategory.containsKey(cat)
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (active) SkinAccent else SkinCardBg)
                        .border(
                            1.dp,
                            when {
                                active -> SkinAccent
                                hasSelected -> VeilColors.Accent.copy(alpha = 0.65f)
                                else -> Color.White.copy(alpha = 0.12f)
                            },
                            RoundedCornerShape(8.dp),
                        )
                        .clickable(role = Role.Tab) {
                            onStateChange(state.copy(activeCategory = cat))
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        cat.label,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (hasSelected) {
                        Box(
                            Modifier.size(5.dp).background(
                                if (active) Color.White else VeilColors.Accent,
                                CircleShape,
                            )
                        )
                    }
                }
            }
        }

        // ── Phần chính: Cột trái Preview + Cột phải Lưới chọn đồ ──
        Row(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Cột trái: Khung Preview + trạng thái danh mục đang chọn
            Column(
                Modifier.weight(0.36f).fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SkinCardBg)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, SkinAccent.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.AccessibilityNew,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = Color.White.copy(alpha = 0.85f),
                    )
                }

                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SkinCategory.entries.forEach { cat ->
                        val picked = state.selectedByCategory[cat]
                        if (picked != null) {
                            Text(
                                "${cat.label}: ${picked.name}",
                                color = VeilColors.Accent,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                val currentPicked = state.selectedByCategory[state.activeCategory]
                Text(
                    "${state.activeCategory.label}: ${currentPicked?.name ?: "CHƯA CHỌN"}",
                    color = if (currentPicked != null) Color.White else Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Cột phải: Phân trang + Lưới 2x3 item
            Column(
                Modifier.weight(0.64f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Đang xem $rangeStart-$rangeEnd / ${filtered.size}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            Modifier.size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(SkinCardBg)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                .clickable(enabled = safePage > 0) { page = (safePage - 1).coerceAtLeast(0) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                null,
                                Modifier.size(14.dp),
                                tint = if (safePage > 0) Color.White else Color.White.copy(alpha = 0.3f),
                            )
                        }
                        Box(
                            Modifier.size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(SkinCardBg)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                .clickable(enabled = safePage < totalPages - 1) { page = (safePage + 1).coerceAtMost(totalPages - 1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                null,
                                Modifier.size(14.dp),
                                tint = if (safePage < totalPages - 1) Color.White else Color.White.copy(alpha = 0.3f),
                            )
                        }
                    }
                }

                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (rowIdx in 0 until 2) {
                        Row(
                            Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (colIdx in 0 until 3) {
                                val item = pageItems.getOrNull(rowIdx * 3 + colIdx)
                                if (item != null) {
                                    val isSelected = state.selectedByCategory[state.activeCategory]?.id == item.id
                                    SkinGridCell(
                                        item = item,
                                        selected = isSelected,
                                        onClick = {
                                            val nextMap = state.selectedByCategory.toMutableMap()
                                            if (isSelected) {
                                                nextMap.remove(state.activeCategory)
                                            } else {
                                                nextMap[state.activeCategory] = item
                                            }
                                            onStateChange(
                                                state.copy(
                                                    selectedByCategory = nextMap,
                                                    lastAppliedLabel = "",
                                                )
                                            )
                                        },
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Thanh nút dưới: RESET | APPLY SKIN ──
        Row(
            Modifier.fillMaxWidth().height(34.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.weight(0.36f).fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SkinCardBg)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) {
                        onStateChange(
                            state.copy(
                                selectedByCategory = emptyMap(),
                                appliedCount = 0,
                                lastAppliedLabel = "Đã reset",
                            )
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.RestartAlt, null, Modifier.size(14.dp), tint = Color.White)
                Spacer(Modifier.width(4.dp))
                Text("RESET", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                Modifier.weight(0.64f).fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SkinAccent)
                    .clickable(role = Role.Button) {
                        onApplySkin(
                            state.copy(
                                appliedCount = state.selectedCount,
                                lastAppliedLabel = if (state.selectedCount > 0) {
                                    "Đã lưu ${state.selectedCount}/7 món"
                                } else {
                                    "Chưa chọn món nào"
                                },
                            )
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = Color.White)
                Spacer(Modifier.width(5.dp))
                Text("APPLY SKIN", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun SkinGridCell(
    item: SkinItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) SkinAccentSoft else SkinCardBg)
            .border(
                BorderStroke(
                    if (selected) 1.5.dp else 1.dp,
                    if (selected) SkinAccent else Color.White.copy(alpha = 0.10f),
                ),
                RoundedCornerShape(10.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(6.dp),
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth()) {
                Icon(
                    item.category.icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp).align(Alignment.Center),
                    tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                )
                if (item.tag.isNotEmpty()) {
                    Text(
                        item.tag,
                        color = VeilColors.Accent,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
            Text(
                item.name,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
