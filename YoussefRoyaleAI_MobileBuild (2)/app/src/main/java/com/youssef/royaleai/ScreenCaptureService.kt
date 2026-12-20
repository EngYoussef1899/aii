
package com.youssef.royaleai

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
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.Log

class ScreenCaptureService : Service() {

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private lateinit var collector: TrainingDataCollector

    private var frameCount = 0

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"

        private const val CHANNEL_ID = "screen_capture"
        private const val TAG = "RoyaleAI"
        private const val SAVE_EVERY_FRAMES = 30
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (projection != null) return START_NOT_STICKY

        val resultCode = intent?.getIntExtra(
            EXTRA_RESULT_CODE,
            Activity.RESULT_CANCELED
        ) ?: Activity.RESULT_CANCELED

        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Youssef Royale AI")
            .setContentText("التقاط الشاشة يعمل بإذنك")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                1001,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(1001, notification)
        }

        try {
            collector = TrainingDataCollector(this)

            captureThread = HandlerThread("RoyaleAICapture").apply {
                start()
            }
            captureHandler = Handler(captureThread!!.looper)

            val manager = getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            projection = manager.getMediaProjection(resultCode, data)

            val metrics = resources.displayMetrics
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val density = metrics.densityDpi

            imageReader = ImageReader.newInstance(
                width,
                height,
                PixelFormat.RGBA_8888,
                2
            )

            imageReader?.setOnImageAvailableListener(
                { reader ->
                    processLatestFrame(reader)
                },
                captureHandler
            )

            projection?.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        Log.i(TAG, "Screen sharing stopped")
                        releaseCapture(false)
                        stopSelf()
                    }
                },
                captureHandler
            )

            virtualDisplay = projection?.createVirtualDisplay(
                "YoussefRoyaleCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                captureHandler
            )

            if (virtualDisplay == null) {
                throw IllegalStateException(
                    "VirtualDisplay creation failed"
                )
            }

            Log.i(TAG, "Capture started: ${width}x${height}")

        } catch (e: Exception) {
            Log.e(TAG, "Capture service failed", e)
            releaseCapture()
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun processLatestFrame(reader: ImageReader) {
        var image: Image? = null
        var bitmap: Bitmap? = null

        try {
            image = reader.acquireLatestImage() ?: return

            frameCount++

            if (frameCount % SAVE_EVERY_FRAMES == 0) {
                bitmap = imageToBitmap(image)

                if (bitmap != null) {
                    val saved = collector.saveFrame(bitmap)

                    if (saved != null) {
                        Log.i(
                            TAG,
                            "Training image saved: ${saved.name}"
                        )
                    } else {
                        Log.w(
                            TAG,
                            "Image not saved. Check storage or image limit."
                        )
                    }
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Frame processing error", e)

        } finally {
            bitmap?.recycle()
            image?.close()
        }
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        return try {
            val plane = image.planes.firstOrNull() ?: return null

            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride

            if (pixelStride <= 0 || rowStride <= 0) {
                return null
            }

            val rowPadding =
                (rowStride - pixelStride * image.width) / pixelStride

            val paddedWidth = image.width + rowPadding

            val paddedBitmap = Bitmap.createBitmap(
                paddedWidth,
                image.height,
                Bitmap.Config.ARGB_8888
            )

            val buffer = plane.buffer.duplicate()
            buffer.rewind()

            paddedBitmap.copyPixelsFromBuffer(buffer)

            if (paddedWidth == image.width) {
                paddedBitmap
            } else {
                val cropped = Bitmap.createBitmap(
                    paddedBitmap,
                    0,
                    0,
                    image.width,
                    image.height
                )
                paddedBitmap.recycle()
                cropped
            }

        } catch (e: Exception) {
            Log.e(TAG, "Bitmap conversion failed", e)
            null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Screen Capture",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun releaseCapture(stopProjection: Boolean = true) {
        imageReader?.setOnImageAvailableListener(null, null)

        virtualDisplay?.release()
        virtualDisplay = null

        imageReader?.close()
        imageReader = null

        val currentProjection = projection
        projection = null

        if (stopProjection) {
            currentProjection?.stop()
        }

        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null
    }

    override fun onDestroy() {
        releaseCapture()
        stopForeground(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
