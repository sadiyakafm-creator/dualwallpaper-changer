package com.example.dualwallpaper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.IBinder
import android.os.PowerManager
import android.provider.DocumentsContract
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.Executors

object WallpaperChanger {
    private const val LOCK_FILE = "next_lock.jpg"
    private const val HOME_FILE = "next_home.jpg"

    private val executor = Executors.newSingleThreadExecutor()

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    // Called when the screen turns off: runs in the background, keeps CPU awake
    fun requestChange(ctx: Context) {
        val app = ctx.applicationContext
        val pm = app.getSystemService(PowerManager::class.java)
        val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dualwallpaper:change")
        wl.acquire(30000L)
        executor.execute {
            try {
                doChange(app)
            } catch (e: Throwable) {
            } finally {
                if (wl.isHeld) wl.release()
            }
        }
    }

    // Used by the Test button: waits for the result
    fun change(ctx: Context): String {
        val app = ctx.applicationContext
        return try {
            executor.submit(Callable<String> { doChange(app) }).get()
        } catch (e: Throwable) {
            "Error: " + e.message
        }
    }

    // Prepares the next pair in advance if it is not ready yet
    fun prepareAsync(ctx: Context) {
        val app = ctx.applicationContext
        executor.execute {
            try {
                if (!prefs(app).getBoolean("ready", false)) prepare(app)
            } catch (e: Throwable) {
            }
        }
    }

    private fun doChange(ctx: Context): String {
        val p = prefs(ctx)
        val lockF = File(ctx.cacheDir, LOCK_FILE)
        val homeF = File(ctx.cacheDir, HOME_FILE)

        if (!p.getBoolean("ready", false) || !lockF.exists() || !homeF.exists()) {
            val err = prepare(ctx)
            if (err != null) return err
        }

        val wm = WallpaperManager.getInstance(ctx)
        FileInputStream(lockF).use {
            wm.setStream(it, null, true, WallpaperManager.FLAG_LOCK)
        }
        FileInputStream(homeF).use {
            wm.setStream(it, null, true, WallpaperManager.FLAG_SYSTEM)
        }

        p.edit()
            .putString("last_lock", p.getString("next_lock_uri", null))
            .putString("last_home", p.getString("next_home_uri", null))
            .putBoolean("ready", false)
            .apply()

        // Get the next pair ready for the next screen off
        val err2 = prepare(ctx)
        return if (err2 == null) "OK: wallpapers changed" else "OK (next: $err2)"
    }

    private fun prepare(ctx: Context): String? {
        val p = prefs(ctx)
        val saved = p.getString("tree", null) ?: return "No folder chosen"
        val images = listImages(ctx, Uri.parse(saved))
        if (images.size < 2) return "Need at least 2 images in the folder"

        val lastLock = p.getString("last_lock", null)
        val lastHome = p.getString("last_home", null)

        val lockUri = images.filter { it.toString() != lastLock }
            .ifEmpty { images }.random()
        val homeUri = images
            .filter { it != lockUri && it.toString() != lastHome }
            .ifEmpty { images.filter { it != lockUri } }
            .random()

        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels

        val a = load(ctx, lockUri, w, h) ?: return "Could not read an image"
        save(a, File(ctx.cacheDir, LOCK_FILE))
        a.recycle()

        val b = load(ctx, homeUri, w, h) ?: return "Could not read an image"
        save(b, File(ctx.cacheDir, HOME_FILE))
        b.recycle()

        p.edit()
            .putString("next_lock_uri", lockUri.toString())
            .putString("next_home_uri", homeUri.toString())
            .putBoolean("ready", true)
            .apply()
        return null
    }

    private fun save(bmp: Bitmap, file: File) {
        FileOutputStream(file).use {
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, it)
        }
    }

    private fun listImages(ctx: Context, tree: Uri): List<Uri> {
        val out = ArrayList<Uri>()
        val parentId = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        ctx.contentResolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val mime = c.getString(1) ?: ""
                if (mime.startsWith("image/")) {
                    out.add(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)))
                }
            }
        }
        return out
    }

    private fun load(ctx: Context, uri: Uri, w: Int, h: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val cw = minOf(src.width, (w / scale).toInt())
        val ch = minOf(src.height, (h / scale).toInt())
        val crop = Bitmap.createBitmap(
            src, (src.width - cw) / 2, (src.height - ch) / 2, cw, ch
        )
        return Bitmap.createScaledBitmap(crop, w, h, true)
    }
}

class WallpaperService : Service() {

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            WallpaperChanger.requestChange(applicationContext)
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                "wp2",
                "Sadiya’s Wallpaper Changer",
                NotificationManager.IMPORTANCE_LOW
            )
        )
        val n = Notification.Builder(this, "wp2")
            .setContentTitle("Sadiya’s Wallpaper Changer")
            .setContentText("চালু আছে, স্ক্রিন অফ হলে ছবি বদলাবে")
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .build()
        startForeground(1, n)
        WallpaperChanger.prepareAsync(applicationContext)
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val on = context.getSharedPreferences("cfg", Context.MODE_PRIVATE)
            .getBoolean("on", false)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && on) {
            context.startForegroundService(Intent(context, WallpaperService::class.java))
        }
    }
}
