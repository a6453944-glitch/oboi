package kz.oboi.live

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.util.Calendar
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val GW = 10
private const val GH = 19
private val GRID = arrayOf(
    ".#.######.",
    ".########.",
    ".####..#..",
    ".#.###....",
    "....##....",
    "....#####.",
    "#....#####",
    "#....#####",
    "........##",
    "###......#",
    "###.....##",
    "###......#",
    "#####.....",
    ".#####....",
    "..###.....",
    "##.....#.#",
    "###....###",
    ".#.....#..",
    "....#.##.."
)

private fun mix(a: IntArray, b: IntArray, t: Float) =
    IntArray(3) { (a[it] + (b[it] - a[it]) * t).toInt() }

private fun rgb(a: IntArray) = Color.rgb(a[0], a[1], a[2])

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val i = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            i.putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this, DayNightClouds::class.java)
            )
            startActivity(i)
        } catch (e: Exception) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (e2: Exception) {
            }
        }
        finish()
    }
}

abstract class BaseClouds(private val live: Boolean) : WallpaperService() {

    override fun onCreateEngine(): Engine = CloudEngine()

    private inner class CloudEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint()
        private val t0 = System.nanoTime()
        private var shown = false
        private val sx = FloatArray(110)
        private val sy = FloatArray(110)
        private val sp = FloatArray(110)

        private val ticker = object : Runnable {
            override fun run() {
                drawFrame()
                if (shown) handler.postDelayed(this, 33)
            }
        }

