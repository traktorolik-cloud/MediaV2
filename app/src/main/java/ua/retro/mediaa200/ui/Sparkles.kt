package ua.retro.mediaa200.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Одна іскра. Координати й швидкості — у пікселях і пікселях за секунду. */
class Spark(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val life: Float,
    val ambient: Boolean,
    val phase: Float,
) {
    var age = 0f
}

/**
 * Поле іскор, як у медіаменю Satio: кілька десятків іскор повільно пливуть на чорному тлі
 * й мерехтять, а дотик пальця викидає «феєрверк», який розлітається й осідає донизу.
 */
class SparkleState {
    internal val sparks = ArrayList<Spark>()
    private val rnd = Random(42)
    private var width = 0f
    private var height = 0f
    private var density = 1f

    /** Змінюється щокадру — Canvas перечитує її й перемальовується. */
    var frameTime by mutableLongStateOf(0L)
        private set

    fun resize(w: Float, h: Float, d: Float) {
        val first = width == 0f
        width = w
        height = h
        density = d
        if (first && w > 0f) seedAmbient()
    }

    private fun seedAmbient() {
        repeat(30) {
            sparks += Spark(
                x = rnd.nextFloat() * width,
                y = rnd.nextFloat() * height,
                vx = (rnd.nextFloat() - 0.5f) * 14f * density,
                vy = -(4f + rnd.nextFloat() * 12f) * density,
                radius = (1.2f + rnd.nextFloat() * 1.8f) * density,
                life = Float.MAX_VALUE,
                ambient = true,
                phase = rnd.nextFloat() * 2f * PI.toFloat(),
            )
        }
    }

    /** «Феєрверк» іскор у точці дотику. */
    fun burst(at: Offset, count: Int = 22) {
        if (width == 0f) return
        repeat(count) {
            val a = rnd.nextFloat() * 2f * PI.toFloat()
            val speed = (50f + rnd.nextFloat() * 190f) * density
            sparks += Spark(
                x = at.x,
                y = at.y,
                vx = cos(a) * speed,
                vy = sin(a) * speed - 60f * density,
                radius = (1.2f + rnd.nextFloat() * 2.2f) * density,
                life = 0.9f + rnd.nextFloat() * 0.8f,
                ambient = false,
                phase = rnd.nextFloat() * 2f * PI.toFloat(),
            )
        }
        // не даємо списку розростатися при частих дотиках
        while (sparks.size > 260) {
            val idx = sparks.indexOfFirst { !it.ambient }
            if (idx < 0) break
            sparks.removeAt(idx)
        }
    }

    internal fun step(dt: Float, now: Long) {
        if (dt > 0f) {
            val gravity = 150f * density
            val iter = sparks.iterator()
            while (iter.hasNext()) {
                val s = iter.next()
                s.age += dt
                if (s.ambient) {
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    if (s.y < -10f) s.y = height + 10f
                    if (s.x < -10f) s.x = width + 10f
                    if (s.x > width + 10f) s.x = -10f
                } else {
                    s.vy += gravity * dt
                    s.vx *= 1f - 0.9f * dt
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    if (s.age >= s.life) iter.remove()
                }
            }
        }
        frameTime = now
    }
}

val LocalSparkle = staticCompositionLocalOf<SparkleState?> { null }

@Composable
fun SparkleField(state: SparkleState, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current.color
    val density = LocalDensity.current.density
    LaunchedEffect(state) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                state.step(dt, now)
            }
        }
    }
    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { state.resize(it.width.toFloat(), it.height.toFloat(), density) }
    ) {
        @Suppress("UNUSED_VARIABLE")
        val t = state.frameTime
        drawSparks(state, accent)
    }
}

private fun DrawScope.drawSparks(state: SparkleState, accent: Color) {
    for (s in state.sparks) {
        val alpha = if (s.ambient) {
            0.25f + 0.75f * (0.5f + 0.5f * sin(s.phase + s.age * 2.2f))
        } else {
            (1f - s.age / s.life).coerceIn(0f, 1f)
        }
        if (alpha <= 0.01f) continue
        val c = Offset(s.x, s.y)
        val glow = s.radius * 4.5f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.55f * alpha), accent.copy(alpha = 0f)),
                center = c,
                radius = glow,
            ),
            radius = glow,
            center = c,
        )
        drawCircle(Color.White.copy(alpha = alpha), radius = s.radius, center = c)
    }
}
