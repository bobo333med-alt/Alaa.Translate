package tn.alaa.translate

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

class MainActivity : Activity() {
    companion object {
        private const val REQUEST_MICROPHONE = 4101
        private const val SAMPLE_RATE = 16_000
        private const val MAX_RECORDING_MS = 30_000L
        private val LANGUAGE_CODES = listOf("auto", "ar", "en", "fr")
        private val LANGUAGE_NAMES = listOf("تلقائي", "العربية", "English", "Français")
    }

    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var installer: ModelInstaller
    private lateinit var translationInstaller: MozillaTranslationInstaller
    private lateinit var translationManager: LocalTranslationManager
    private lateinit var ttsInstaller: OfflineTtsInstaller
    private lateinit var ttsStatus: TextView
    private lateinit var ttsDownloadButton: Button
    private lateinit var ttsSpeakButton: Button
    private lateinit var status: TextView
    private lateinit var transcript: TextView
    private lateinit var downloadButton: Button
    private lateinit var recordButton: Button
    private lateinit var stopButton: Button

    private lateinit var translationStatus: TextView
    private lateinit var translationDownloadButton: Button
    private lateinit var translateButton: Button
    private lateinit var translationInput: EditText
    private lateinit var translationOutput: TextView
    private lateinit var sourceSpinner: Spinner
    private lateinit var targetSpinner: Spinner

    @Volatile private var recording = false
    private var recorder: AudioRecord? = null
    private var recordingThread: Thread? = null
    private val pcmLock = Any()
    private var pcmOutput = ByteArrayOutputStream()

    private fun text(value: String, size: Float = 16f, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            gravity = Gravity.CENTER
            setPadding(14, 12, 14, 12)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
        }

    private fun button(value: String, action: () -> Unit) =
        Button(this).apply {
            text = value
            setOnClickListener { action() }
        }

    private fun refreshModelState() {
        val installed = installer.isInstalled()
        status.text = if (installed) {
            "✓ نموذج التعرف على الكلام مثبت. يمكن التسجيل دون إنترنت."
        } else {
            "النموذج غير مثبت. يلزم تنزيله مرة واحدة باتصال إنترنت، ثم يعمل التعرف محلياً."
        }
        downloadButton.isEnabled = !installed
        recordButton.isEnabled = installed && !recording
    }

    private fun installModel() {
        downloadButton.isEnabled = false
        status.text = "جارٍ تنزيل نموذج التعرف الرسمي والتحقق من سلامته… حجمه نحو 279 MB."
        worker.execute {
            try {
                installer.install { done, total ->
                    val percent = if (total > 0) (done * 100 / total).toInt() else 0
                    runOnUiThread { status.text = "تنزيل نموذج التعرف: $percent%" }
                }
                runOnUiThread {
                    status.text = "تم تثبيت النموذج والتحقق منه. يمكنك الآن استخدام التعرف دون إنترنت."
                    refreshModelState()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "تعذر تثبيت النموذج: ${e.message ?: "خطأ غير معروف"}"
                    refreshModelState()
                }
            }
        }
    }

    private fun refreshTranslationState() {
        translationDownloadButton.isEnabled = false
        translateButton.isEnabled = false
        translationStatus.text = "جارٍ فحص نماذج الترجمة المحلية…"
        worker.execute {
            val installed = try { translationInstaller.isInstalledAll() } catch (_: Exception) { false }
            runOnUiThread {
                translationStatus.text = if (installed) {
                    "✓ نماذج العربية والإنجليزية والفرنسية مثبتة. الترجمة تعمل محلياً."
                } else {
                    "نماذج الترجمة غير مكتملة. حمّلها مرة واحدة؛ حجمها بعد التثبيت نحو 147 MB. ثبّت نموذج الصوت أولاً، ثم نماذج الترجمة."
                }
                translationDownloadButton.isEnabled = !installed
                translateButton.isEnabled = installed
            }
        }
    }

    private fun installTranslationModels() {
        translationDownloadButton.isEnabled = false
        translateButton.isEnabled = false
        translationStatus.text = "جارٍ تنزيل نماذج الترجمة الرسمية من Mozilla والتحقق منها…"
        worker.execute {
            try {
                translationInstaller.installAll { file, done, total ->
                    val percent = if (total > 0) (done * 100 / total).toInt() else 0
                    runOnUiThread { translationStatus.text = "تنزيل $file: $percent%" }
                }
                runOnUiThread {
                    translationStatus.text = "اكتمل تثبيت نماذج الترجمة الأربعة والتحقق من بصمات النماذج."
                    refreshTranslationState()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    translationStatus.text = "تعذر تثبيت نماذج الترجمة: ${e.message ?: "خطأ غير معروف"}"
                    refreshTranslationState()
                }
            }
        }
    }

