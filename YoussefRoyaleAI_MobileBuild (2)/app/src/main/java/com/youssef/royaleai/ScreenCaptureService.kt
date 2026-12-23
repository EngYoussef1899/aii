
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
    private var detector: YoloDetector? = null

    private var frameCount = 0

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"

        private const val CHANNEL_ID = "screen_capture"
        private const val TAG = "RoyaleAI"

        private const val SAVE_EVERY_FRAMES = 30
        private const val ANALYZE_EVERY_FRAMES = 6
        private const val MAX_DISPLAYED_DETECTIONS = 5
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
            detector = YoloDetector(this)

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

            val shouldAnalyze =
                frameCount % ANALYZE_EVERY_FRAMES == 0

            val shouldSave =
                frameCount % SAVE_EVERY_FRAMES == 0

            if (!shouldAnalyze && !shouldSave) return

            bitmap = imageToBitmap(image) ?: return

            if (shouldAnalyze) {
                analyzeFrame(bitmap)
            }

            if (shouldSave) {
                val saved = collector.saveFrame(bitmap)

                if (saved != null) {
                    Log.i(TAG, "Training image saved: ${saved.name}")
                } else {
                    Log.w(TAG, "Training image not saved")
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Frame processing error", e)

        } finally {
            bitmap?.recycle()
            image?.close()
        }
    }

    private fun analyzeFrame(bitmap: Bitmap) {
        try {
            val detections = detector?.detect(bitmap)
                ?: return

            val best = detections
                .sortedByDescending { it.confidence }
                .take(MAX_DISPLAYED_DETECTIONS)

            if (best.isEmpty()) {
                sendSuggestion(
                    card = "لم يتم كشف عناصر",
                    reason = "النموذج يعمل وينتظر عناصر معروفة",
                    placement = "غير محدد",
                    confidence = 0
                )
                return
            }

            val names = best.joinToString("، ") {
                it.className
            }

            val averageConfidence = (
                best.map { it.confidence }.average() * 100
            ).toInt().coerceIn(0, 100)

            val positions = best.joinToString(" | ") {
                val centerX =
                    ((it.left + it.right) / 2f / bitmap.width * 100)
                        .toInt()

                val centerY =
                    ((it.top + it.bottom) / 2f / bitmap.height * 100)
                        .toInt()

                "${it.className}: X$centerX% Y$centerY%"
            }

            sendSuggestion(
                card = names,
                reason = "تم كشف ${best.size} عناصر",
                placement = positions,
                confidence = averageConfidence
            )

            Log.i(TAG, "Detected: $names")

        } catch (e: Exception) {
            Log.e(TAG, "YOLO analysis failed", e)
        }
    }

    private fun sendSuggestion(
        card: String,
        reason: String,
        placement: String,
        confidence: Int
    ) {
        val intent = Intent(
            OverlayService.ACTION_SUGGESTION
        ).apply {
            setPackage(packageName)

            putExtra(OverlayService.EXTRA_CARD, card)
            putExtra(OverlayService.EXTRA_REASON, reason)
            putExtra(OverlayService.EXTRA_PLACEMENT, placement)
            putExtra(OverlayService.EXTRA_CONFIDENCE, confidence)
        }

        sendBroadcast(intent)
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

        if (stopProjection) {
            currentProjection?.stop()
        }

        try {
            detector?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Detector close failed", e)
        }

        detector = null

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
