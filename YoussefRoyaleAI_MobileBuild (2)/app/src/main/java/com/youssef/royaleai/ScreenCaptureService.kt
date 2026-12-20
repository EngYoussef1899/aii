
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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import java.nio.ByteBuffer

class ScreenCaptureService : Service() {

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var collector: TrainingDataCollector? = null

    private var frameCount = 0

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"

        private const val CHANNEL_ID = "screen_capture"
        private const val TAG = "RoyaleAI"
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
            intent?.getParcelableExtra(
                EXTRA_DATA,
                Intent::class.java
            )
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            Log.e(TAG, "Screen capture permission data is missing")
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Youssef Royale AI")
            .setContentText("تحليل الشاشة يعمل بإذنك")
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

            val manager = getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            projection = manager.getMediaProjection(resultCode, data)

            val metrics = resources.displayMetrics
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val density = metrics.densityDpi

            val handler = Handler(Looper.getMainLooper())

            imageReader = ImageReader.newInstance(
                width,
                height,
                PixelFormat.RGBA_8888,
                2
            )

            imageReader?.setOnImageAvailableListener({ reader ->

                var image: Image? = null

                try {
                    image = reader.acquireLatestImage()

                    if (image != null) {
                        frameCount++

                        // حفظ صورة كل 30 إطاراً
                        if (frameCount % 30 == 0) {
                            val bitmap = imageToBitmap(image)

                            if (bitmap != null) {
                                val savedFile = collector?.saveFrame(bitmap)

                                if (savedFile != null) {
                                    Log.i(
                                        TAG,
                                        "Training image saved: ${savedFile.name}"
                                    )
                                }

                                bitmap.recycle()
                            }

                            Log.i(TAG, "Frames received: $frameCount")
                        }
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "Frame reading error", e)
                } finally {
                    image?.close()
                }

            }, handler)

            projection?.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        Log.i(TAG, "Screen sharing stopped")
                        releaseCapture(false)
                        stopSelf()
                    }
                },
                handler
            )

            virtualDisplay = projection?.createVirtualDisplay(
                "YoussefRoyaleCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                handler
            )

            if (virtualDisplay == null) {
                Log.e(TAG, "VirtualDisplay creation failed")
                stopSelf()
            } else {
                Log.i(
                    TAG,
                    "Screen capture started: ${width}x${height}"
                )
            }

        } catch (e: Exception) {
            Log.e(TAG, "Capture service failed", e)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        return try {
            val plane = image.planes[0]
            val buffer: ByteBuffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride

            val paddedWidth = rowStride / pixelStride

            val paddedBitmap = Bitmap.createBitmap(
                paddedWidth,
                image.height,
                Bitmap.Config.ARGB_8888
            )

            buffer.rewind()
            paddedBitmap.copyPixelsFromBuffer(buffer)

            val result = Bitmap.createBitmap(
                paddedBitmap,
                0,
                0,
                image.width,
                image.height
            )

            paddedBitmap.recycle()
            result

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

    private fun releaseCapture(
        stopProjection: Boolean = true
    ) {
        imageReader?.setOnImageAvailableListener(null, null)

        virtualDisplay?.release()
        virtualDisplay = null

        imageReader?.close()
        imageReader = null

        val currentProjection = projection
        projection = null

        collector = null

        if (stopProjection) {
            currentProjection?.stop()
        }
    }

    override fun onDestroy() {
        releaseCapture()
        stopForeground(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
