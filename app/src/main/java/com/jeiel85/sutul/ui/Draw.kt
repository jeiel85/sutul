package com.jeiel85.sutul.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.sutul.core.Motif
import com.jeiel85.sutul.core.Stitching

/** The room a hoop is worked in. */
class Room(val name: String, ground: Long, cloth: Long, ink: Long) { val ground = Color(ground); val cloth = Color(cloth); val ink = Color(ink) }
val ROOMS = listOf(Room("아침 볕", 0xFFF6F1E6, 0xFFFBF7EC, 0xFF3B352C), Room("등잔 밑", 0xFF2A2433, 0xFFEDE6D6, 0xFFF0EAF6), Room("대청마루", 0xFFE9DCC8, 0xFFFAF4E6, 0xFF45311F), Room("비 오는 날", 0xFFDCE6EA, 0xFFF7F5EE, 0xFF26363D))
val Motif.room get() = ROOMS[(number - 1) % ROOMS.size]
// Peony, indigo, leaf, plum, persimmon, teal.
private val THREADS = listOf(0xFFD9567A, 0xFF3F5E8C, 0xFF5E8F5A, 0xFF8A4F8C, 0xFFD9743F, 0xFF2F8C8C).map { Color(it) }
private val WOOD = Color(0xFFB98B5E)
private val THREAD_INK = Color(0xFF4A443A)
/** How wide the band for one clue number is, in cells. */
const val BAND = .56f

/** The cloth in its hoop, with a cross for every stitch and a dot for every cell marked empty. */
fun DrawScope.hoop(m: Motif, origin: Offset, c: Float, at: (Int) -> Int, glow: Float) {
    val room = m.room; val thread = THREADS[m.thread]; val side = m.size * c; val rim = c * .2f
    drawRoundRect(Color.Black.copy(alpha = .18f), origin - Offset(rim, rim - c * .08f), Size(side + 2 * rim, side + 2 * rim), CornerRadius(c * .3f))
    drawRoundRect(WOOD, origin - Offset(rim, rim), Size(side + 2 * rim, side + 2 * rim), CornerRadius(c * .3f))
    drawRoundRect(lerp(WOOD, Color.White, .25f), origin - Offset(rim * .7f, rim * .7f), Size(side + 1.4f * rim, side + 1.4f * rim), CornerRadius(c * .22f), style = Stroke(rim * .18f))
    drawRect(lerp(room.cloth, Color(0xFFFFF1C9), .5f * glow), origin, Size(side, side))
    for (k in 0..m.size) {
        // Every fifth line is heavier, as on the cloth cross-stitch is counted on.
        val heavy = k % 5 == 0 && k != 0 && k != m.size; val line = THREAD_INK.copy(alpha = (if (heavy) .4f else .14f) * (1 - glow * .6f)); val wide = c * (if (heavy) .04f else .02f)
        drawLine(line, origin + Offset(k * c, 0f), origin + Offset(k * c, side), wide); drawLine(line, origin + Offset(0f, k * c), origin + Offset(side, k * c), wide)
    }
    for (i in 0 until m.size * m.size) {
        val p = origin + Offset(i % m.size * c, i / m.size * c)
        when (at(i)) {
            Stitching.STITCH -> {
                drawLine(lerp(thread, Color.Black, .2f), p + Offset(c * .2f, c * .8f), p + Offset(c * .8f, c * .2f), c * .17f, StrokeCap.Round)
                drawLine(thread, p + Offset(c * .2f, c * .2f), p + Offset(c * .8f, c * .8f), c * .17f, StrokeCap.Round)
                drawLine(Color.White.copy(alpha = .28f), p + Offset(c * .27f, c * .23f), p + Offset(c * .5f, c * .46f), c * .04f, StrokeCap.Round)
            }
            Stitching.MARK -> if (glow < .5f) drawCircle(THREAD_INK.copy(alpha = .32f), c * .08f, p + Offset(c * .5f, c * .5f))
        }
    }
}

/** The run lengths beside the rows and above the columns; those of a line whose stitches already make them are faint. */
fun DrawScope.clues(m: Motif, origin: Offset, c: Float, ink: Color, rowDone: (Int) -> Boolean, colDone: (Int) -> Boolean) {
    val paint = Paint().apply { isAntiAlias = true; textAlign = Paint.Align.CENTER; textSize = c * .44f; typeface = Typeface.DEFAULT_BOLD }
    val canvas = drawContext.canvas.nativeCanvas; val up = paint.textSize * .36f; val out = c * .3f
    for (k in 0 until m.size) {
        paint.color = ink.copy(alpha = if (rowDone(k)) .3f else 1f).toArgb()
        m.rows[k].forEachIndexed { j, n -> canvas.drawText("$n", origin.x - out - (m.rows[k].size - j - .5f) * c * BAND, origin.y + (k + .5f) * c + up, paint) }
        paint.color = ink.copy(alpha = if (colDone(k)) .3f else 1f).toArgb()
        m.cols[k].forEachIndexed { j, n -> canvas.drawText("$n", origin.x + (k + .5f) * c, origin.y - out - (m.cols[k].size - j - .5f) * c * BAND + up, paint) }
    }
}

/** A finished motif as a picture, for the album. */
fun portrait(m: Motif, side: Int = 420) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val c = side * .74f / m.size
        hoop(m, center - Offset(m.size * c / 2, m.size * c / 2), c, { i -> if (m.cells[i]) Stitching.STITCH else Stitching.NONE }, .7f)
    }
}
