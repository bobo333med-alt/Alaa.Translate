package tn.alaa.translate

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

class MainActivity : Activity() {
    private fun label(text: String, size: Float = 16f, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            gravity = Gravity.CENTER
            setPadding(14, 12, 14, 12)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
        }

    private fun row(parent: LinearLayout, text: String, color: Int) {
        parent.addView(label(text).apply { setTextColor(color) })
    }

    private fun runtimeAvailable(): Boolean = try {
        Class.forName("com.k2fsa.sherpa.onnx.OfflineRecognizer")
        true
    } catch (_: Throwable) {
        false
    }

    private fun buildScreen() {
        val ink = 0xff263238.toInt()
        val green = 0xff287a46.toInt()
        val amber = 0xff9a6500.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(20, 24, 20, 24)
        }
        root.addView(label("Alaa.Translate", 28f, true))
        root.addView(label("مترجمك المحلي", 20f, true))
        root.addView(label("نسخة Android التجريبية — مختبر المحرك المحلي", 13f))

        val languages = listOf(
            "العربية" to "ar", "Français" to "fr", "English" to "en",
            "Deutsch" to "de", "Italiano" to "it", "Español" to "es"
        )
        fun languagePicker(): Spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                languages.map { it.first })
        }
        root.addView(label("لغة الإدخال"))
        root.addView(languagePicker())
        root.addView(label("لغة الإخراج"))
        root.addView(languagePicker().apply { setSelection(1) })

        root.addView(label("فحص مكونات التشغيل", 19f, true))
        val runtimeOk = runtimeAvailable()
        row(root,
            if (runtimeOk) "✓ مكتبة sherpa-onnx موجودة داخل التطبيق"
            else "✕ مكتبة sherpa-onnx غير متاحة في حزمة التطبيق",
            if (runtimeOk) green else amber)
        row(root, "✕ نموذج التعرف على الكلام (ASR): غير مثبت", amber)
        row(root, "✕ نموذج الترجمة المحلي (MT): غير مثبت", amber)
        row(root, "✕ صوت النطق المحلي (TTS): غير مثبت", amber)

        root.addView(label(
            "حالة الترجمة دون إنترنت: غير مفعّلة\nلن يتم إرسال النص أو الصوت إلى الإنترنت تلقائياً.",
            16f, true
        ))
        root.addView(label(
            "هذه النسخة تفحص وجود مكتبة التشغيل فقط. لا تعتبر الترجمة أو الميكروفون أو النطق جاهزاً قبل تثبيت النماذج وربطها واختبارها على الهاتف.",
            13f
        ))
        root.addView(label(
            "الخطوة التالية: إضافة حزم نماذج موثقة الترخيص واللغة، ثم ربط ASR → MT → TTS واختبارها دون اتصال.",
            13f
        ))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }
}
