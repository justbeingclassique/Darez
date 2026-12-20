package com.dareapp.truthordare

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private class Geo(val w: Float, val h: Float) {
    val cx = w / 2f
    val horizon = h * 0.30f
    val rx = min(w * 0.33f, h * 0.42f)
    val sy = 0.38f
    val ry = rx * sy
    val cy = h * 0.60f
    val th = ry * 0.24f
    val seatX = rx * 1.2f
    val seatY = ry * 1.2f
}

private class Person(val i: Int, val pos: Offset, val r: Float, val front: Boolean)

private val skins = listOf(0xFFF1C27D, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524, 0xFFFFDBAC, 0xFF6B4423)
private val hairs = listOf(0xFF2B1B0E, 0xFF5A3825, 0xFFB5651D, 0xFF111111, 0xFFD4A76A, 0xFF7A1F1F)
private val shirts = listOf(0xFF3B82F6, 0xFFEF4444, 0xFF10B981, 0xFFF59E0B, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6, 0xFF64748B)

@Composable
fun TableScene(
    names: List<String>,
    current: Int,
    highlight: Boolean,
    rotation: () -> Float,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val wallTop = cs.background
    val wallBot = cs.surface
    val tint = cs.primary
    val tint2 = cs.secondary
    val onTint = cs.onPrimary

    Box(modifier) {
        // Static room: drawn into its own layer, so the spinning bottle never forces it to redraw.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val g = Geo(size.width, size.height)
            drawRoom(g, wallTop, wallBot, tint, tint2)
            drawRugAndShadow(g, tint)
            val n = names.size
            val ps = (0 until n).map { i ->
                val a = i * 2.0 * PI / n
                val depth = (-cos(a)).toFloat()
                val sizeFactor = when {
                    n <= 3 -> 1.1f
                    n <= 6 -> 1.0f
                    n <= 9 -> 0.88f
                    else -> 0.76f
                }
                val r = g.rx * 0.072f * sizeFactor * (0.9f + 0.18f * depth)
                Person(
                    i,
                    Offset(g.cx + g.seatX * sin(a).toFloat(), g.cy - g.seatY * cos(a).toFloat()),
                    r,
                    depth > 0.02f
                )
            }
            for (p in ps.filter { !it.front }.sortedBy { it.pos.y }) {
                drawPerson(p, names[p.i], highlight && p.i == current, tint, onTint, measurer)
            }
            drawTable(g, tint2)
            drawLamp(g)
            for (p in ps.filter { it.front }.sortedBy { it.pos.y }) {
                drawPerson(p, names[p.i], highlight && p.i == current, tint, onTint, measurer)
            }
            drawRect(
                Brush.radialGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                    center = Offset(g.cx, g.cy),
                    radius = max(g.w, g.h) * 0.75f
                )
            )
        }
        // The bottle redraws every animation frame on its own layer.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val g = Geo(size.width, size.height)
            drawBottle(g, rotation(), tint)
        }
    }
}

private fun DrawScope.drawRoom(g: Geo, wallTop: Color, wallBot: Color, tint: Color, tint2: Color) {
    // back wall
    drawRect(
        Brush.verticalGradient(listOf(wallTop, lerp(wallBot, tint, 0.10f)), startY = 0f, endY = g.horizon),
        size = Size(g.w, g.horizon)
    )
    val pw = g.w / 5f
    for (i in 0 until 5) {
        drawRoundRect(
            Color.White.copy(alpha = 0.05f),
            topLeft = Offset(i * pw + pw * 0.12f, g.horizon * 0.30f),
            size = Size(pw * 0.76f, g.horizon * 0.62f),
            cornerRadius = CornerRadius(6f),
            style = Stroke(2f)
        )
    }
    drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, g.horizon - g.h * 0.015f), Size(g.w, g.h * 0.015f))
    for (sx in listOf(g.w * 0.12f, g.w * 0.88f)) {
        val c = Offset(sx, g.horizon * 0.5f)
        drawCircle(
            Brush.radialGradient(listOf(tint2.copy(alpha = 0.55f), Color.Transparent), center = c, radius = g.rx * 0.5f),
            radius = g.rx * 0.5f,
            center = c
        )
        drawCircle(Color(0xFFFFF3C4), radius = g.rx * 0.035f, center = c)
    }
    // floor
    drawRect(
        Brush.verticalGradient(
            listOf(lerp(Color(0xFF1B110B), tint, 0.08f), Color(0xFF0B0705)),
            startY = g.horizon,
            endY = g.h
        ),
        topLeft = Offset(0f, g.horizon),
        size = Size(g.w, g.h - g.horizon)
    )
    for (k in -9..9) {
        drawLine(
            Color.White.copy(alpha = 0.05f),
            Offset(g.cx + k * g.w * 0.03f, g.horizon),
            Offset(g.cx + k * g.w * 0.20f, g.h),
            strokeWidth = 1.5f
        )
    }
    for (i in 1..9) {
        val f = i / 9f
        val y = g.horizon + (g.h - g.horizon) * f * f
        drawLine(Color.Black.copy(alpha = 0.25f), Offset(0f, y), Offset(g.w, y), strokeWidth = 2f)
    }
}

