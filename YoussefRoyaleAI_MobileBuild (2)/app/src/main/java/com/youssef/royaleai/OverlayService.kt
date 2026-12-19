
package com.youssef.royaleai

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var suggestionView: TextView? = null
    private var receiverRegistered = false

    companion object {
        const val ACTION_SUGGESTION =
            "com.youssef.royaleai.ACTION_SUGGESTION"

        const val EXTRA_CARD = "card_name"
        const val EXTRA_REASON = "reason"
        const val EXTRA_PLACEMENT = "placement"
        const val EXTRA_CONFIDENCE = "confidence"
    }

    private val suggestionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_SUGGESTION) return

            val card = intent.getStringExtra(EXTRA_CARD)
                ?: "لا يوجد اقتراح"

            val reason = intent.getStringExtra(EXTRA_REASON)
                ?: ""

            val placement = intent.getStringExtra(EXTRA_PLACEMENT)
                ?: "غير محدد"

            val confidence = intent.getIntExtra(
                EXTRA_CONFIDENCE, 0
            )

            updateSuggestion(
                card,
                reason,
                placement,
                confidence
            )
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (suggestionView != null) {
            return START_NOT_STICKY
        }

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        suggestionView = TextView(this).apply {
            text = "Youssef Royale AI\nبانتظار التحليل..."
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xDD17243A.toInt())
            setPadding(24, 20, 24, 20)
        }

        val type =
            if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 220
        }

        windowManager?.addView(suggestionView, params)

        registerSuggestionReceiver()

        return START_NOT_STICKY
    }

    private fun registerSuggestionReceiver() {
        if (receiverRegistered) return

        val filter = IntentFilter(ACTION_SUGGESTION)

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                suggestionReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(suggestionReceiver, filter)
        }

        receiverRegistered = true
    }

    private fun updateSuggestion(
        card: String,
        reason: String,
        placement: String,
        confidence: Int
    ) {
        suggestionView?.text =
            "Youssef Royale AI\n" +
            "البطاقة: $card\n" +
            "السبب: $reason\n" +
            "المكان: $placement\n" +
            "الثقة: $confidence%"
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            unregisterReceiver(suggestionReceiver)
            receiverRegistered = false
        }

        suggestionView?.let {
            windowManager?.removeView(it)
        }

        suggestionView = null
        windowManager = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
