package com.youssef.royaleai

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {

    private val requestCode = 1001
    private val imagePickerRequestCode = 1002

    private lateinit var imageInfo: TextView
    private lateinit var cardName: EditText
    private lateinit var objectType: EditText
    private lateinit var centerX: EditText
    private lateinit var centerY: EditText

    private var selectedImage: File? = null

    private lateinit var labeler: TrainingDataLabeler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        labeler = TrainingDataLabeler(this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
        }

        val title = TextView(this).apply {
            text = "Youssef Royale AI\nتحليل الشاشة وتصنيف الصور"
            textSize = 23f
            gravity = Gravity.CENTER
        }

        val start = Button(this).apply {
            text = "بدء تحليل الشاشة"
            setOnClickListener {
                val manager = getSystemService(
                    MEDIA_PROJECTION_SERVICE
                ) as MediaProjectionManager

                startActivityForResult(
                    manager.createScreenCaptureIntent(),
                    requestCode
                )
            }
        }

        val overlay = Button(this).apply {
            text = "تشغيل العلامة العائمة"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                } else {
                    startService(
                        Intent(
                            this@MainActivity,
                            OverlayService::class.java
                        )
                    )
                }
            }
        }

        val stop = Button(this).apply {
            text = "إيقاف تحليل الشاشة"
            setOnClickListener {
                stopService(
                    Intent(
                        this@MainActivity,
                        ScreenCaptureService::class.java
                    )
                )
            }
        }

        val section = TextView(this).apply {
            text = "\nقسم تصنيف صور التدريب"
            textSize = 20f
        }

        imageInfo = TextView(this).apply {
            text = "لم يتم اختيار صورة"
            textSize = 16f
        }

        val chooseImage = Button(this).apply {
            text = "اختيار صورة من المعرض"
            setOnClickListener {
                chooseLatestImage()
            }
        }

        cardName = EditText(this).apply {
            hint = "اسم الجندي أو المبنى، مثال: Baby Dragon"
            textSize = 16f
        }

        objectType = EditText(this).apply {
            hint = "النوع: enemy أو friendly أو tower"
            textSize = 16f
        }

        centerX = EditText(this).apply {
            hint = "مركز الجسم X من 0 إلى 1"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        centerY = EditText(this).apply {
            hint = "مركز الجسم Y من 0 إلى 1"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val saveLabel = Button(this).apply {
            text = "حفظ تصنيف الصورة"
            setOnClickListener {
                saveImageLabel()
            }
        }

        val count = TextView(this).apply {
            text = "عدد التصنيفات: ${labeler.getLabelCount()}"
            textSize = 16f
            tag = "label_count"
        }

        layout.addView(title)
        layout.addView(start)
        layout.addView(overlay)
        layout.addView(stop)
        layout.addView(section)
        layout.addView(imageInfo)
        layout.addView(chooseImage)
        layout.addView(cardName)
        layout.addView(objectType)
        layout.addView(centerX)
        layout.addView(centerY)
        layout.addView(saveLabel)
        layout.addView(count)

        val scroll = ScrollView(this)
        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun chooseLatestImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        startActivityForResult(
            intent,
            imagePickerRequestCode
        )
    }

    private fun saveSelectedImage(uri: Uri) {
        try {
            val folder = File(
                getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                "YoussefRoyaleAI/TrainingData"
            )

            if (!folder.exists() && !folder.mkdirs()) {
                throw Exception("تعذر إنشاء مجلد التدريب")
            }

            val extension = when (contentResolver.getType(uri)) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }

            val imageFile = File(
                folder,
                "selected_${System.currentTimeMillis()}.$extension"
            )

            val input = contentResolver.openInputStream(uri)
                ?: throw Exception("تعذر فتح الصورة")

            input.use {
                imageFile.outputStream().use { output ->
                    it.copyTo(output)
                }
            }

            selectedImage = imageFile
            imageInfo.text = "الصورة المختارة: ${imageFile.name}"

            showMessage("تم اختيار الصورة بنجاح")

        } catch (e: Exception) {
            showMessage("فشل اختيار الصورة: ${e.message}")
        }
    }

    private fun saveImageLabel() {
        val image = selectedImage

        if (image == null || !image.exists()) {
            showMessage("اختر صورة أولاً")
            return
        }

        val name = cardName.text.toString().trim()
        val type = objectType.text.toString().trim()

        val x = centerX.text.toString().toFloatOrNull()
        val y = centerY.text.toString().toFloatOrNull()

        if (name.isBlank() || x == null || y == null) {
            showMessage("أدخل الاسم وإحداثيات X و Y")
            return
        }

        val saved = labeler.labelImage(
            image.name,
            name,
            type,
            x,
            y
        )

        if (saved) {
            showMessage("تم حفظ التصنيف")
            cardName.text.clear()
            centerX.text.clear()
            centerY.text.clear()
        } else {
            showMessage(
                "فشل الحفظ. تحقق من النوع والإحداثيات"
            )
        }
    }

    private fun showMessage(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()
    }

    @Deprecated("Activity result callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == imagePickerRequestCode) {
            if (resultCode == RESULT_OK && data?.data != null) {
                saveSelectedImage(data.data!!)
            } else {
                showMessage("لم يتم اختيار صورة")
            }
            return
        }

        if (requestCode == this.requestCode) {
            if (resultCode == RESULT_OK && data != null) {

                val serviceIntent = Intent(
                    this,
                    ScreenCaptureService::class.java
                ).apply {
                    putExtra(
                        ScreenCaptureService.EXTRA_RESULT_CODE,
                        resultCode
                    )
                    putExtra(
                        ScreenCaptureService.EXTRA_DATA,
                        data
                    )
                }

                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }

                showMessage("بدأت خدمة التقاط الشاشة")
            } else {
                showMessage("لم توافق على مشاركة الشاشة")
            }
        }
    }
}
