package com.example.passwordmanager.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import com.example.passwordmanager.ui.theme.LocalVaultPalette
import com.example.passwordmanager.ui.theme.MonoMeta
import com.example.passwordmanager.ui.theme.vaultFieldColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private data class PickerSeed(
    val h: Float,
    val s: Float,
    val v: Float,
    val r: Int,
    val g: Int,
    val b: Int
)

private fun seedFromArgb(accentArgb: Int): PickerSeed {
    if (accentArgb == 0) return PickerSeed(39f, 0.54f, 0.79f, 201, 164, 92)
    val rr = AndroidColor.red(accentArgb)
    val gg = AndroidColor.green(accentArgb)
    val bb = AndroidColor.blue(accentArgb)
    val hsv = FloatArray(3)
    AndroidColor.RGBToHSV(rr, gg, bb, hsv)
    return PickerSeed(hsv[0], hsv[1], hsv[2], rr, gg, bb)
}

private fun hsvToArgbOpaque(h: Float, s: Float, v: Float): Int {
    val argb = AndroidColor.HSVToColor(
        floatArrayOf(h.coerceIn(0f, 359.99f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    )
    return argb or (0xFF shl 24)
}

private fun parseRgbInput(text: String): Triple<Int, Int, Int>? {
    val parts = text.split(',', '，', ';', ' ').mapNotNull { it.trim().toIntOrNull() }
    return if (parts.size >= 3) Triple(parts[0], parts[1], parts[2]) else null
}

private fun parseHexToArgbOpaque(text: String): Int? {
    val t = text.trim().removePrefix("#").uppercase()
    if (t.length != 6 && t.length != 8) return null
    return try {
        val v = t.toLong(16)
        when (t.length) {
            6 -> (0xFF shl 24) or v.toInt()
            8 -> v.toInt()
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

/** 预设标记色：都压低了饱和度，放在石墨底色上不刺眼 */
private val PresetColors = listOf(
    0xFFC9A45C.toInt(), // 黄铜
    0xFFD9822B.toInt(), // 琥珀
    0xFFD4574E.toInt(), // 砖红
    0xFFC2588F.toInt(), // 玫红
    0xFF5B8DEF.toInt(), // 钴蓝
    0xFF3FA7A0.toInt(), // 青绿
    0xFF6BA368.toInt(), // 苔绿
    0xFF8A8F98.toInt()  // 石板灰
)

@Composable
private fun Swatch(
    color: Color?,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val palette = LocalVaultPalette.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.border(2.dp, cs.onSurface, CircleShape)
                else Modifier
            )
            .clickable(role = Role.RadioButton, onClickLabel = contentDescription, onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(color ?: cs.surfaceContainerHigh)
                .then(
                    if (color == null) Modifier.border(1.dp, palette.hairline, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (color == null) {
                // “无” 用一道斜线表示
                Canvas(Modifier.fillMaxSize()) {
                    drawLine(
                        color = palette.muted,
                        start = Offset(size.width * 0.25f, size.height * 0.75f),
                        end = Offset(size.width * 0.75f, size.height * 0.25f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            } else if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun AccentColorPicker(
    accentArgb: Int,
    onAccentArgbChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val palette = LocalVaultPalette.current
    val seed = remember(accentArgb) { seedFromArgb(accentArgb) }
    val isPreset = accentArgb == 0 || PresetColors.contains(accentArgb)
    var showCustom by remember { mutableStateOf(!isPreset) }

    var hue by remember(accentArgb) { mutableFloatStateOf(seed.h) }
    var sat by remember(accentArgb) { mutableFloatStateOf(seed.s) }
    var value by remember(accentArgb) { mutableFloatStateOf(seed.v) }
    var hexInput by remember(accentArgb) {
        mutableStateOf(if (accentArgb == 0) "" else String.format("#%06X", accentArgb and 0xFFFFFF))
    }
    var rgbInput by remember(accentArgb) {
        mutableStateOf(if (accentArgb == 0) "" else "${seed.r},${seed.g},${seed.b}")
    }

    fun applyHsv() {
        val argb = hsvToArgbOpaque(hue, sat, value)
        hexInput = String.format("#%06X", argb and 0xFFFFFF)
        rgbInput = "${AndroidColor.red(argb)},${AndroidColor.green(argb)},${AndroidColor.blue(argb)}"
        onAccentArgbChange(argb)
    }

    val previewColor = Color(hsvToArgbOpaque(hue, sat, value))
    val sliderColors = SliderDefaults.colors(
        thumbColor = previewColor,
        activeTrackColor = previewColor,
        inactiveTrackColor = cs.surfaceContainerHigh
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Swatch(
                color = null,
                selected = accentArgb == 0,
                contentDescription = "不设置颜色",
                onClick = { onAccentArgbChange(0) }
            )
            PresetColors.forEach { argb ->
                Swatch(
                    color = Color(argb),
                    selected = accentArgb == argb,
                    contentDescription = String.format("#%06X", argb and 0xFFFFFF),
                    onClick = { onAccentArgbChange(argb) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (accentArgb == 0) "未设置"
                else String.format("#%06X", accentArgb and 0xFFFFFF),
                style = MonoMeta,
                color = palette.muted,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { showCustom = !showCustom }) {
                Text(
                    if (showCustom) "收起自定义" else "自定义颜色",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (showCustom) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cs.surfaceContainerLow)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .align(Alignment.CenterHorizontally)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                fun updateHueAt(offset: Offset) {
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    val dx = offset.x - c.x
                                    val dy = offset.y - c.y
                                    val innerR = min(size.width, size.height) * 0.12f
                                    if (hypot(dx, dy) < innerR) return
                                    val deg =
                                        (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0 + 360.0) % 360.0
                                    hue = deg.toFloat()
                                    applyHsv()
                                }
                                detectDragGestures(
                                    onDragStart = { updateHueAt(it) }
                                ) { change, _ ->
                                    updateHueAt(change.position)
                                }
                            }
                            .pointerInput(Unit) {
                                fun updateHueAt(offset: Offset) {
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    val dx = offset.x - c.x
                                    val dy = offset.y - c.y
                                    val innerR = min(size.width, size.height) * 0.12f
                                    if (hypot(dx, dy) < innerR) return
                                    val deg =
                                        (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0 + 360.0) % 360.0
                                    hue = deg.toFloat()
                                    applyHsv()
                                }
                                detectTapGestures(onTap = { updateHueAt(it) })
                            }
                    ) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val stroke = 20.dp.toPx()
                        val radius = min(size.width, size.height) / 2f - stroke / 2f
                        val segments = 72
                        val sweep = 360f / segments
                        for (i in 0 until segments) {
                            val start = i * sweep - 90f
                            val midHue = (i * sweep + sweep / 2f) % 360f
                            val col = Color(AndroidColor.HSVToColor(floatArrayOf(midHue, sat.coerceAtLeast(0.35f), value.coerceAtLeast(0.6f))))
                            drawArc(
                                color = col,
                                startAngle = start,
                                sweepAngle = sweep + 0.5f,
                                useCenter = false,
                                topLeft = Offset(c.x - radius, c.y - radius),
                                size = Size(radius * 2, radius * 2),
                                style = Stroke(width = stroke)
                            )
                        }
                        drawCircle(color = previewColor, radius = radius * 0.5f, center = c)
                        val knobAngle = Math.toRadians((hue - 90f).toDouble())
                        val kx = c.x + (radius * cos(knobAngle)).toFloat()
                        val ky = c.y + (radius * sin(knobAngle)).toFloat()
                        drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(kx, ky))
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.3f),
                            radius = 9.dp.toPx(),
                            center = Offset(kx, ky),
                            style = Stroke(1.5.dp.toPx())
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("饱和度", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Slider(
                    value = sat,
                    onValueChange = {
                        sat = it
                        applyHsv()
                    },
                    valueRange = 0f..1f,
                    colors = sliderColors
                )
                Text("明度", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Slider(
                    value = value,
                    onValueChange = {
                        value = it
                        applyHsv()
                    },
                    valueRange = 0f..1f,
                    colors = sliderColors
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { input ->
                            hexInput = input
                            parseHexToArgbOpaque(input)?.let { argb -> onAccentArgbChange(argb) }
                        },
                        label = { Text("色值") },
                        placeholder = { Text("#C9A45C") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        colors = vaultFieldColors()
                    )
                    OutlinedTextField(
                        value = rgbInput,
                        onValueChange = { input ->
                            rgbInput = input
                            parseRgbInput(input)?.let { (rr, gg, bb) ->
                                val argb = (0xFF shl 24) or
                                    (rr.coerceIn(0, 255) shl 16) or
                                    (gg.coerceIn(0, 255) shl 8) or
                                    bb.coerceIn(0, 255)
                                onAccentArgbChange(argb)
                            }
                        },
                        label = { Text("RGB") },
                        placeholder = { Text("201,164,92") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        colors = vaultFieldColors()
                    )
                }
            }
        }
    }
}