        init {
            val r = Random(5)
            for (i in sx.indices) {
                sx[i] = r.nextFloat()
                sy[i] = r.nextFloat()
                sp[i] = r.nextFloat() * 6.28f
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            shown = visible
            handler.removeCallbacks(ticker)
            if (visible) handler.post(ticker)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            shown = false
            handler.removeCallbacks(ticker)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            shown = false
            handler.removeCallbacks(ticker)
            super.onDestroy()
        }

        private fun drawFrame() {
            var c: Canvas? = null
            try {
                c = surfaceHolder.lockCanvas()
                if (c != null) render(c, c.width.toFloat(), c.height.toFloat())
            } catch (e: Exception) {
            } finally {
                if (c != null) {
                    try {
                        surfaceHolder.unlockCanvasAndPost(c)
                    } catch (e: Exception) {
                    }
                }
            }
        }

        private fun glow(c: Canvas, x: Float, y: Float, r: Float, col: Int) {
            val clear = col and 0x00FFFFFF
            paint.shader = RadialGradient(x, y, r, clear or 0xAA000000.toInt(), clear, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, paint)
            paint.shader = null
        }

        private fun moon(c: Canvas, x: Float, y: Float, u: Float) {
            glow(c, x, y, 9f * u, Color.rgb(58, 123, 255))
            paint.color = Color.WHITE
            c.drawRect(x - u, y - 2.5f * u, x + u, y + 2.5f * u, paint)
            c.drawRect(x + u, y - 2.5f * u, x + 2f * u, y - 1.5f * u, paint)
            c.drawRect(x + u, y + 1.5f * u, x + 2f * u, y + 2.5f * u, paint)
        }

        private fun sun(c: Canvas, x: Float, y: Float, u: Float) {
            glow(c, x, y, 10f * u, Color.rgb(255, 211, 106))
            paint.color = Color.rgb(255, 244, 200)
            c.drawRect(x - 2.5f * u, y - 2.5f * u, x + 2.5f * u, y + 2.5f * u, paint)
        }

        private fun render(c: Canvas, w: Float, h: Float) {
            val t = (System.nanoTime() - t0) / 1e9f
            val pi = PI.toFloat()
            var hr = 0f
            var d = 0f
            if (live) {
                val cal = Calendar.getInstance()
                hr = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f +
                    cal.get(Calendar.SECOND) / 3600f
                if (hr >= 6f && hr <= 18f) d = min(1f, sin(pi * (hr - 6f) / 12f) * 2.5f)
            }
            val night = 1f - d

            // небо
            val top = mix(intArrayOf(3, 4, 12), intArrayOf(74, 144, 217), d)
            var bot = mix(intArrayOf(16, 21, 48), intArrayOf(191, 227, 255), d)
            if (live) {
                val dusk = if (hr >= 5f && hr <= 7.5f) 1f - min(1f, abs(hr - 6.2f) / 1.3f)
                else if (hr >= 16.5f && hr <= 19f) 1f - min(1f, abs(hr - 17.8f) / 1.3f)
                else 0f
                if (dusk > 0f) bot = mix(bot, intArrayOf(255, 140, 80), 0.55f * dusk)
            }
            paint.shader = LinearGradient(0f, 0f, 0f, h, rgb(top), rgb(bot), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            // звёзды
            val u = w / 90f
            if (night > 0.02f) {
                val s = maxOf(2f, w / 360f)
                for (i in sx.indices) {
                    val a = (255f * night * (0.4f + 0.6f * abs(sin(t * 1.1f + sp[i])))).toInt().coerceIn(0, 255)
                    paint.color = Color.argb(a, 255, 255, 255)
                    c.drawRect(sx[i] * w, sy[i] * h, sx[i] * w + s, sy[i] * h + s, paint)
                }
            }

            // солнце или луна
            if (!live) {
                moon(c, w * 0.481f, h * 0.445f, u)
            } else if (hr >= 6f && hr <= 18f) {
                val ts = (hr - 6f) / 12f
                sun(c, w * (0.1f + 0.8f * ts), h * 0.5f - sin(pi * ts) * h * 0.32f, u)
            } else {
                val tm = (if (hr >= 18f) hr - 18f else hr + 6f) / 12f
                moon(c, w * (0.1f + 0.8f * tm), h * 0.5f - sin(pi * tm) * h * 0.32f, u)
            }

            // облака
            val cell = w / 8f
            val tileW = GW * cell
            val sh = floor((t * w * 0.0833f) % tileW)
            val yOff = -cell * 0.83f
            val cTop = rgb(mix(intArrayOf(50, 51, 80), intArrayOf(236, 240, 250), d))
            val cLeft = rgb(mix(intArrayOf(64, 65, 96), intArrayOf(250, 252, 255), d))
            val cRight = rgb(mix(intArrayOf(41, 42, 68), intArrayOf(205, 212, 232), d))
            val cBot = rgb(mix(intArrayOf(33, 34, 58), intArrayOf(186, 194, 220), d))
            val layer = c.saveLayerAlpha(0f, 0f, w, h, (178 + 12 * d).toInt())
            for (rep in -1..0) {
                for (gy in 0 until GH) {
                    val y0 = gy * cell + yOff
                    if (y0 > h || y0 + cell < 0f) continue
                    val ys = y0.roundToInt().toFloat()
                    val ye = (y0 + cell).roundToInt().toFloat()
                    for (gx in 0 until GW) {
                        if (GRID[gy][gx] != '#') continue
                        val x0 = gx * cell + sh + rep * tileW
                        if (x0 > w || x0 + cell < 0f) continue
                        val xs = x0.roundToInt().toFloat()
                        val xe = (x0 + cell).roundToInt().toFloat()
                        paint.color = cTop
                        c.drawRect(xs, ys, xe, ye, paint)
                        if (GRID[gy][(gx + GW - 1) % GW] != '#') {
                            paint.color = cLeft
                            c.drawRect(xs, ys, xs + cell * 0.044f, ye, paint)
                        }
                        if (GRID[gy][(gx + 1) % GW] != '#') {
                            paint.color = cRight
                            c.drawRect(xe - cell * 0.089f, ys, xe, ye, paint)
                        }
                        if (gy == GH - 1 || GRID[gy + 1][gx] != '#') {
                            paint.color = cBot
                            c.drawRect(xs, ye - cell * 0.133f, xe, ye, paint)
                        }
                    }
                }
            }
            c.restoreToCount(layer)
        }
    }
}

class DayNightClouds : BaseClouds(true)

class NightClouds : BaseClouds(false)
