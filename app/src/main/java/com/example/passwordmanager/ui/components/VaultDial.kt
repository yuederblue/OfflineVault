package com.example.passwordmanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.passwordmanager.ui.theme.LocalVaultPalette
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 保险柜拨盘：0–99 的刻度和数字，顶部一个固定的黄铜指示标。
 * [rotation] 是拨盘转过的角度（度），由调用方做动画。
 */
@Composable
fun VaultDial(
    rotation: Float,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val palette = LocalVaultPalette.current
    val measurer = rememberTextMeasurer()
    val brass = cs.primary
    val ink = cs.onSurfaceVariant
    val tickMinor = palette.muted.copy(alpha = 0.55f)
    val numberStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        color = ink
    )

    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val outer = min(size.width, size.height) / 2f
        val indexH = outer * 0.07f
        val rim = outer - indexH - outer * 0.03f
        val face = rim * 0.92f

        // 外圈：只是一圈细边，深度靠表面颜色的层级
        drawCircle(color = palette.dialRim, radius = rim, center = c)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.dialFace, palette.dialRim),
                center = c,
                radius = face
            ),
            radius = face,
            center = c
        )
        drawCircle(
            color = palette.hairline,
            radius = rim,
            center = c,
            style = Stroke(width = 1f)
        )

        // 顶部固定的指示三角
        val tri = Path().apply {
            moveTo(c.x, c.y - rim + indexH * 0.2f)
            lineTo(c.x - indexH * 0.7f, c.y - rim - indexH)
            lineTo(c.x + indexH * 0.7f, c.y - rim - indexH)
            close()
        }
        drawPath(tri, color = brass)

        // 可转动的部分：刻度和数字
        rotate(degrees = rotation, pivot = c) {
            for (i in 0 until 100) {
                val major = i % 10 == 0
                val mid = i % 5 == 0
                val len = when {
                    major -> face * 0.12f
                    mid -> face * 0.08f
                    else -> face * 0.05f
                }
                val angle = Math.toRadians(i * 3.6 - 90.0)
                val r1 = face * 0.96f
                val r0 = r1 - len
                val start = Offset(c.x + (r0 * cos(angle)).toFloat(), c.y + (r0 * sin(angle)).toFloat())
                val end = Offset(c.x + (r1 * cos(angle)).toFloat(), c.y + (r1 * sin(angle)).toFloat())
                drawLine(
                    color = if (major) ink else tickMinor,
                    start = start,
                    end = end,
                    strokeWidth = if (major) 2.5f else 1.5f,
                    cap = StrokeCap.Round
                )
            }

            for (n in 0 until 10) {
                val label = (n * 10).toString()
                val layout = measurer.measure(label, numberStyle)
                val angleDeg = n * 36f
                val angle = Math.toRadians(angleDeg - 90.0)
                val rr = face * 0.70f
                val p = Offset(c.x + (rr * cos(angle)).toFloat(), c.y + (rr * sin(angle)).toFloat())
                rotate(degrees = angleDeg, pivot = p) {
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            p.x - layout.size.width / 2f,
                            p.y - layout.size.height / 2f
                        )
                    )
                }
            }

            // 转盘把手上的一道刻线，跟着转，能看出拨盘在动
            val hub = face * 0.26f
            drawLine(
                color = brass,
                start = Offset(c.x, c.y - hub),
                end = Offset(c.x, c.y - hub * 1.7f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }

        // 中心把手
        val hub = face * 0.26f
        drawCircle(color = palette.dialRim, radius = hub, center = c)
        drawCircle(color = palette.hairline, radius = hub, center = c, style = Stroke(width = 1f))
        drawCircle(color = brass, radius = hub * 0.22f, center = c)
    }
}
