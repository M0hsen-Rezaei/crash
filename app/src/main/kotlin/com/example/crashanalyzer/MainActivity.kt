package com.example.crashanalyzer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Diagnostic screen only; the Compose UI arrives with the real application. */
class MainActivity : Activity() {
    private lateinit var output: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 96, 32, 96)
        }
        root.addView(TextView(this).apply {
            text = "Tap Start, allow capture of the ENTIRE SCREEN, then open the game " +
                "within 5 seconds and keep it visible for 30 seconds. Come back here for the result."
        })
        root.addView(Button(this).apply {
            text = "Start capture test"
            setOnClickListener { requestCapture() }
        })
        output = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(output)
        setContentView(ScrollView(this).apply { addView(root) })

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        }
    }

    override fun onResume() {
        super.onResume()
        showResults()
    }

    private fun requestCapture() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE)
    }

    @Deprecated("Plain Activity keeps this prototype dependency-free")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQUEST_CAPTURE) return
        if (resultCode != RESULT_OK || data == null) {
            output.removeAllViews()
            output.addView(TextView(this).apply { text = "Capture permission was denied." })
            return
        }
        startForegroundService(
            Intent(this, CaptureTestService::class.java)
                .putExtra(CaptureTestService.EXTRA_CODE, resultCode)
                .putExtra(CaptureTestService.EXTRA_DATA, data)
        )
    }

    private fun showResults() {
        output.removeAllViews()
        val dir = File(filesDir, CaptureTestService.DIR)
        val report = File(dir, "report.txt")
        output.addView(TextView(this).apply {
            text = if (report.exists()) report.readText() else "No result yet."
            setTextIsSelectable(true)
        })
        dir.listFiles { f -> f.extension == "png" }?.sorted()?.forEach { file ->
            output.addView(ImageView(this).apply {
                setImageBitmap(BitmapFactory.decodeFile(file.path))
                adjustViewBounds = true
                setPadding(0, 24, 0, 0)
            })
        }
    }

    private companion object {
        const val REQUEST_CAPTURE = 1
    }
}
