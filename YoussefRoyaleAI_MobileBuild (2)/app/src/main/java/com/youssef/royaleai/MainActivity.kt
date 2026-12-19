package com.youssef.royaleai

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val screenRequestCode = 1001
    private var screenPermissionCode = 0
    private var screenPermissionData: Intent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val title = TextView(this).apply {
            text = "Youssef Royale AI\nتطوير تحليل الشاشة"
            textSize = 24f
            gravity = Gravity.CENTER
        }

        val note = TextView(this).apply {
            text = "سيطلب التطبيق إذنك لمشاركة الشاشة. لن يتحكم باللعبة."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }

        val overlayButton = Button(this).apply {
            text = "تشغيل العلامة العائمة"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    startService(
                        Intent(this@MainActivity, OverlayService::class.java)
                    )
                }
            }
        }

        val screenButton = Button(this).apply {
            text = "طلب إذن تحليل الشاشة"
            setOnClickListener {
                val manager = getSystemService(
                    MEDIA_PROJECTION_SERVICE
                ) as MediaProjectionManager

                startActivityForResult(
                    manager.createScreenCaptureIntent(),
                    screenRequestCode
                )
            }
        }

        val stopButton = Button(this).apply {
            text = "إيقاف العلامة"
            setOnClickListener {
                stopService(
                    Intent(this@MainActivity, OverlayService::class.java)
                )
            }
        }

        layout.addView(title)
        layout.addView(note)
        layout.addView(screenButton)
        layout.addView(overlayButton)
        layout.addView(stopButton)

        setContentView(layout)
    }

    @Deprecated("Using the Activity result callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == screenRequestCode) {
            if (resultCode == RESULT_OK && data != null) {
                screenPermissionCode = resultCode
                screenPermissionData = data

                Toast.makeText(
                    this,
                    "تم منح إذن الشاشة بنجاح",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                screenPermissionData = null

                Toast.makeText(
                    this,
                    "لم يتم منح إذن الشاشة",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
