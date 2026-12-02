package com.example.daynightmap

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.*

class MainActivity : Activity() {
    private lateinit var preview: ImageView
    private lateinit var citiesBox: LinearLayout
    private lateinit var resultsBox: LinearLayout
    private lateinit var input: EditText
    private lateinit var status: TextView
    private val h = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() { drawPreview(); h.postDelayed(this, 60_000) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun tv(s: String, size: Float = 16f, color: Int = Color.WHITE) =
        TextView(this).apply { text = s; textSize = size; setTextColor(color) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val root = ScrollView(this).apply { setBackgroundColor(Color.BLACK) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(32), dp(16), dp(32))
        }
        col.addView(tv("Карта дня и ночи", 24f))
        preview = ImageView(this).apply { adjustViewBounds = true }
        col.addView(preview, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })

        val pin = Button(this).apply {
            text = "Добавить виджет на рабочий стол"
            setOnClickListener {
                val m = AppWidgetManager.getInstance(this@MainActivity)
                if (m.isRequestPinAppWidgetSupported)
                    m.requestPinAppWidget(ComponentName(this@MainActivity, MapWidget::class.java), null, null)
                else Toast.makeText(this@MainActivity, "Долгое нажатие на рабочем столе → Виджеты", Toast.LENGTH_LONG).show()
            }
        }
        col.addView(pin)

        col.addView(tv("Добавить город", 18f).apply { setPadding(0, dp(20), 0, 0) })
        input = EditText(this).apply {
            hint = "Название города (любой в мире)"
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ -> search(); true }
        }
        col.addView(input)
        col.addView(Button(this).apply { text = "Найти"; setOnClickListener { search() } })
        status = tv("", 14f, Color.GRAY)
        col.addView(status)
        resultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(resultsBox)

        col.addView(tv("Выбранные города", 18f).apply { setPadding(0, dp(20), 0, dp(4)) })
        citiesBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(citiesBox)

        root.addView(col)
        setContentView(root)
        renderCities()
    }

    override fun onResume() { super.onResume(); TickService.start(this); h.post(refresh) }
    override fun onPause() { super.onPause(); h.removeCallbacks(refresh) }

    private fun drawPreview() =
        preview.setImageBitmap(MapRenderer.render(900, 450, System.currentTimeMillis(), Store.load(this)))

    private fun changed() {
        renderCities(); drawPreview(); MapWidget.updateAll(this)
    }

    private fun search() {
        val q = input.text.toString().trim()
        if (q.isEmpty()) return
        status.text = "Ищу…"
        resultsBox.removeAllViews()
        Thread {
            val r = try { Geo.search(q) } catch (e: Exception) { null }
            runOnUiThread {
                when {
                    r == null -> status.text = "Нет интернета или ошибка поиска"
                    r.isEmpty() -> status.text = "Ничего не найдено"
                    else -> {
                        status.text = "Нажмите на нужный:"
                        r.forEach { c ->
                            resultsBox.addView(tv("＋ " + c.name, 16f, Color.rgb(255, 140, 80)).apply {
                                setPadding(0, dp(10), 0, dp(10))
                                setOnClickListener {
                                    val l = Store.load(this@MainActivity)
                                    if (l.none { it.lat == c.lat && it.lon == c.lon })
                                        Store.save(this@MainActivity, l + c)
                                    resultsBox.removeAllViews(); status.text = ""; input.setText("")
                                    changed()
                                }
                            })
                        }
                    }
                }
            }
        }.start()
    }

    private fun renderCities() {
        citiesBox.removeAllViews()
        val l = Store.load(this)
        if (l.isEmpty()) citiesBox.addView(tv("Пока ни одного — на карте ничего не выделено", 14f, Color.GRAY))
        l.forEach { c ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(tv(c.name, 16f).apply { setPadding(0, dp(8), 0, dp(8)) },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(tv("✕", 20f, Color.rgb(255, 90, 90)).apply {
                setPadding(dp(16), dp(8), dp(8), dp(8))
                setOnClickListener {
                    Store.save(this@MainActivity, Store.load(this@MainActivity).filter { it != c })
                    changed()
                }
            })
            citiesBox.addView(row)
        }
    }
}
