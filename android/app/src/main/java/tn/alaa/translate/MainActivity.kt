package tn.alaa.translate

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

class MainActivity : Activity() {
    private fun label(text: String, size: Float = 18f) = TextView(this).apply {
        this.text = text
        textSize = size
        gravity = Gravity.CENTER
        setPadding(16, 14, 16, 14)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 36, 24, 24)
        }
        root.addView(label("Alaa.Translate", 28f))
        root.addView(label("مترجمك المحلي — نسخة Android التجريبية", 17f))

        val languages = listOf(
            "العربية" to "ar", "Français" to "fr", "English" to "en",
            "Deutsch" to "de", "Italiano" to "it", "Español" to "es"
        )
        fun languagePicker(): Spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                languages.map { it.first })
        }
        root.addView(label("اللغة الأصلية"))
        root.addView(languagePicker())
        root.addView(label("لغة الترجمة"))
        root.addView(languagePicker().apply { setSelection(1) })

        root.addView(label(
            "وضع العمل المحلي: غير جاهز بعد\nلم يتم تثبيت نماذج الترجمة أو الصوت على الهاتف.\nلن نرسل نصك أو صوتك إلى خدمة سحابية في هذا الوضع.",
            16f
        ))
        root.addView(label(
            "هذه نسخة تأسيسية للتطبيق الأصلي. اختيار اللغات يعمل، أما الترجمة دون إنترنت والتعرف على الكلام والنطق فما زالت قيد الدمج والاختبار.",
            14f
        ))
        setContentView(root)
    }
}
