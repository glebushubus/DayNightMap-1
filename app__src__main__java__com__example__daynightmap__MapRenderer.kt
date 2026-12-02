package com.example.daynightmap

import android.graphics.*
import kotlin.math.*

object MapRenderer {
    private const val COLS = 100
    private const val ROWS = 46
    private val H0 = sin(Math.toRadians(-0.833)) // восход/закат с учётом рефракции

    private fun parse(s: String): DoubleArray {
        val t = s.trim().split(Regex("\\s+"))
        val a = DoubleArray(t.size * 2)
        t.forEachIndexed { i, p ->
            val q = p.split(",")
            a[2 * i] = q[0].toDouble(); a[2 * i + 1] = q[1].toDouble()
        }
        return a
    }

    private fun inside(poly: DoubleArray, x: Double, y: Double): Boolean {
        var c = false
        var j = poly.size / 2 - 1
        for (i in 0 until poly.size / 2) {
            val xi = poly[2 * i]; val yi = poly[2 * i + 1]
            val xj = poly[2 * j]; val yj = poly[2 * j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }

    private fun dotLat(j: Int) = 90.0 - (j + 0.5) * 180.0 / ROWS
    private fun dotLon(i: Int, j: Int) = -180.0 + (i + 0.5 + (if (j % 2 == 0) 0.0 else 0.5)) * 360.0 / COLS

    private val land: Array<BooleanArray> by lazy {
        val l = LandData.LAND.map { parse(it) }
        val w = LandData.WATER.map { parse(it) }
        Array(ROWS) { j ->
            BooleanArray(COLS) { i ->
                val lo = dotLon(i, j); val la = dotLat(j)
                l.any { inside(it, lo, la) } && !w.any { inside(it, lo, la) }
            }
        }
    }

    fun render(w: Int, h: Int, ms: Long, cities: List<City>): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val sun = Sun.position(ms)
        val sd = sin(sun[0]); val cd = cos(sun[0]); val subLon = sun[1]
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = w.toFloat() / COLS * 0.30f
        val mask = land

        for (j in 0 until ROWS) {
            val lat = dotLat(j)
            val sl = sin(Math.toRadians(lat)); val cl = cos(Math.toRadians(lat))
            for (i in 0 until COLS) {
                if (!mask[j][i]) continue
                val lon = dotLon(i, j)
                val sinAlt = sl * sd + cl * cd * cos(Math.toRadians(lon - subLon))
                // плавный переход ~ ±1.5° высоты Солнца (≈ ±6 мин) вокруг точного заката
                var t = ((sinAlt - H0) / 0.052 + 0.5).coerceIn(0.0, 1.0)
                t = t * t * (3 - 2 * t)
                val v = (42 + (255 - 42) * t).toInt()
                p.color = Color.rgb(v, v, v)
                c.drawCircle(((lon + 180) / 360 * w).toFloat(), ((90 - lat) / 180 * h).toFloat(), r, p)
            }
        }

        // Точная линия терминатора (Солнце на высоте -0.833°)
        val path = Path()
        for (side in intArrayOf(-1, 1)) {
            var pen = false
            var prevX = 0f
            var latDeg = -90.0
            while (latDeg <= 90.0) {
                val phi = Math.toRadians(latDeg)
                val den = cos(phi) * cd
                val cosH = if (abs(den) < 1e-9) 2.0 else (H0 - sin(phi) * sd) / den
                if (cosH in -1.0..1.0) {
                    var lon = subLon + side * Math.toDegrees(acos(cosH))
                    lon = (((lon + 180.0) % 360.0) + 360.0) % 360.0 - 180.0
                    val x = ((lon + 180) / 360 * w).toFloat()
                    val y = ((90 - latDeg) / 180 * h).toFloat()
                    if (!pen || abs(x - prevX) > w / 2f) path.moveTo(x, y) else path.lineTo(x, y)
                    prevX = x; pen = true
                } else pen = false
                latDeg += 0.5
            }
        }
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, w * 0.003f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0xF0FFFFFF.toInt(), 0x30FFFFFF, Shader.TileMode.CLAMP)
        }
        c.drawPath(path, lp)

        // Города
        p.color = Color.rgb(255, 74, 0)
        for (city in cities) {
            c.drawCircle(((city.lon + 180) / 360 * w).toFloat(), ((90 - city.lat) / 180 * h).toFloat(), r * 1.6f, p)
        }
        return bmp
    }
}