private fun DrawScope.drawRugAndShadow(g: Geo, tint: Color) {
    val rugC = lerp(tint, Color.Black, 0.65f)
    val c = Offset(g.cx, g.cy + g.ry * 0.15f)
    drawOval(rugC.copy(alpha = 0.9f), Offset(c.x - g.rx * 1.55f, c.y - g.ry * 1.55f), Size(g.rx * 3.1f, g.ry * 3.1f))
    for (k in 1..3) {
        val s = 1.55f - k * 0.16f
        drawOval(
            tint.copy(alpha = 0.22f),
            Offset(c.x - g.rx * s, c.y - g.ry * s),
            Size(g.rx * 2f * s, g.ry * 2f * s),
            style = Stroke(3f)
        )
    }
    for (k in 0..3) {
        val s = 1.06f + k * 0.04f
        drawOval(
            Color.Black.copy(alpha = 0.16f),
            Offset(g.cx - g.rx * s, g.cy + g.th * 1.2f - g.ry * s),
            Size(g.rx * 2f * s, g.ry * 2f * s)
        )
    }
}

private fun DrawScope.drawTable(g: Geo, tint2: Color) {
    val c = Offset(g.cx, g.cy)
    // thickness: bottom ellipse + side wall + top ellipse
    drawOval(Color(0xFF2C170A), Offset(c.x - g.rx, c.y + g.th - g.ry), Size(g.rx * 2f, g.ry * 2f))
    drawRect(
        Brush.horizontalGradient(
            0f to Color(0xFF2C170A), 0.35f to Color(0xFF6A3E1D), 0.65f to Color(0xFF55300F), 1f to Color(0xFF241208),
            startX = c.x - g.rx, endX = c.x + g.rx
        ),
        topLeft = Offset(c.x - g.rx, c.y),
        size = Size(g.rx * 2f, g.th)
    )
    drawOval(
        Brush.radialGradient(
            listOf(Color(0xFFA9703E), Color(0xFF7C4C26), Color(0xFF4A2A12)),
            center = Offset(c.x - g.rx * 0.2f, c.y - g.ry * 0.3f),
            radius = g.rx * 1.2f
        ),
        Offset(c.x - g.rx, c.y - g.ry),
        Size(g.rx * 2f, g.ry * 2f)
    )
    for (k in 1..9) {
        val s = k / 10f
        drawOval(
            Color.Black.copy(alpha = if (k % 2 == 0) 0.10f else 0.05f),
            Offset(c.x - g.rx * s, c.y - g.ry * s),
            Size(g.rx * 2f * s, g.ry * 2f * s),
            style = Stroke(1.5f)
        )
    }
    // polished front rim
    drawArc(
        Color.White.copy(alpha = 0.35f), 15f, 150f, false,
        Offset(c.x - g.rx, c.y - g.ry), Size(g.rx * 2f, g.ry * 2f), style = Stroke(3f)
    )
    // pool of mood light on the wood
    withTransform({ scale(1f, g.sy, c) }) {
        drawCircle(
            Brush.radialGradient(listOf(tint2.copy(alpha = 0.38f), Color.Transparent), center = c, radius = g.rx * 0.95f),
            radius = g.rx * 0.95f,
            center = c
        )
    }
}

private fun DrawScope.drawLamp(g: Geo) {
    val lampY = g.h * 0.11f
    val cone = Path().apply {
        moveTo(g.cx - g.rx * 0.07f, lampY + g.rx * 0.06f)
        lineTo(g.cx + g.rx * 0.07f, lampY + g.rx * 0.06f)
        lineTo(g.cx + g.rx * 0.95f, g.cy)
        lineTo(g.cx - g.rx * 0.95f, g.cy)
        close()
    }
    drawPath(cone, Brush.verticalGradient(listOf(Color(0x55FFE6A8), Color(0x00FFE6A8)), startY = lampY, endY = g.cy))
    drawLine(Color(0xFF111111), Offset(g.cx, 0f), Offset(g.cx, lampY), strokeWidth = 3f)
    val shade = Path().apply {
        moveTo(g.cx - g.rx * 0.07f, lampY)
        lineTo(g.cx + g.rx * 0.07f, lampY)
        lineTo(g.cx + g.rx * 0.17f, lampY + g.rx * 0.08f)
        lineTo(g.cx - g.rx * 0.17f, lampY + g.rx * 0.08f)
        close()
    }
    drawPath(
        shade,
        Brush.horizontalGradient(
            0f to Color(0xFF1A1A1A), 0.5f to Color(0xFF5A5A5A), 1f to Color(0xFF1A1A1A),
            startX = g.cx - g.rx * 0.17f, endX = g.cx + g.rx * 0.17f
        )
    )
    val bulb = Offset(g.cx, lampY + g.rx * 0.085f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xCCFFF1C4), Color.Transparent), center = bulb, radius = g.rx * 0.3f),
        radius = g.rx * 0.3f,
        center = bulb
    )
    drawCircle(Color(0xFFFFF6D6), radius = g.rx * 0.04f, center = bulb)
}

