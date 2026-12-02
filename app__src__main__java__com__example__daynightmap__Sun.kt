package com.example.daynightmap

import kotlin.math.*

object Sun {
    /** Возвращает [склонение Солнца (рад), долгота подсолнечной точки (град, -180..180)] для UTC-момента. */
    fun position(ms: Long): DoubleArray {
        val jd = ms / 86400000.0 + 2440587.5
        val n = jd - 2451545.0
        val t = n / 36525.0
        val l0 = 280.46646 + 36000.76983 * t + 0.0003032 * t * t
        val m = Math.toRadians(357.52911 + 35999.05029 * t - 0.0001537 * t * t)
        val c = (1.914602 - 0.004817 * t - 0.000014 * t * t) * sin(m) +
            (0.019993 - 0.000101 * t) * sin(2 * m) + 0.000289 * sin(3 * m)
        val omega = Math.toRadians(125.04 - 1934.136 * t)
        val lam = Math.toRadians(l0 + c - 0.00569 - 0.00478 * sin(omega))
        val eps = Math.toRadians(23.439291 - 0.0130042 * t + 0.00256 * cos(omega))
        val decl = asin(sin(eps) * sin(lam))
        val ra = Math.toDegrees(atan2(cos(eps) * sin(lam), cos(lam)))
        val gmst = 280.46061837 + 360.98564736629 * n + 0.000387933 * t * t
        val lon = (((ra - gmst + 180.0) % 360.0) + 360.0) % 360.0 - 180.0
        return doubleArrayOf(decl, lon)
    }
}
