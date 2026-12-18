package com.example.dualwallpaper

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.documentfile.provider.DocumentFile

class MainActivity : Activity() {

    private val cPrimary = Color.parseColor("#6C4DF6")
    private var night = false
    private var cBg = 0
    private var cCard = 0
    private var cText = 0
    private var cSub = 0
    private var cGreen = 0
    private var cOrange = 0

    private val match = LinearLayout.LayoutParams.MATCH_PARENT
    private val wrap = LinearLayout.LayoutParams.WRAP_CONTENT

    private lateinit var statusTitle: TextView
    private lateinit var statusSub: TextView
    private lateinit var mainBtn: TextView
    private lateinit var batterySub: TextView

    private fun prefs() = getSharedPreferences("cfg", MODE_PRIVATE)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun initColors() {
        night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        if (night) {
            cBg = Color.parseColor("#121016")
            cCard = Color.parseColor("#1F1C27")
            cText = Color.parseColor("#ECE9F5")
            cSub = Color.parseColor("#A39FB5")
            cGreen = Color.parseColor("#4CC38A")
            cOrange = Color.parseColor("#FFB04D")
        } else {
            cBg = Color.parseColor("#F4F1FA")
            cCard = Color.WHITE
            cText = Color.parseColor("#1C1B22")
            cSub = Color.parseColor("#6B6878")
            cGreen = Color.parseColor("#2E9E5B")
            cOrange = Color.parseColor("#D97A00")
        }
    }

    private fun bg(color: Int, radius: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = dp(radius).toFloat()
        return d
    }

