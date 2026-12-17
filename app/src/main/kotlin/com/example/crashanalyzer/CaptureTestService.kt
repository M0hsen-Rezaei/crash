package com.example.crashanalyzer

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import com.example.crashanalyzer.core.FrameInspector
import com.example.crashanalyzer.core.FrameVerdict
import java.io.File

/**
 * Captures the screen for about 30 seconds, saves a few sample frames to
 * private storage and writes a short report. Nothing leaves the device.
 */
class CaptureTestService : Service() {
    private val thread = HandlerThread("capture").apply { start() }
    private val handler by lazy { Handler(thread.looper) }
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null

    private var startedAt = 0L
    private var lastSampleAt = 0L
    private var frames = 0
    private var samples = 0
    private var finished = false
    private val lines = mutableListOf<String>()
    private var contentSamples = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (projection != null) return START_NOT_STICKY
        // Android 14+: the foreground service must be running before getMediaProjection().
        startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)

        val code = intent?.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = intent?.getParcelableExtra(EXTRA_DATA)
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            outputDir().listFiles()?.forEach { it.delete() }
            start(code, data)
        } catch (e: Exception) {
            lines += "Capture failed to start: ${e.javaClass.simpleName}: ${e.message}"
            finish()
        }
        return START_NOT_STICKY
    }

    private fun start(code: Int, data: Intent) {
        val manager = getSystemService(MediaProjectionManager::class.java)
        val mp = manager.getMediaProjection(code, data) ?: error("No MediaProjection")
        projection = mp
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() = finish()
        }, handler)

        val metrics = resources.displayMetrics
        val (width, height) = screenSize()
        lines += "Device: ${Build.MANUFACTURER} ${Build.MODEL}, API ${Build.VERSION.SDK_INT}"
        lines += "Capture size: ${width}x$height"

        val r = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        reader = r
        startedAt = SystemClock.elapsedRealtime()
        r.setOnImageAvailableListener({ source ->
            val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            image.use { onFrame(it) }
        }, handler)
        display = mp.createVirtualDisplay(
            "capture-test", width, height, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler
        )
        handler.postDelayed({ finish() }, DURATION_MS)
    }

    private fun screenSize(): Pair<Int, Int> {
        val dm = getSystemService(DisplayManager::class.java).getDisplay(0)
        val mode = dm.mode
        val rotated = dm.rotation % 2 == 1
        return if (rotated) mode.physicalHeight to mode.physicalWidth
        else mode.physicalWidth to mode.physicalHeight
    }

    private fun onFrame(image: Image) {
        if (finished) return
        frames++
        val now = SystemClock.elapsedRealtime()
        if (now - startedAt < WARMUP_MS || now - lastSampleAt < SAMPLE_EVERY_MS || samples >= MAX_SAMPLES) return
        lastSampleAt = now
        samples++

        val bitmap = image.toBitmap()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val stats = FrameInspector.inspect(pixels, bitmap.width, bitmap.height)
        if (stats.verdict == FrameVerdict.HAS_CONTENT) contentSamples++
        lines += "Sample $samples at ${(now - startedAt) / 1000}s: ${stats.verdict}, " +
            "dark ${(stats.darkFraction * 100).toInt()}%, one colour ${(stats.dominantFraction * 100).toInt()}%"
        File(outputDir(), "sample$samples.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    /** Removes the row padding that ImageReader buffers may carry. */
    private fun Image.toBitmap(): Bitmap {
        val plane = planes[0]
        val paddedWidth = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        if (paddedWidth == width) return padded
        return Bitmap.createBitmap(padded, 0, 0, width, height).also { padded.recycle() }
    }

    private fun finish() {
        if (finished) return
        finished = true
        val summary = when {
            samples == 0 -> "RESULT: INCONCLUSIVE, no frames sampled."
            contentSamples == 0 -> "RESULT: ALL SAMPLES BLANK. The screen on view may be blocked (FLAG_SECURE)."
            else -> "RESULT: $contentSamples of $samples samples have a picture. " +
                "Confirm below that they show the GAME table and not this app."
        }
        File(outputDir(), "report.txt").writeText(
            (listOf(summary) + lines + "Frames received: $frames").joinToString("\n")
        )
        stopSelf()
    }

    override fun onDestroy() {
        finished = true
        handler.removeCallbacksAndMessages(null)
        // Release on the capture thread so no frame is being read at the same time.
        handler.post {
            display?.release()
            reader?.close()
            projection?.stop()
        }
        thread.quitSafely()
        super.onDestroy()
    }

    private fun outputDir() = File(filesDir, DIR).apply { mkdirs() }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Capture test", NotificationManager.IMPORTANCE_LOW)
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Capture test running")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .build()
    }

    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val DIR = "capture-test"
        private const val CHANNEL = "capture"
        private const val WARMUP_MS = 6_000L
        private const val SAMPLE_EVERY_MS = 4_000L
        private const val DURATION_MS = 30_000L
        private const val MAX_SAMPLES = 6
    }
}
