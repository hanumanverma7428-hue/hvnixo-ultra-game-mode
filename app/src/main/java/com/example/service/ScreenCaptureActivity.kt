package com.example.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle

class ScreenCaptureActivity : Activity() {

    private var requestedMode: String = ScreenCaptureService.MODE_SCREENSHOT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedMode = intent?.getStringExtra(EXTRA_MODE) ?: ScreenCaptureService.MODE_SCREENSHOT

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQUEST_CODE_CAPTURE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CODE_CAPTURE && resultCode == RESULT_OK && data != null) {
            ScreenCaptureService.startWithConsent(
                context = applicationContext,
                resultCode = resultCode,
                data = data,
                mode = requestedMode
            )
        } else {
            GamingSessionStateHolder.update {
                it.copy(statusNotice = "Screen capture permission cancelled")
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        private const val REQUEST_CODE_CAPTURE = 9412
        private const val EXTRA_MODE = "EXTRA_MODE"

        fun launchForScreenshot(context: Context) {
            val intent = Intent(context, ScreenCaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_MODE, ScreenCaptureService.MODE_SCREENSHOT)
            }
            context.startActivity(intent)
        }

        fun launchForRecording(context: Context) {
            val intent = Intent(context, ScreenCaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_MODE, ScreenCaptureService.MODE_RECORD)
            }
            context.startActivity(intent)
        }
    }
}
