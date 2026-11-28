package com.example.service

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.prefs.HvnixoPreferences
import com.example.i18n.LocaleContextHelper
import kotlinx.coroutines.runBlocking

class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingPfd: ParcelFileDescriptor? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun locCtx(): Context {
        val lang = runCatching {
            runBlocking { HvnixoPreferences(applicationContext).getSettingsOnce().language }
        }.getOrElse { LocaleContextHelper.resolvePreferredLanguage(this) }
        return LocaleContextHelper.localizedContext(this, lang)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_RECORDING -> {
                stopRecordingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                ensureChannel()
                val ctx = locCtx()
                val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_tile_gamepad)
                    .setContentTitle(ctx.getString(R.string.notif_capture_title))
                    .setContentText(ctx.getString(R.string.notif_capture_body))
                    .setOngoing(true)
                    .build()
                startForeground(NOTIFICATION_ID, notification)

                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data: Intent? = intent.getParcelableExtra(EXTRA_DATA)
                val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_SCREENSHOT

                if (resultCode != Activity.RESULT_OK || data == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                mediaProjection = mpm.getMediaProjection(resultCode, data)?.apply {
                    registerCallback(object : MediaProjection.Callback() {
                        override fun onStop() {
                            cleanupResources()
                            GamingSessionStateHolder.update { it.copy(isScreenRecording = false) }
                        }
                    }, mainHandler)
                }

                if (mode == MODE_RECORD) {
                    startScreenRecording()
                } else {
                    captureSingleScreenshot()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun captureSingleScreenshot() {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(720)
        val height = metrics.heightPixels.coerceAtLeast(1280)
        val density = metrics.densityDpi

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "HVNIXO_Screenshot",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            mainHandler
        )

        mainHandler.postDelayed({
            runCatching {
                val image = reader.acquireLatestImage()
                if (image != null) {
                    val planes = image.planes
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val rawBitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    rawBitmap.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
                    rawBitmap.recycle()
                    image.close()

                    saveScreenshotToGallery(cropped)
                    cropped.recycle()
                    Toast.makeText(
                        applicationContext,
                        locCtx().getString(R.string.toast_screenshot_saved),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            cleanupResources()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }, 380L)
    }

    private fun saveScreenshotToGallery(bitmap: Bitmap) {
        val fileName = "HVNIXO_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/HVNIXO")
            }
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun startScreenRecording() {
        val metrics = resources.displayMetrics
        val rawW = metrics.widthPixels
        val rawH = metrics.heightPixels
        // Keep even dimensions & cap at 1080p scale for broad codec compatibility
        val scale = if (maxOf(rawW, rawH) > 1920) 1920f / maxOf(rawW, rawH) else 1f
        val width = ((rawW * scale).toInt() / 2) * 2
        val height = ((rawH * scale).toInt() / 2) * 2
        val density = metrics.densityDpi

        val fileName = "HVNIXO_REC_${System.currentTimeMillis()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/HVNIXO")
            }
        }
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            stopRecordingAndSelf()
            return
        }
        val pfd = contentResolver.openFileDescriptor(uri, "rw")
        if (pfd == null) {
            stopRecordingAndSelf()
            return
        }
        recordingPfd = pfd

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val prepared = runCatching {
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setOutputFile(pfd.fileDescriptor)
            recorder.setVideoSize(width, height)
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            recorder.setVideoEncodingBitRate(6_000_000)
            recorder.setVideoFrameRate(30)
            recorder.prepare()
            true
        }.getOrDefault(false)

        if (!prepared) {
            runCatching { recorder.release() }
            stopRecordingAndSelf()
            return
        }

        mediaRecorder = recorder
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "HVNIXO_Recording",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            recorder.surface,
            null,
            mainHandler
        )

        runCatching {
            recorder.start()
            GamingSessionStateHolder.update { it.copy(isScreenRecording = true) }
            Toast.makeText(applicationContext, "Screen recording started", Toast.LENGTH_SHORT).show()
        }.onFailure {
            stopRecordingAndSelf()
        }
    }

    private fun stopRecordingAndSelf() {
        runCatching { mediaRecorder?.stop() }
        cleanupResources()
        GamingSessionStateHolder.update { it.copy(isScreenRecording = false) }
        Toast.makeText(applicationContext, "Recording saved to Movies/HVNIXO", Toast.LENGTH_SHORT).show()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanupResources() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { recordingPfd?.close() }
        recordingPfd = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
    }

    override fun onDestroy() {
        cleanupResources()
        GamingSessionStateHolder.update { it.copy(isScreenRecording = false) }
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "HVNIXO Screen Capture",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(ch)
        }
    }

    companion object {
        private const val CHANNEL_ID = "hvnixo_screen_capture"
        private const val NOTIFICATION_ID = 4109
        private const val ACTION_START = "ACTION_CAPTURE_START"
        private const val ACTION_STOP_RECORDING = "ACTION_CAPTURE_STOP"
        private const val EXTRA_RESULT_CODE = "EXTRA_RESULT_CODE"
        private const val EXTRA_DATA = "EXTRA_DATA"
        private const val EXTRA_MODE = "EXTRA_MODE"
        const val MODE_SCREENSHOT = "SCREENSHOT"
        const val MODE_RECORD = "RECORD"

        fun startWithConsent(context: Context, resultCode: Int, data: Intent, mode: String) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
                putExtra(EXTRA_MODE, mode)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_STOP_RECORDING
            }
            runCatching { context.startService(intent) }
        }
    }
}