private fun DrawScope.drawPerson(
    p: Person,
    name: String,
    active: Boolean,
    tint: Color,
    onTint: Color,
    measurer: TextMeasurer
) {
    val r = p.r
    val c = p.pos
    val skin = Color(skins[(p.i * 5 + 2) % skins.size])
    val hair = Color(hairs[(p.i * 7 + 1) % hairs.size])
    val shirt = Color(shirts[(p.i * 3) % shirts.size])
    val head = Offset(c.x, c.y - r * 1.25f)
    val faceVisible = !p.front

    drawOval(Color.Black.copy(alpha = 0.35f), Offset(c.x - r * 1.7f, c.y + r * 0.9f), Size(r * 3.4f, r * 0.9f))
    if (active) {
        drawCircle(
            Brush.radialGradient(listOf(tint.copy(alpha = 0.55f), Color.Transparent), center = head, radius = r * 3.2f),
            radius = r * 3.2f,
            center = head
        )
    }
    val bodyTop = c.y - r * 0.35f
    drawRoundRect(
        Brush.verticalGradient(
            listOf(lerp(shirt, Color.White, 0.15f), lerp(shirt, Color.Black, 0.35f)),
            startY = bodyTop,
            endY = bodyTop + r * 1.9f
        ),
        Offset(c.x - r * 1.45f, bodyTop),
        Size(r * 2.9f, r * 1.9f),
        CornerRadius(r * 0.9f)
    )
    drawRect(lerp(skin, Color.Black, 0.2f), Offset(c.x - r * 0.3f, head.y + r * 0.6f), Size(r * 0.6f, r * 0.8f))
    drawCircle(
        Brush.radialGradient(
            listOf(lerp(skin, Color.White, 0.15f), lerp(skin, Color.Black, 0.25f)),
            center = Offset(head.x - r * 0.3f, head.y - r * 0.3f),
            radius = r * 1.6f
        ),
        radius = r,
        center = head
    )
    if (faceVisible) {
        drawArc(hair, 190f, 160f, true, Offset(head.x - r * 1.04f, head.y - r * 1.04f), Size(r * 2.08f, r * 2.08f))
        drawCircle(Color(0xFF1A1A1A), r * 0.09f, Offset(head.x - r * 0.38f, head.y - r * 0.02f))
        drawCircle(Color(0xFF1A1A1A), r * 0.09f, Offset(head.x + r * 0.38f, head.y - r * 0.02f))
        drawArc(
            Color(0xFF5A2A20), 20f, 140f, false,
            Offset(head.x - r * 0.4f, head.y + r * 0.02f), Size(r * 0.8f, r * 0.5f),
            style = Stroke(r * 0.07f)
        )
    } else {
        drawCircle(skin, r * 0.18f, Offset(head.x - r * 1.0f, head.y + r * 0.1f))
        drawCircle(skin, r * 0.18f, Offset(head.x + r * 1.0f, head.y + r * 0.1f))
        drawCircle(hair, radius = r * 1.02f, center = head)
        drawCircle(Color.White.copy(alpha = 0.10f), r * 0.5f, Offset(head.x - r * 0.3f, head.y - r * 0.4f))
    }
    // name tag
    val label: TextLayoutResult = measurer.measure(
        text = name,
        style = TextStyle(fontFamily = AppFont, fontWeight = FontWeight.SemiBold, fontSize = (r * 0.62f).toSp()),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = max(10, (r * 7f).toInt()))
    )
    val lw = label.size.width.toFloat()
    val lh = label.size.height.toFloat()
    val padX = r * 0.35f
    val padY = r * 0.15f
    val lx = head.x - lw / 2f
    val ly = head.y - r * 1.05f - lh - padY * 2f
    drawRoundRect(
        if (active) tint else Color.Black.copy(alpha = 0.55f),
        Offset(lx - padX, ly - padY),
        Size(lw + padX * 2f, lh + padY * 2f),
        CornerRadius((lh + padY * 2f) / 2f)
    )
    drawText(label, color = if (active) onTint else Color.White, topLeft = Offset(lx, ly))
}

