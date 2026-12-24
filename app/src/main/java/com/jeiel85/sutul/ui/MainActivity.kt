package com.jeiel85.sutul.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.sutul.core.Motif
import com.jeiel85.sutul.core.Stitching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("motif", 1)) }
            var album by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val stitching = remember(number) { Stitching(Motif(number), sp.getString("log", "").orEmpty()) }
            val hour = if (album) ROOMS[0] else stitching.motif.room
            sound.on = on
            LaunchedEffect(hour) { (if (hour.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = hour.ink, surface = hour.ground, onSurface = hour.ink)) {
                Box(Modifier.fillMaxSize().background(hour.ground)) {
                    if (album) Album(if (stitching.done) number else number - 1, hour) { album = false }
                    else key(number) {
                        Play(stitching, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { album = true }) {
                            sp.edit { putInt("motif", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("한 땀 한 땀이 무늬가 됐어요.", "숫자를 따라가면 길이 보여요.", "서두르지 않아도 다 놓여요.", "뒤집어 봐도 고울 거예요.", "오늘도 무늬 하나, 곱게 놓았어요.")

private class Fly(var at: Offset, val speed: Offset, var life: Float, val size: Float, val beat: Float)

@Composable
private fun Play(stitching: Stitching, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, album: () -> Unit, next: () -> Unit) {
    val m = stitching.motif; val room = m.room; val n = m.size * m.size
    val haptic = LocalHapticFeedback.current
    var version by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var glow by remember { mutableFloatStateOf(if (stitching.done) 1f else 0f) }
    var finished by remember { mutableStateOf(stitching.done) }
    // Whether a touch stitches, or marks a cell as one to leave empty.
    var marking by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    LaunchedEffect(asking) { if (asking) { delay(3000); asking = false } }
    val flies = remember { ArrayList<Fly>() }

    fun changed(what: Int) {
        version++; save(stitching.log)
        if (what == Stitching.STITCH) { sound.place(stitching.stitches); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } else sound.tok(.2f)
        if (stitching.done && !finished) { finished = true; sound.bowl(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 20 * px
        val area = if (wide) Rect(gap, bar, w * .56f, h - bar) else Rect(gap, bar + gap / 2, w - gap, h - 210 * px)
        // Room for as many clue numbers as a line can have, so that every motif of one size sits in the same place.
        val band = (m.size + 1) / 2 * BAND; val all = m.size + band
        // A split screen can be lower than the bars; the hoop is then small, never of no size.
        val c = minOf(area.width / all, area.height / all, 72 * px).coerceAtLeast(4 * px)
        val origin = area.center - Offset(all * c / 2, all * c / 2) + Offset(band * c, band * c)
        fun cellAt(p: Offset): Int? { val x = floor((p.x - origin.x) / c).toInt(); val y = floor((p.y - origin.y) / c).toInt(); return if (x in 0 until m.size && y in 0 until m.size) x + y * m.size else null }

        LaunchedEffect(w, h) {
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t; time += dt
                glow += ((if (finished) 1f else 0f) - glow) * (dt * 1.6f).coerceAtMost(1f)
                flies.removeAll { f -> f.at += f.speed * dt; f.life -= dt * .14f; f.life <= 0 }
                if (finished && flies.size < 26 && Random.nextFloat() < dt * 5) flies += Fly(Offset(Random.nextFloat() * w, h * (.2f + Random.nextFloat() * .6f)), Offset((Random.nextFloat() - .5f) * 30 * px, -(8 + Random.nextFloat() * 22) * px), 1f, (1.6f + Random.nextFloat() * 2) * px, Random.nextFloat() * 6f)
            }
        }

        val told = when { version < 0 -> ""; finished -> "${m.number}번째 수틀, 무늬를 다 놓았어요"; else -> "가로세로 ${m.size}칸. ${stitching.stitches}땀을 놓았어요. ${if (marking) "빈칸 표시" else "수놓기"}" }
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = told }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown(); if (finished) return@awaitEachGesture
                var last = cellAt(down.position) ?: return@awaitEachGesture
                down.consume()
                // The first cell decides what the whole stroke does: put in or take out; and only cells like the first one are changed.
                val was = stitching.at(last); val mine = if (marking) Stitching.MARK else Stitching.STITCH; val want = if (was == mine) Stitching.NONE else mine
                if (stitching.put(last, want)) changed(want)
                var at = down.position
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    // A fast finger skips cells between two reports, so the line between them is walked in half-cell steps.
                    val steps = ((change.position - at).getDistance() / (c * .5f)).toInt().coerceIn(1, 60)
                    for (k in 1..steps) {
                        val cell = cellAt(at + (change.position - at) * (k / steps.toFloat()))
                        if (cell != null && cell != last) { last = cell; if (stitching.at(cell) == was && stitching.put(cell, want)) changed(want) }
                    }
                    at = change.position
                    change.consume()
                    if (!change.pressed) break
                }
            }
        }) {
            time; version
            hoop(m, origin, c, stitching::at, glow)
            if (glow < .98f) clues(m, origin, c, room.ink.copy(alpha = 1 - glow), stitching::rowDone, stitching::colDone)
            for (f in flies) { val a = (f.life * 3).coerceAtMost(1f) * (.5f + .5f * sin(time * 4f + f.beat)); drawCircle(Color(0xFFFFD98A).copy(alpha = .25f * a), f.size * 3.2f, f.at); drawCircle(Color(0xFFFFF6DC).copy(alpha = a), f.size, f.at) }
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${m.number}번째 수틀", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = room.ink)
            Text(room.name, Modifier.weight(1f).padding(start = 10.dp), color = room.ink)
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", room.ink, setSound)
            Tool(Icons.Outlined.GridView, "놓은 수 보기", room.ink, album)
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Tool(if (marking) Icons.Outlined.Close else Icons.Outlined.Edit, if (marking) "지금은 빈칸 표시. 수놓기로 바꾸기" else "지금은 수놓기. 빈칸 표시로 바꾸기", room.ink) { marking = !marking; sound.tok(.15f) }
            Text(
                if (asking) "한 번 더 누르면 모두 풀려요" else if (marking) "비워 둘 칸에 점을 찍어요" else if (m.number < 3) "숫자는 그 줄에 이어서 놓을 땀 수예요" else if (m.number < 6) "숫자가 여럿이면 사이를 한 칸 넘게 띄워요" else "수를 놓아요",
                Modifier.weight(1f).padding(start = 4.dp), color = room.ink,
            )
            // A whole motif is too much to lose to a slip of the finger: the first tap asks, the second undoes.
            Tool(Icons.Outlined.Refresh, if (asking) "한 번 더 누르면 모두 풀려요" else "모두 풀기", room.ink) { if (stitching.log.any { it != '0' }) { if (asking) { stitching.clear(); changed(Stitching.NONE) }; asking = !asking } }
            Tool(Icons.Outlined.Lightbulb, "한 칸 알려 주기", room.ink) { val before = stitching.stitches; if (stitching.hint()) changed(if (stitching.stitches > before) Stitching.STITCH else Stitching.MARK) }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("${stitching.stitches}땀으로\n무늬를 다 놓았어요", color = room.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(WORDS[m.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = room.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(room.ink, room.ground)) { Text("다음 수틀로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Album(done: Int, hour: Room, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = hour.ink) }
                Text(if (done == 0) "아직 놓은 수가\n없어요" else "곱게 놓은 수\n${done}점", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Motif, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Motif(i).let { it to portrait(it) } } }
            val light = card?.first?.room ?: hour
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(if (card == null) hour.ink.copy(alpha = .08f) else lerpGround(light))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 수틀" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text("${i}번째 · ${light.name}", Modifier.padding(start = 14.dp, bottom = 12.dp), color = if (card == null) hour.ink else light.ink, fontSize = 14.sp)
            }
        }
    }
}

/** A card is a little apart from the page it lies on, also when both have the same light. */
private fun lerpGround(hour: Room) = androidx.compose.ui.graphics.lerp(hour.ground, hour.ink, .07f)
