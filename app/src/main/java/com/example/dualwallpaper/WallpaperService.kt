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
import androidx.documentfile.provider.DocumentFile
import java.util.concurrent.atomic.AtomicBoolean

object WallpaperChanger {
    private var lastLock: String? = null
    private var lastHome: String? = null
    private val running = AtomicBoolean(false)

    fun change(ctx: Context): String {
        if (!running.compareAndSet(false, true)) return "Busy, try again"
        try {
            return doChange(ctx)
        } catch (e: Throwable) {
            return "Error: " + e.message
        } finally {
            running.set(false)
        }
    }

    private fun doChange(ctx: Context): String {
        val saved = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
            .getString("tree", null) ?: return "No folder chosen"
        val dir = DocumentFile.fromTreeUri(ctx, Uri.parse(saved))
            ?: return "Folder not readable"
        val files = dir.listFiles().filter {
            it.isFile && (it.type ?: "").startsWith("image/")
        }
        if (files.size < 2) return "Need at least 2 images in the folder"

        val lockFile = files.filter { it.uri.toString() != lastLock }.random()
        val homeFile = files
            .filter { it.uri != lockFile.uri && it.uri.toString() != lastHome }
            .ifEmpty { files.filter { it.uri != lockFile.uri } }
            .random()

        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels

        val lockBmp = load(ctx, lockFile.uri, w, h) ?: return "Could not read an image"
        val homeBmp = load(ctx, homeFile.uri, w, h) ?: return "Could not read an image"

        val wm = WallpaperManager.getInstance(ctx)
        wm.setBitmap(lockBmp, null, true, WallpaperManager.FLAG_LOCK)
        wm.setBitmap(homeBmp, null, true, WallpaperManager.FLAG_SYSTEM)

        lastLock = lockFile.uri.toString()
        lastHome = homeFile.uri.toString()
        return "OK: wallpapers changed"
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
            Thread { WallpaperChanger.change(applicationContext) }.start()
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("wp", "Wallpaper changer", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "wp")
            .setContentTitle("Dual Wallpaper is running")
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .build()
        startForeground(1, n)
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