    private fun tv(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun section(parent: LinearLayout, label: String) {
        val lp = LinearLayout.LayoutParams(match, wrap)
        lp.topMargin = dp(24)
        lp.leftMargin = dp(4)
        parent.addView(tv(label, 13f, cSub, true), lp)
    }

    private fun row(
        parent: LinearLayout,
        icon: String,
        tint: String,
        title: String,
        sub: String,
        onClick: () -> Unit
    ): TextView {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.background = bg(cCard, 18)
        card.setPadding(dp(14), dp(14), dp(14), dp(14))
        card.elevation = dp(2).toFloat()
        card.isClickable = true
        card.setOnClickListener { onClick() }

        val tc = Color.parseColor(tint)
        val tintColor = if (night)
            Color.argb(80, Color.red(tc), Color.green(tc), Color.blue(tc)) else tc
        val badge = TextView(this)
        badge.text = icon
        badge.textSize = 22f
        badge.gravity = Gravity.CENTER
        badge.background = bg(tintColor, 14)
        card.addView(badge, LinearLayout.LayoutParams(dp(48), dp(48)))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(tv(title, 16f, cText, true))
        val subView = tv(sub, 13f, cSub)
        col.addView(subView)
        val colLp = LinearLayout.LayoutParams(0, wrap, 1f)
        colLp.leftMargin = dp(14)
        card.addView(col, colLp)

        card.addView(tv("›", 26f, cSub))

        val lp = LinearLayout.LayoutParams(match, wrap)
        lp.topMargin = dp(10)
        parent.addView(card, lp)
        return subView
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initColors()
        window.statusBarColor = cBg
        window.navigationBarColor = cBg
        window.decorView.systemUiVisibility = if (night) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(18), dp(16), dp(18), dp(28))

        // Header
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val logo = TextView(this)
        logo.text = "S"
        logo.textSize = 30f
        logo.setTextColor(Color.WHITE)
        logo.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC))
        logo.gravity = Gravity.CENTER
        logo.background = bg(cPrimary, 16)
        header.addView(logo, LinearLayout.LayoutParams(dp(52), dp(52)))
        val titleCol = LinearLayout(this)
        titleCol.orientation = LinearLayout.VERTICAL
        titleCol.addView(tv("Sadiya’s Wallpaper Changer", 20f, cText, true))
        titleCol.addView(tv("Created by Sadiya", 13f, cSub))
        val titleLp = LinearLayout.LayoutParams(0, wrap, 1f)
        titleLp.leftMargin = dp(14)
        header.addView(titleCol, titleLp)
        root.addView(header)

        // Status card
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = bg(cPrimary, 22)
        card.setPadding(dp(20), dp(20), dp(20), dp(20))
        card.elevation = dp(4).toFloat()
        card.addView(tv("অ্যাপের অবস্থা", 13f, Color.parseColor("#D9CFFF")))
        statusTitle = tv("", 26f, Color.WHITE, true)
        card.addView(statusTitle)
        statusSub = tv("", 14f, Color.parseColor("#E6DEFF"))
        val subLp = LinearLayout.LayoutParams(match, wrap)
        subLp.topMargin = dp(4)
        card.addView(statusSub, subLp)
        mainBtn = tv("", 16f, cPrimary, true)
        mainBtn.gravity = Gravity.CENTER
        mainBtn.background = bg(Color.WHITE, 14)
        mainBtn.setPadding(dp(12), dp(14), dp(12), dp(14))
        mainBtn.isClickable = true
        mainBtn.setOnClickListener { toggle() }
        val btnLp = LinearLayout.LayoutParams(match, wrap)
        btnLp.topMargin = dp(16)
        card.addView(mainBtn, btnLp)
        val cardLp = LinearLayout.LayoutParams(match, wrap)
        cardLp.topMargin = dp(20)
        root.addView(card, cardLp)

        // Images
        section(root, "ছবি")
        row(root, "📁", "#E8E2FF", "ছবির ফোল্ডার বাছো",
            "যেমন Downloads/Wallpapers") { pickFolder() }
        row(root, "🔄", "#DFF3E7", "এখনই পরীক্ষা করো",
            "Lock ও Home-এ নতুন ছবি বসিয়ে দেখো") { testNow() }

        // Phone settings
        section(root, "ফোন সেটিং (জরুরি)")
        batterySub = row(root, "🔋", "#FFEBD0", "ব্যাটারি সীমাবদ্ধতা বন্ধ করো",
            "") { openBattery() }
        row(root, "🔔", "#E1EEFF", "নোটিফিকেশন সেটিং",
            "চলার নোটিফিকেশন চালু রাখো") { openNotifications() }
        row(root, "⚙", "#ECECEC", "অ্যাপের ব্যাকগ্রাউন্ড অনুমতি",
            "Battery → Unrestricted করে দাও") { openAppInfo() }

        val credit = tv("Created by Sadiya ♥", 14f, cPrimary, true)
        credit.gravity = Gravity.CENTER
        val creditLp = LinearLayout.LayoutParams(match, wrap)
        creditLp.topMargin = dp(28)
        root.addView(credit, creditLp)

        val foot = tv("সম্পূর্ণ অফলাইন  ·  কোনো বিজ্ঞাপন নেই  ·  ইন্টারনেট অনুমতি নেই",
            12f, cSub)
        foot.gravity = Gravity.CENTER
        val footLp = LinearLayout.LayoutParams(match, wrap)
        footLp.topMargin = dp(6)
        root.addView(foot, footLp)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(cBg)
        scroll.isFillViewport = true
        scroll.addView(root)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refresh()
        updateBattery()
    }

    private fun refresh() {
        val on = prefs().getBoolean("on", false)
        statusTitle.text = if (on) "● চালু আছে" else "○ বন্ধ আছে"
        mainBtn.text = if (on) "⏹  বন্ধ করো" else "▶  চালু করো"

        val tree = prefs().getString("tree", null)
        if (tree == null) {
            statusSub.text = "এখনো ছবির ফোল্ডার বাছা হয়নি"
            return
        }
        statusSub.text = "📁 ফোল্ডার বাছা হয়েছে"
        Thread {
            try {
                val dir = DocumentFile.fromTreeUri(this, Uri.parse(tree))
                val n = dir?.listFiles()?.count {
                    it.isFile && (it.type ?: "").startsWith("image/")
                } ?: 0
                val name = dir?.name ?: "?"
                runOnUiThread { statusSub.text = "📁 $name  ·  $n টি ছবি" }
            } catch (e: Exception) {
                runOnUiThread { statusSub.text = "📁 ফোল্ডার পড়া যাচ্ছে না, আবার বাছো" }
            }
        }.start()
    }

    private fun updateBattery() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            batterySub.text = "✓ ঠিক আছে, ব্যাকগ্রাউন্ডে চলতে পারবে"
            batterySub.setTextColor(cGreen)
        } else {
            batterySub.text = "⚠ এখনো চালু হয়নি, চেপে Allow দাও"
            batterySub.setTextColor(cOrange)
        }
    }

    private fun open(vararg intents: Intent) {
        for (i in intents) {
            try {
                startActivity(i)
                return
            } catch (e: Exception) {
            }
        }
        Toast.makeText(this, "Could not open settings", Toast.LENGTH_SHORT).show()
    }

    private fun appInfoIntent() = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$packageName")
    )

    private fun openBattery() {
        open(
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            ),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            appInfoIntent()
        )
    }

    private fun openNotifications() {
        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        i.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        open(i, appInfoIntent())
    }

    private fun openAppInfo() {
        open(appInfoIntent())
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
            prefs().edit()
                .putString("tree", uri.toString())
                .putBoolean("ready", false)
                .remove("last_lock")
                .remove("last_home")
                .apply()
            WallpaperChanger.prepareAsync(applicationContext)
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

    private fun toggle() {
        if (prefs().getBoolean("on", false)) stopChanger() else startChanger()
        refresh()
    }

    private fun startChanger() {
        if (prefs().getString("tree", null) == null) {
            Toast.makeText(this, "আগে ছবির ফোল্ডার বাছো", Toast.LENGTH_SHORT).show()
            return
        }
        prefs().edit().putBoolean("on", true).apply()
        startForegroundService(Intent(this, WallpaperService::class.java))
        Toast.makeText(this, "চালু হয়েছে", Toast.LENGTH_SHORT).show()
    }

    private fun stopChanger() {
        prefs().edit().putBoolean("on", false).apply()
        stopService(Intent(this, WallpaperService::class.java))
        Toast.makeText(this, "বন্ধ হয়েছে", Toast.LENGTH_SHORT).show()
    }
}
