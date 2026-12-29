package com.example.livestockfarm // Use your project's package name

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.*

/** Animated farm: day/night sky, drifting clouds, barn, walking animals, tap coins. */
@Composable
fun FarmScene(e: FarmEngine, modifier: Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    val taps = remember { mutableStateListOf<Pair<Offset, Float>>() }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos {
            t = (it - start) / 1e9f
            taps.removeAll { tap -> t - tap.second > 1f }
        }
    }
    Canvas(modifier.pointerInput(Unit) {
        detectTapGestures { e.tapWork(); taps.add(it to t) }
    }) {
        val w = size.width
        val h = size.height
        val night = ((1 - cos(t / 90f * 2 * PI.toFloat())) / 2).pow(3)
        drawRect(Brush.verticalGradient(listOf(
            lerp(Color(0xFF4FB3FF), Color(0xFF0B1445), night),
            lerp(Color(0xFFD9F2FF), Color(0xFF5B4B8A), night))))
        drawCircle(lerp(Color(0x55FFE066), Color(0x33FFFFFF), night), h * .16f, Offset(w * .84f, h * .2f))
        drawCircle(lerp(Color(0xFFFFD83D), Color(0xFFF1F3FF), night), h * .09f, Offset(w * .84f, h * .2f))
        for (i in 0..11) drawCircle(Color.White.copy(alpha = night), 2f,
            Offset(w * ((i * .37f) % 1f), h * ((i * .13f) % .4f)))
        for (i in 0..2) {
            val x = (t * (12 + i * 6) + i * w * .4f) % (w * 1.3f) - w * .15f
            val y = h * (.14f + i * .09f)
            val c = Color.White.copy(alpha = .85f - night * .6f)
            drawOval(c, Offset(x, y), Size(h * .5f, h * .13f))
            drawCircle(c, h * .09f, Offset(x + h * .24f, y + h * .03f))
        }
        fun hill(top: Float, color: Color) {
            val p = Path().apply {
                moveTo(0f, h * top)
                cubicTo(w * .3f, h * (top - .2f), w * .65f, h * (top + .15f), w, h * (top - .08f))
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(p, lerp(color, Color(0xFF0E2430), night * .7f))
        }
        hill(.52f, Color(0xFF8BD06A))
        hill(.66f, Color(0xFF5DB548))
        // barn
        val bx = w * .06f
        val by = h * .40f
        val bw = h * .46f
        val roof = Path().apply {
            moveTo(bx - 8, by); lineTo(bx + bw * .2f, by - h * .14f); lineTo(bx + bw * .5f, by - h * .19f)
            lineTo(bx + bw * .8f, by - h * .14f); lineTo(bx + bw + 8, by); close()
        }
        drawRect(Color(0xFFC0392B), Offset(bx, by), Size(bw, h * .26f))
        drawPath(roof, Color(0xFF6D2118))
        drawRect(if (night > .5f) Color(0xFFFFD76A) else Color(0xFF5A2A1E),
            Offset(bx + bw * .32f, by + h * .08f), Size(bw * .36f, h * .18f))
        // fence
        val wood = Color(0xFFE9D3A5)
        for (i in 0..12) drawRect(wood, Offset(i * w / 12f, h * .66f), Size(h * .025f, h * .12f))
        drawRect(wood, Offset(0f, h * .69f), Size(w, h * .02f))
        drawRect(wood, Offset(0f, h * .735f), Size(w, h * .02f))
        // animals: up to 3 of each kind
        e.animals.forEachIndexed { k, a ->
            for (i in 0 until min(a.count, 3L).toInt()) {
                val seed = k * 1.7f + i * 2.9f
                val speed = .25f + (seed % 1f) * .25f
                val x = w * (.5f + .42f * sin(t * speed + seed))
                val y = h * (.79f + ((k * 3 + i * 5) % 9) * .022f)
                val hop = abs(sin(t * 5 + seed)) * h * .015f
                val right = cos(t * speed + seed) > 0
                drawOval(Color.Black.copy(alpha = .22f), Offset(x - h * .07f, y - h * .015f), Size(h * .14f, h * .035f))
                scale(if (right) -1f else 1f, 1f, Offset(x, y)) {
                    paint.textSize = h * .14f
                    drawContext.canvas.nativeCanvas.drawText(a.icon, x, y - hop, paint)
                }
            }
        }
        if (e.rushLeft > 0) drawRect(Color(0xFFFF8A00).copy(alpha = .12f + .08f * sin(t * 8)))
        taps.forEach { (pos, born) ->
            val age = (t - born).coerceIn(0f, 1f)
            paint.textSize = h * .13f
            paint.alpha = ((1 - age) * 255).toInt()
            drawContext.canvas.nativeCanvas.drawText("🪙 +", pos.x, pos.y - age * h * .3f, paint)
            paint.alpha = 255
        }
    }
}
