package com.example.daynightmap

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class City(val name: String, val lat: Double, val lon: Double)

object Store {
    private fun sp(c: Context) = c.getSharedPreferences("cities", Context.MODE_PRIVATE)

    fun load(c: Context): List<City> {
        val a = JSONArray(sp(c).getString("list", "[]"))
        return List(a.length()) {
            val o = a.getJSONObject(it)
            City(o.getString("n"), o.getDouble("la"), o.getDouble("lo"))
        }
    }

    fun save(c: Context, l: List<City>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("n", it.name).put("la", it.lat).put("lo", it.lon)) }
        sp(c).edit().putString("list", a.toString()).apply()
    }
}

/** Поиск любого города через бесплатный геокодер Open-Meteo (без ключа). */
object Geo {
    fun search(q: String): List<City> {
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=" +
            URLEncoder.encode(q, "UTF-8") + "&count=8&language=ru&format=json"
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 10000
        con.readTimeout = 10000
        val txt = con.inputStream.bufferedReader().use { it.readText() }
        val arr = JSONObject(txt).optJSONArray("results") ?: return emptyList()
        return List(arr.length()) {
            val o = arr.getJSONObject(it)
            val name = listOf(o.optString("name"), o.optString("admin1"), o.optString("country"))
                .filter { s -> s.isNotBlank() }.joinToString(", ")
            City(name, o.getDouble("latitude"), o.getDouble("longitude"))
        }
    }
}