    private fun translateRecognizedText() {
        val recognized = transcript.text.toString().trim()
        if (recognized.isBlank() || recognized == "ستظهر نتيجة التعرف هنا." || recognized == "لم يتم التعرف على كلام واضح.") {
            translationStatus.text = "لا يوجد نص متعرف عليه لترجمته."
            return
        }
        translationInput.setText(recognized)
        translateTypedText()
    }

    private fun refreshTtsState() {
        ttsDownloadButton.isEnabled = false
        ttsSpeakButton.isEnabled = false
        ttsStatus.text = "جارٍ فحص أصوات النطق المحلية…"
        worker.execute {
            val installed = try { ttsInstaller.isInstalledAll() } catch (_: Exception) { false }
            runOnUiThread {
                ttsStatus.text = if (installed) {
                    "✓ أصوات العربية والفرنسية والإنجليزية مثبتة. النطق يعمل دون إنترنت."
                } else {
                    "أصوات النطق غير مثبتة. التنزيل مرة واحدة؛ الحجم بعد التثبيت نحو 145 MB."
                }
                ttsDownloadButton.isEnabled = !installed
                ttsSpeakButton.isEnabled = installed
            }
        }
    }

    private fun installTtsModels() {
        ttsDownloadButton.isEnabled = false
        ttsSpeakButton.isEnabled = false
        ttsStatus.text = "جارٍ تنزيل أصوات النطق والتحقق من بصماتها…"
        worker.execute {
            try {
                ttsInstaller.install { name, done, total ->
                    val percent = if (total > 0) (done * 100 / total).toInt() else 0
                    runOnUiThread { ttsStatus.text = "تنزيل $name: $percent%" }
                }
                runOnUiThread {
                    ttsStatus.text = "اكتمل تثبيت أصوات العربية والفرنسية والإنجليزية والتحقق منها."
                    refreshTtsState()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    ttsStatus.text = "تعذر تثبيت أصوات النطق: ${e.message ?: "خطأ غير معروف"}"
                    refreshTtsState()
                }
            }
        }
    }

    private fun speakTranslation() {
        val value = translationOutput.text.toString().trim()
        if (value.isBlank() || value == "ستظهر الترجمة هنا.") {
            ttsStatus.text = "ترجم النص أولاً حتى يمكن نطق النتيجة."
            return
        }
        val language = listOf("ar", "en", "fr")[targetSpinner.selectedItemPosition]
        ttsSpeakButton.isEnabled = false
        ttsStatus.text = "جارٍ توليد الصوت محلياً…"
        worker.execute {
            try {
                OfflineTtsEngine(ttsInstaller).speak(value, language)
                runOnUiThread {
                    ttsStatus.text = "اكتمل النطق محلياً. لم يُرسل النص إلى أي خادم."
                    ttsSpeakButton.isEnabled = ttsInstaller.isInstalledAll()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    ttsStatus.text = "تعذر نطق النص: ${e.message ?: "خطأ غير معروف"}"
                    ttsSpeakButton.isEnabled = ttsInstaller.isInstalledAll()
                }
            }
        }
    }

    private fun addTtsSection(root: LinearLayout) {
        root.addView(text("4 — النطق الصوتي المحلي", 19f, true))
        root.addView(text("أصوات مستقلة للعربية الفصحى والفرنسية والإنجليزية. لا تدّعي هذه النسخة نطق اللهجة التونسية.", 14f))
        ttsDownloadButton = button("تنزيل أصوات النطق الثلاثة", ::installTtsModels)
        root.addView(ttsDownloadButton)
        ttsStatus = text("لم يتم فحص أصوات النطق بعد.", 14f)
        root.addView(ttsStatus)
        ttsSpeakButton = button("استمع إلى الترجمة", ::speakTranslation).apply { isEnabled = false }
        root.addView(ttsSpeakButton)
    }

