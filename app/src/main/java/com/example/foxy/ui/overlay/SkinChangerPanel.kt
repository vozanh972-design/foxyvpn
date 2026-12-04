package com.example.foxy.ui.overlay

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.foxy.ui.theme.VeilColors
import org.json.JSONArray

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

/** Đọc catalog & cache ảnh trực tiếp từ APK assets/skins/ (0ms, không cần mạng). */
private object SkinAssetStore {
    @Volatile
    private var cachedCatalog: List<SkinItem>? = null
    @Volatile
    private var cachedMaxim: ImageBitmap? = null
    private val iconCache = LruCache<Int, ImageBitmap>(120)

    fun getCatalog(context: Context): List<SkinItem> {
        cachedCatalog?.let { return it }
        synchronized(this) {
            cachedCatalog?.let { return it }
            val list = ArrayList<SkinItem>(1024)
            runCatching {
                val jsonStr = context.assets.open("skins/catalog.json").bufferedReader().use { it.readText() }
                val arr = JSONArray(jsonStr)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val cat = runCatching { SkinCategory.valueOf(obj.getString("c")) }.getOrNull() ?: continue
                    val gender = when (obj.optString("g", "B")) {
                        "M" -> SkinGender.MALE
                        "F" -> SkinGender.FEMALE
                        else -> null
                    }
                    list += SkinItem(
                        id = obj.getInt("id"),
                        name = obj.getString("n"),
                        category = cat,
                        gender = gender,
                    )
                }
            }
            cachedCatalog = list
            return list
        }
    }

    fun getMaximPreview(context: Context): ImageBitmap? {
        cachedMaxim?.let { return it }
        return runCatching {
            context.assets.open("skins/maxim_male.webp").use { s ->
                BitmapFactory.decodeStream(s)?.asImageBitmap()?.also { cachedMaxim = it }
            }
        }.getOrNull()
    }

    fun getIcon(context: Context, itemId: Int): ImageBitmap? {
        iconCache.get(itemId)?.let { return it }
        return runCatching {
            context.assets.open("skins/icons/$itemId.webp").use { s ->
                BitmapFactory.decodeStream(s)?.asImageBitmap()?.also { bmp ->
                    iconCache.put(itemId, bmp)
                }
            }
        }.getOrNull()
    }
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
    val context = LocalContext.current
    val allItems = remember(context) { SkinAssetStore.getCatalog(context) }
    val maximBmp = remember(context) { SkinAssetStore.getMaximPreview(context) }

    var page by remember(state.activeCategory, state.gender) { mutableIntStateOf(0) }
    val filtered = remember(allItems, state.activeCategory, state.gender) {
        allItems.filter { it.category == state.activeCategory && (it.gender == null || it.gender == state.gender) }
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

        // ── Phần chính: Cột trái Maxim Preview + Cột phải Lưới chọn đồ ──
        Row(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Cột trái: Ảnh nhân vật mẫu Maxim + trạng thái danh mục đang chọn
            Column(
                Modifier.weight(0.36f).fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SkinCardBg)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (maximBmp != null) {
                        Image(
                            bitmap = maximBmp,
                            contentDescription = "Maxim Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxHeight(),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                val currentPicked = state.selectedByCategory[state.activeCategory]
                Text(
                    "${state.activeCategory.label}: ${currentPicked?.name ?: "CHƯA CHỌN"}",
                    color = if (currentPicked != null) VeilColors.Accent else Color.White.copy(alpha = 0.7f),
                    fontSize = 9.sp,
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
                                    val iconBmp = remember(item.id) { SkinAssetStore.getIcon(context, item.id) }
                                    SkinGridCell(
                                        item = item,
                                        iconBmp = iconBmp,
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
    iconBmp: ImageBitmap?,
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
            .padding(5.dp),
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (iconBmp != null) {
                    Image(
                        bitmap = iconBmp,
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(2.dp),
                    )
                } else {
                    Icon(
                        item.category.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                    )
                }
            }
            Text(
                item.name,
                color = Color.White,
                fontSize = 8.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