private fun DrawScope.drawBottle(g: Geo, aDeg: Float, tint: Color) {
    val len = g.rx * 0.78f
    val w = len * 0.27f
    val hw = w / 2f
    val nw = w * 0.17f
    val path = Path().apply {
        moveTo(-hw * 0.92f, len / 2f)
        lineTo(hw * 0.92f, len / 2f)
        quadraticBezierTo(hw, len / 2f, hw, len / 2f - w * 0.15f)
        lineTo(hw, -len * 0.06f)
        cubicTo(hw, -len * 0.17f, nw, -len * 0.18f, nw, -len * 0.28f)
        lineTo(nw, -len / 2f + len * 0.045f)
        lineTo(nw * 1.2f, -len / 2f + len * 0.045f)
        lineTo(nw * 1.2f, -len / 2f)
        lineTo(-nw * 1.2f, -len / 2f)
        lineTo(-nw * 1.2f, -len / 2f + len * 0.045f)
        lineTo(-nw, -len / 2f + len * 0.045f)
        lineTo(-nw, -len * 0.28f)
        cubicTo(-nw, -len * 0.18f, -hw, -len * 0.17f, -hw, -len * 0.06f)
        lineTo(-hw, len / 2f - w * 0.15f)
        quadraticBezierTo(-hw, len / 2f, -hw * 0.92f, len / 2f)
        close()
    }
    val rad = Math.toRadians(aDeg.toDouble())
    // the glint slides across the glass as the bottle turns under a fixed light
    val dot = (-0.6 * cos(rad) - 0.8 * sin(rad)).toFloat()
    val hp = (0.5f + 0.28f * dot).coerceIn(0.22f, 0.78f)
    val centre = Offset(g.cx, g.cy - w * 0.02f)

    // soft shadow on the wood, offset away from the lamp
    for ((dx, dy, al) in listOf(Triple(w * 0.16f, w * 0.24f, 0.30f), Triple(w * 0.10f, w * 0.14f, 0.20f))) {
        withTransform({
            translate(centre.x + dx, centre.y + dy)
            scale(1f, g.sy, Offset.Zero)
            rotate(aDeg, Offset.Zero)
        }) {
            drawPath(path, Color.Black.copy(alpha = al))
        }
    }

    withTransform({
        translate(centre.x, centre.y)
        scale(1f, g.sy, Offset.Zero)
        rotate(aDeg, Offset.Zero)
    }) {
        val glass = Brush.horizontalGradient(
            0f to Color(0xFF061E0D),
            (hp - 0.28f).coerceAtLeast(0.08f) to Color(0xFF145A24),
            hp to Color(0xFF3DA351),
            (hp + 0.30f).coerceAtMost(0.92f) to Color(0xFF145A24),
            1f to Color(0xFF061E0D),
            startX = -hw, endX = hw
        )
        drawPath(path, glass)
        clipPath(path) {
            // paper label with a tinted band
            val lt = len * 0.04f
            val lb = len * 0.30f
            drawRect(
                Brush.horizontalGradient(
                    0f to Color(0xFFB9AC88),
                    hp to Color(0xFFF4ECD6),
                    1f to Color(0xFF9C8F6C),
                    startX = -hw, endX = hw
                ),
                Offset(-hw, lt), Size(w, lb - lt)
            )
            drawRect(tint.copy(alpha = 0.92f), Offset(-hw, lt), Size(w, len * 0.07f))
            drawCircle(tint.copy(alpha = 0.85f), w * 0.11f, Offset(0f, len * 0.18f))
            drawCircle(Color(0xFFF4ECD6), w * 0.05f, Offset(0f, len * 0.18f))
            // foil cap
            drawRect(
                Brush.horizontalGradient(
                    0f to Color(0xFF8C6A12), hp to Color(0xFFF7E08A), 1f to Color(0xFF8C6A12),
                    startX = -nw * 1.2f, endX = nw * 1.2f
                ),
                Offset(-nw * 1.3f, -len / 2f), Size(nw * 2.6f, len * 0.06f)
            )
            // specular streaks
            val sx = -hw + hp * w
            drawRoundRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f)),
                    startY = -len * 0.02f, endY = len * 0.42f
                ),
                Offset(sx - w * 0.035f, -len * 0.02f), Size(w * 0.07f, len * 0.42f), CornerRadius(w * 0.035f)
            )
            drawRoundRect(
                Color.White.copy(alpha = 0.45f),
                Offset(nw * (hp * 2f - 1f) - nw * 0.12f, -len * 0.46f), Size(nw * 0.24f, len * 0.17f), CornerRadius(nw * 0.12f)
            )
        }
        drawPath(path, Color.Black.copy(alpha = 0.45f), style = Stroke(2f))
    }
}
