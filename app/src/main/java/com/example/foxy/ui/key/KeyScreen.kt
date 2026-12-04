package com.example.foxy.ui.key

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.foxy.R
import com.example.foxy.data.ResilientLicenseClient
import com.example.foxy.ui.theme.FoxyColors

@Composable
fun KeyScreen(
    onActivated: () -> Unit,
    onBuyClick: () -> Unit = {},
    viewModel: KeyViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.state.collectAsState()
    var keyInput by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(uiState.activated) {
        if (uiState.activated) {
            onActivated()
        }
    }

    fun submit() {
        val trimmed = keyInput.trim()
        if (trimmed.isEmpty() || uiState.isLoading) return
        keyboard?.hide()
        viewModel.onActivate(trimmed)
    }

    fun pasteFromClipboard() {
        if (uiState.isLoading) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
        if (!clip.isNullOrEmpty()) {
            keyInput = clip
            viewModel.onKeyChange(clip)
        }
    }

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val inputShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
    val ctaShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
    val canUnlock = keyInput.trim().isNotEmpty() && !uiState.isLoading

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoxyColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Top tactical notice banner + orange dashed hazard line (matching PHANTOM top bar)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF14110E)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(FoxyColors.Orange),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "!",
                        color = FoxyColors.Bg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Text(
                    text = "foxy tactical vpn · 5h free key per activation",
                    color = FoxyColors.OrangeBright,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.4.sp,
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
            ) {
                val dashW = 14.dp.toPx()
                val gapW = 10.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = FoxyColors.Orange.copy(alpha = 0.7f),
                        start = Offset(x, size.height / 2f),
                        end = Offset((x + dashW).coerceAtMost(size.width), size.height / 2f),
                        strokeWidth = size.height,
                    )
                    x += dashW + gapW
                }
            }
        }

        // Top-right badge (VN / FREE KEY)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(CutCornerShape(4.dp))
                    .background(FoxyColors.Surface)
                    .border(1.dp, FoxyColors.Border, CutCornerShape(4.dp))
                    .clickable { openUrl(ResilientLicenseClient.GET_KEY_URL) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "GET FREE KEY",
                    color = FoxyColors.Orange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                )
            }
        }

        Spacer(Modifier.weight(0.9f))

        // Center Brand Hero: Foxy Emblem + FOXY + Tagline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(210.dp)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            FoxyColors.Orange.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                    ),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.ic_foxy_mark),
                    contentDescription = "Foxy Logo",
                    modifier = Modifier.size(88.dp),
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(FoxyColors.Orange),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "FOXY",
                    color = FoxyColors.Ink,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "NO ACCOUNT. NO PASSWORD. JUST YOUR KEY.",
                    color = FoxyColors.Muted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.4.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.weight(1.0f))

        // Key Entry Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(FoxyColors.Orange),
                )
                Text(
                    text = "ACCESS KEY",
                    color = FoxyColors.Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Chamfered Key Input + PASTE Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(inputShape)
                    .background(FoxyColors.Surface)
                    .border(
                        1.dp,
                        if (uiState.error != null) FoxyColors.Danger else FoxyColors.Border,
                        inputShape,
                    )
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (keyInput.isEmpty()) {
                        Text(
                            text = "FOXY-XXXX-XXXX-XXXX",
                            color = FoxyColors.Muted.copy(alpha = 0.55f),
                            fontSize = 15.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                        )
                    }
                    BasicTextField(
                        value = keyInput,
                        onValueChange = {
                            if (!uiState.isLoading) {
                                keyInput = it
                                viewModel.onKeyChange(it)
                            }
                        },
                        singleLine = true,
                        enabled = !uiState.isLoading,
                        cursorBrush = SolidColor(FoxyColors.Orange),
                        textStyle = TextStyle(
                            color = FoxyColors.Ink,
                            fontSize = 15.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done,
                            autoCorrectEnabled = false,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(FoxyColors.SurfaceElevated)
                        .border(1.dp, FoxyColors.Border, CutCornerShape(4.dp))
                        .clickable(enabled = !uiState.isLoading, onClick = ::pasteFromClipboard)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "PASTE",
                        color = FoxyColors.Ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                    )
                }
            }

            if (uiState.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = uiState.error ?: "",
                    color = FoxyColors.Danger,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Spacer(Modifier.height(16.dp))

            // Primary Chamfered Orange UNLOCK Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(ctaShape)
                    .background(
                        if (canUnlock) FoxyColors.Orange else FoxyColors.Orange.copy(alpha = 0.35f),
                    )
                    .clickable(enabled = canUnlock, onClick = ::submit),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (uiState.isLoading) "VERIFYING..." else "UNLOCK",
                    color = FoxyColors.Bg,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.5.sp,
                )
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "no key? ",
                    color = FoxyColors.Muted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = "get free key",
                    color = FoxyColors.OrangeBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { openUrl(ResilientLicenseClient.GET_KEY_URL) },
                )
                Text(
                    text = "  ·  ",
                    color = FoxyColors.Muted,
                    fontSize = 12.sp,
                )
                Text(
                    text = "telegram",
                    color = FoxyColors.Ink.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable { openUrl("https://t.me") },
                )
                Text(
                    text = "  ·  ",
                    color = FoxyColors.Muted,
                    fontSize = 12.sp,
                )
                Text(
                    text = "zalo",
                    color = FoxyColors.Ink.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable { openUrl("https://zalo.me") },
                )
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = "your time starts when you connect.",
                color = FoxyColors.Muted.copy(alpha = 0.65f),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(22.dp))
        }
    }
}
