package com.maiavision

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class UniversalColorPickerTarget(
    val title: String,
    val currentHex: String,
    val defaultHex: String,
    val showOpacity: Boolean = false,
    val currentOpacity: Float = 0.96f,
    val defaultOpacity: Float = 0.96f,
    val onApply: (hex: String, opacity: Float) -> Unit
)

internal fun parseHexColorSafe(hex: String, fallback: Color = Color(0xFF22D3EE)): Color {
    return runCatching { Color(AndroidColor.parseColor(hex.trim())) }.getOrElse { fallback }
}

internal fun colorToHex6(color: Color): String {
    val argb = color.toArgb()
    return String.format("#%06X", argb and 0xFFFFFF)
}

private fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val hsv = floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun colorToHsv(color: Color): Triple<Float, Float, Float> {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    return Triple(hsv[0], hsv[1], hsv[2])
}

@Composable
internal fun UniversalColorPickerDialog(
    target: UniversalColorPickerTarget,
    onDismiss: () -> Unit
) {
    val pal = LocalMvPalette.current
    val initialColor = remember(target) { parseHexColorSafe(target.currentHex) }
    val initHsv = remember(target) { colorToHsv(initialColor) }

    var hue by remember(target) { mutableFloatStateOf(initHsv.first) }
    var sat by remember(target) { mutableFloatStateOf(initHsv.second) }
    var value by remember(target) { mutableFloatStateOf(initHsv.third) }
    var opacity by remember(target) { mutableFloatStateOf(target.currentOpacity.coerceIn(0.25f, 1.0f)) }

    val activeColor = remember(hue, sat, value) { hsvToColor(hue, sat, value) }
    var hexInput by remember(target) { mutableStateOf(colorToHex6(initialColor)) }
    var hexError by remember { mutableStateOf(false) }

    fun syncFromColor(col: Color) {
        val (h, s, v) = colorToHsv(col)
        hue = h
        sat = s
        value = v
        hexInput = colorToHex6(col)
        hexError = false
    }

    fun syncHexFromHsv() {
        hexInput = colorToHex6(hsvToColor(hue, sat, value))
        hexError = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.scrim)
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) }
            .isolateOverlayTouches(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = pal.cardSurface,
            border = BorderStroke(1.2.dp, pal.primary.copy(alpha = 0.50f)),
            shadowElevation = 24.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 390.dp)
                .fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures { } }
                .isolateOverlayTouches()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(pal.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = pal.primary, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            val mvType = LocalMvTypography.current
                            val titleText = AppStrings.t(LocalAppBn.current, target.title)
                            Text(
                                text = titleText,
                                style = mvType.forText(mvType.sectionHeading, titleText),
                                color = pal.textPrimary
                            )
                            val subText = AppStrings.t(LocalAppBn.current, "Custom HSV / RGB / HEX Picker")
                            Text(
                                text = subText,
                                style = mvType.forText(mvType.captionRegular, subText),
                                color = pal.textSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = pal.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                // Live Arrow Preview Card on mini 2x2 board
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.elevatedSurface)
                        .border(1.dp, pal.subtleBorder, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                    ) {
                        val half = size.width / 2f
                        drawRect(pal.miniBoardLightSq, Offset(0f, 0f), Size(half, half))
                        drawRect(pal.miniBoardDarkSq, Offset(half, 0f), Size(half, half))
                        drawRect(pal.miniBoardDarkSq, Offset(0f, half), Size(half, half))
                        drawRect(pal.miniBoardLightSq, Offset(half, half), Size(half, half))

                        val drawCol = activeColor.copy(alpha = if (target.showOpacity) opacity else 0.96f)
                        val start = Offset(half * 0.45f, size.height - half * 0.45f)
                        val end = Offset(size.width - half * 0.42f, half * 0.42f)
                        val strokeW = size.minDimension * 0.14f
                        drawLine(
                            color = drawCol.copy(alpha = (drawCol.alpha * 0.30f)),
                            start = start,
                            end = end,
                            strokeWidth = strokeW * 1.9f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = drawCol,
                            start = start,
                            end = end,
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                        val headLen = strokeW * 1.95f
                        val head = Path().apply {
                            moveTo(end.x, end.y)
                            lineTo((end.x - headLen * cos(angle - 0.5)).toFloat(), (end.y - headLen * sin(angle - 0.5)).toFloat())
                            lineTo((end.x - headLen * cos(angle + 0.5)).toFloat(), (end.y - headLen * sin(angle + 0.5)).toFloat())
                            close()
                        }
                        drawPath(head, color = drawCol)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = AppStrings.t(LocalAppBn.current, "Live Preview"),
                            color = pal.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(activeColor.copy(alpha = if (target.showOpacity) opacity else 1f))
                                    .border(1.2.dp, pal.textPrimary.copy(alpha = 0.45f), CircleShape)
                            )
                            Text(
                                text = colorToHex6(activeColor) + if (target.showOpacity) " · ${(opacity * 100).roundToInt()}%" else "",
                                color = pal.primary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val rgbInt = activeColor.toArgb()
                        Text(
                            text = "RGB(${AndroidColor.red(rgbInt)}, ${AndroidColor.green(rgbInt)}, ${AndroidColor.blue(rgbInt)})",
                            color = pal.textMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // 2D Saturation-Value Canvas
                val huePureColor = remember(hue) { hsvToColor(hue, 1f, 1f) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                sat = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                                value = 1f - (pos.y / size.height.toFloat()).coerceIn(0f, 1f)
                                syncHexFromHsv()
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                sat = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                syncHexFromHsv()
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Brush.horizontalGradient(listOf(Color.White, huePureColor)))
                        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(Color.Black.copy(alpha = 0.55f), radius = 10.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
                        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx()))
                    }
                }

                // Hue Spectrum Slider Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(CircleShape)
                        .border(1.dp, pal.subtleBorder, CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                hue = ((pos.x / size.width.toFloat()).coerceIn(0f, 1f) * 360f)
                                syncHexFromHsv()
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * 360f)
                                syncHexFromHsv()
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val rainbow = listOf(
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00),
                            Color(0xFF00FF00),
                            Color(0xFF00FFFF),
                            Color(0xFF0000FF),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000)
                        )
                        drawRect(Brush.horizontalGradient(rainbow))
                        val hx = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawCircle(Color.Black.copy(alpha = 0.5f), radius = 9.dp.toPx(), center = Offset(hx, size.height / 2f), style = Stroke(width = 2.5.dp.toPx()))
                        drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(hx, size.height / 2f), style = Stroke(width = 2.dp.toPx()))
                    }
                }

                // HEX Input + Quick Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("HEX", color = pal.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    BasicTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val cleaned = raw.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                            hexInput = cleaned
                            val candidate = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                            if (candidate.length == 7) {
                                val parsed = runCatching { Color(AndroidColor.parseColor(candidate)) }.getOrNull()
                                if (parsed != null) {
                                    val (h, s, v) = colorToHsv(parsed)
                                    hue = h; sat = s; value = v
                                    hexError = false
                                } else {
                                    hexError = true
                                }
                            } else {
                                hexError = true
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = pal.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(pal.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.elevatedSurface)
                                    .border(1.dp, if (hexError) pal.danger else pal.subtleBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) { inner() }
                        }
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = pal.elevatedSurface,
                        border = BorderStroke(1.dp, pal.subtleBorder),
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                syncFromColor(parseHexColorSafe(target.defaultHex))
                                opacity = target.defaultOpacity.coerceIn(0.25f, 1f)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Default", tint = pal.warning, modifier = Modifier.size(15.dp))
                            Text(AppStrings.t(LocalAppBn.current, "Default"), color = pal.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Fine RGB Sliders
                val rgb = activeColor.toArgb()
                val rVal = AndroidColor.red(rgb)
                val gVal = AndroidColor.green(rgb)
                val bVal = AndroidColor.blue(rgb)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    RgbChannelSlider("R", rVal, Color(0xFFEF4444), pal.textSecondary, pal.elevatedSurface) { newR ->
                        syncFromColor(Color(AndroidColor.rgb(newR, gVal, bVal)))
                    }
                    RgbChannelSlider("G", gVal, Color(0xFF10B981), pal.textSecondary, pal.elevatedSurface) { newG ->
                        syncFromColor(Color(AndroidColor.rgb(rVal, newG, bVal)))
                    }
                    RgbChannelSlider("B", bVal, Color(0xFF3B82F6), pal.textSecondary, pal.elevatedSurface) { newB ->
                        syncFromColor(Color(AndroidColor.rgb(rVal, gVal, newB)))
                    }
                }

                // Optional Opacity Slider (e.g., Premove Opacity)
                if (target.showOpacity) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(AppStrings.t(LocalAppBn.current, "Opacity"), color = pal.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("${(opacity * 100f).roundToInt()}%", color = pal.primary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = opacity,
                            onValueChange = { opacity = it.coerceIn(0.25f, 1.0f) },
                            valueRange = 0.25f..1.0f,
                            modifier = Modifier.fillMaxWidth().height(28.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = pal.primary,
                                activeTrackColor = pal.primary,
                                inactiveTrackColor = pal.elevatedSurface
                            )
                        )
                    }
                }

                // Quick Preset Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val currentHex6 = colorToHex6(activeColor)
                    PRESET_ARROW_SWATCHES.take(8).forEach { hex ->
                        val isSel = currentHex6.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseHexColorSafe(hex))
                                .border(if (isSel) 2.2.dp else 1.dp, if (isSel) pal.textPrimary else pal.subtleBorder, CircleShape)
                                .clickable { syncFromColor(parseHexColorSafe(hex)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSel) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = pal.elevatedSurface,
                        border = BorderStroke(1.dp, pal.subtleBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onDismiss() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(AppStrings.t(LocalAppBn.current, "Cancel"), color = pal.textSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = pal.primary,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val finalHex = colorToHex6(activeColor)
                                target.onApply(finalHex, opacity.coerceIn(0.25f, 1.0f))
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = AppStrings.t(LocalAppBn.current, "Apply Color"),
                                color = if (pal.isDark) Color(0xFF06101D) else Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RgbChannelSlider(
    channel: String,
    value: Int,
    accent: Color,
    labelColor: Color,
    trackBg: Color,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(channel, color = accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(14.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f).height(26.dp),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = trackBg
            )
        )
        Text(value.toString(), color = labelColor, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.width(26.dp))
    }
}