    private fun translateTypedText() {
        val input = translationInput.text.toString().trim()
        if (input.isEmpty()) {
            translationStatus.text = "اكتب نصاً أولاً."
            return
        }
        val source = LANGUAGE_CODES[sourceSpinner.selectedItemPosition]
        val target = listOf("ar", "en", "fr")[targetSpinner.selectedItemPosition]
        if (source == target) {
            translationOutput.text = input
            translationStatus.text = "لغة المصدر والهدف متطابقتان."
            return
        }

        translateButton.isEnabled = false
        translationStatus.text = "جارٍ التحميل إلى الذاكرة والترجمة على الهاتف…"
        worker.execute {
            try {
                val translated = translationManager.translate(source, target, input)
                runOnUiThread {
                    translationOutput.text = translated
                    translationStatus.text = "تمت الترجمة محلياً. لم يُرسل النص إلى أي خادم."
                    translateButton.isEnabled = translationInstaller.isInstalledAll()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    translationStatus.text = "فشلت الترجمة المحلية: ${e.message ?: "خطأ غير معروف"}"
                    translateButton.isEnabled = translationInstaller.isInstalledAll()
                }
            }
        }
    }

    private fun startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MICROPHONE)
            return
        }
        if (!installer.isInstalled()) {
            status.text = "ثبّت نموذج التعرف أولاً."
            return
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            status.text = "هذا الجهاز لا يدعم إعداد الصوت المطلوب."
            return
        }
        val audio = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer * 2, 8192)
            )
        } catch (e: Exception) {
            status.text = "تعذر فتح الميكروفون: ${e.message}"
            return
        }
        if (audio.state != AudioRecord.STATE_INITIALIZED) {
            audio.release()
            status.text = "فشل تهيئة الميكروفون."
            return
        }

        synchronized(pcmLock) { pcmOutput = ByteArrayOutputStream() }
        recorder = audio
        recording = true
        recordButton.isEnabled = false
        stopButton.isEnabled = true
        status.text = "جارٍ التسجيل… تحدث الآن. الحد الأقصى 30 ثانية."
        audio.startRecording()

        recordingThread = Thread {
            val buffer = ShortArray(4096)
            val startedAt = System.currentTimeMillis()
            try {
                while (recording && System.currentTimeMillis() - startedAt < MAX_RECORDING_MS) {
                    val count = audio.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        synchronized(pcmLock) {
                            for (i in 0 until count) {
                                val sample = buffer[i].toInt()
                                pcmOutput.write(sample and 0xff)
                                pcmOutput.write((sample shr 8) and 0xff)
                            }
                        }
                    } else if (count < 0) {
                        throw IllegalStateException("تعذرت قراءة الصوت من الميكروفون")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "خطأ في التسجيل: ${e.message}" }
            } finally {
                recording = false
                try {
                    if (audio.recordingState == AudioRecord.RECORDSTATE_RECORDING) audio.stop()
                } catch (_: Exception) { }
                audio.release()
                recorder = null
                val captured = synchronized(pcmLock) { pcmOutput.toByteArray() }
                runOnUiThread {
                    stopButton.isEnabled = false
                    recordButton.isEnabled = installer.isInstalled()
                    if (captured.size < 8_000) {
                        status.text = "التسجيل قصير جداً. حاول مرة أخرى."
                    } else {
                        status.text = "تم التسجيل. جارٍ تحويل الصوت إلى نص محلياً…"
                        runRecognition(captured)
                    }
                }
            }
        }.apply { name = "AlaaAudioCapture"; start() }
    }

    private fun stopRecording() {
        recording = false
        stopButton.isEnabled = false
        status.text = "جارٍ إنهاء التسجيل…"
    }

    private fun runRecognition(pcm: ByteArray) {
        recordButton.isEnabled = false
        worker.execute {
            try {
                val result = OfflineAsrEngine(installer.modelDirectory())
                    .transcribePcm16Mono(pcm, SAMPLE_RATE)
                runOnUiThread {
                    transcript.text = if (result.isBlank()) "لم يتم التعرف على كلام واضح." else result
                    status.text = "اكتمل التعرف على الكلام محلياً. لم يتم إرسال الصوت إلى خادم."
                    recordButton.isEnabled = installer.isInstalled()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "فشل التعرف المحلي: ${e.message ?: "خطأ غير معروف"}"
                    recordButton.isEnabled = installer.isInstalled()
                }
            }
        }
    }

    private fun addTranslationSection(root: LinearLayout) {
        root.addView(text("3 — الترجمة النصية المحلية", 20f, true))
        root.addView(text("يمكن تحديد لغة المصدر تلقائياً أو يدوياً. تدعم هذه النسخة العربية الفصحى والإنجليزية والفرنسية؛ جودة اللهجة التونسية غير مضمونة.", 14f))

        sourceSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, LANGUAGE_NAMES)
            setSelection(0)
        }
        targetSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("العربية", "English", "Français"))
            setSelection(1)
        }
        root.addView(text("من اللغة", 15f, true))
        root.addView(sourceSpinner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(text("إلى اللغة", 15f, true))
        root.addView(targetSpinner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        translationInput = EditText(this).apply {
            hint = "اكتب النص الذي تريد ترجمته"
            minLines = 3
            textDirection = android.view.View.TEXT_DIRECTION_FIRST_STRONG
            gravity = Gravity.TOP or Gravity.START
            setPadding(14, 14, 14, 14)
        }
        root.addView(translationInput, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        translationDownloadButton = button("تنزيل نماذج الترجمة المحلية", ::installTranslationModels)
        root.addView(translationDownloadButton)
        translationStatus = text("نماذج الترجمة لم تُفحص بعد.", 14f)
        root.addView(translationStatus)
        translateButton = button("ترجمة دون إنترنت", ::translateTypedText).apply { isEnabled = false }
        root.addView(translateButton)
        root.addView(text("النتيجة", 17f, true))
        translationOutput = text("ستظهر الترجمة هنا.", 17f)
        translationOutput.textDirection = android.view.View.TEXT_DIRECTION_FIRST_STRONG
        translationOutput.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        root.addView(translationOutput)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installer = ModelInstaller(this)
        translationInstaller = MozillaTranslationInstaller(this)
        translationManager = LocalTranslationManager(this, translationInstaller)
        ttsInstaller = OfflineTtsInstaller(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(18, 22, 18, 22)
        }
        root.addView(text("Alaa.Translate", 28f, true))
        root.addView(text("مترجمك المحلي", 21f, true))
        root.addView(text("مختبر الترجمة دون إنترنت — نسخة تجريبية", 13f))

        root.addView(text("التعرف متعدد اللغات", 17f, true))
        root.addView(text("النموذج متعدد اللغات ويتعرف تلقائياً على اللغة من الصوت. دعم العربية متاح، لكن دقة اللهجة التونسية لم تُثبت بعد وستُختبر على الهاتف.", 14f))

        root.addView(text("1 — نموذج التعرف على الكلام", 19f, true))
        root.addView(text("نموذج متعدد اللغات مفتوح المصدر، حجمه بعد فك الضغط نحو 350 MB. يلزم 700 MB مساحة فارغة أثناء التثبيت. بعد تنزيله يعمل محلياً دون إنترنت."))
        downloadButton = button("تنزيل نموذج التعرف والتحقق منه", ::installModel)
        root.addView(downloadButton)
        status = text("جارٍ فحص ملفات النموذج…", 14f)
        root.addView(status)

        root.addView(text("2 — تحويل الكلام إلى نص دون إنترنت", 19f, true))
        recordButton = button("بدء التسجيل (حتى 30 ثانية)", ::startRecording)
        stopButton = button("إيقاف التسجيل والتعرف", ::stopRecording).apply { isEnabled = false }
        root.addView(recordButton)
        root.addView(stopButton)
        root.addView(text("النص المتعرف عليه", 18f, true))
        transcript = text("ستظهر نتيجة التعرف هنا.", 17f)
        root.addView(transcript)
        root.addView(button("ترجمة النص المتعرف عليه", ::translateRecognizedText))

        addTranslationSection(root)
        addTtsSection(root)

        root.addView(text(
            "مهم: التعرف على الكلام والترجمة والنطق تعمل محلياً بعد تنزيل نماذجها. لا يوجد تحويل سحابي احتياطي.",
            13f
        ))
        setContentView(ScrollView(this).apply { addView(root) })
        refreshModelState()
        refreshTranslationState()
        refreshTtsState()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_MICROPHONE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startRecording()
            } else {
                status.text = "لم تمنح إذن الميكروفون؛ لم يبدأ التسجيل."
            }
        }
    }

    override fun onDestroy() {
        recording = false
        try { recorder?.stop() } catch (_: Exception) { }
        recorder?.release()
        recorder = null
        translationManager.close()
        worker.shutdown()
        super.onDestroy()
    }
}
