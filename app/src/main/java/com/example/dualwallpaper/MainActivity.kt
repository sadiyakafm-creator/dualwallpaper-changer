package com.example.dualwallpaper

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var status: TextView

    private fun prefs() = getSharedPreferences("cfg", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        status = TextView(this).apply { textSize = 16f }
        root.addView(status)

        fun addButton(label: String, action: () -> Unit) {
            val b = Button(this)
            b.text = label
            b.setOnClickListener { action() }
            root.addView(b)
        }

        addButton("1. Choose image folder") { pickFolder() }
        addButton("2. Test: change wallpapers now") { testNow() }
        addButton("3. Start (change on screen off)") { startChanger() }
        addButton("Stop") { stopChanger() }

        setContentView(root)
        refresh()
    }

    private fun refresh() {
        status.text = if (prefs().getString("tree", null) == null)
            "No folder chosen yet" else "Folder chosen"
    }

    private fun pickFolder() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        i.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        startActivityForResult(i, 1)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == 1 && resultCode == RESULT_OK && uri != null) {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            prefs().edit().putString("tree", uri.toString()).apply()
            refresh()
        }
    }

    private fun testNow() {
        Toast.makeText(this, "Working...", Toast.LENGTH_SHORT).show()
        Thread {
            val r = WallpaperChanger.change(applicationContext)
            runOnUiThread {
                Toast.makeText(this@MainActivity, r, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun startChanger() {
        if (prefs().getString("tree", null) == null) {
            Toast.makeText(this, "Choose a folder first", Toast.LENGTH_SHORT).show()
            return
        }
        prefs().edit().putBoolean("on", true).apply()
        startForegroundService(Intent(this, WallpaperService::class.java))
        Toast.makeText(this, "Started", Toast.LENGTH_SHORT).show()
    }

    private fun stopChanger() {
        prefs().edit().putBoolean("on", false).apply()
        stopService(Intent(this, WallpaperService::class.java))
        Toast.makeText(this, "Stopped", Toast.LENGTH_SHORT).show()
    }
}
