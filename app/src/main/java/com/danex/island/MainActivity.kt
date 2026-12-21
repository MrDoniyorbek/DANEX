package com.danex.island

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val prefs = getSharedPreferences("island", MODE_PRIVATE)
        val pad = dp(20)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#111111"))
            addView(column)
        }

        fun label(text: String, size: Float, color: String) {
            column.addView(TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(Color.parseColor(color))
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) })
        }

        fun button(text: String, onClick: () -> Unit) {
            column.addView(Button(this).apply {
                this.text = text
                isAllCaps = false
                setOnClickListener { onClick() }
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) })
        }

        label("DANEX Island", 28f, "#FFFFFF")
        label(
            "Tartib bilan bajaring: 1) ruxsat bering, 2) bildirishnomalarga ruxsat bering, 3) ishga tushiring.",
            14f, "#AAAAAA"
        )

        button("1. Boshqa ilovalar ustida ko'rsatish") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        button("2. Bildirishnomalarga kirish") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        button("3. Ishga tushirish") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Avval 1-ruxsatni bering", Toast.LENGTH_LONG).show()
            } else {
                startForegroundService(Intent(this, IslandService::class.java))
                Toast.makeText(this, "Ishga tushdi", Toast.LENGTH_SHORT).show()
            }
        }
        button("Sinab ko'rish") {
            val s = IslandBus.service
            if (s == null) {
                Toast.makeText(this, "Avval ishga tushiring", Toast.LENGTH_SHORT).show()
            } else {
                s.show("DANEX", "Dynamic Island ishlayapti!", null, null)
            }
        }
        button("To'xtatish") {
            stopService(Intent(this, IslandService::class.java))
        }

        label("Tepadan masofa (kamera o'rniga moslang)", 14f, "#AAAAAA")
        column.addView(SeekBar(this).apply {
            max = 80
            progress = prefs.getInt("y", 8)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, value: Int, fromUser: Boolean) {
                    prefs.edit().putInt("y", value).apply()
                    IslandBus.service?.applyOffset()
                }

                override fun onStartTrackingTouch(sb: SeekBar) {}
                override fun onStopTrackingTouch(sb: SeekBar) {}
            })
        })

        label(
            "Eslatma: Xiaomi/POCO'da ilova sozlamalaridan \"Avtomatik ishga tushirish\"ni yoqing va batareya cheklovini \"Cheklovsiz\" qiling.",
            12f, "#888888"
        )

        setContentView(scroll)
    }
}
