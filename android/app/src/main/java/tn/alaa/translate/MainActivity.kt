package tn.alaa.translate

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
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
    }

    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var installer: ModelInstaller
    private lateinit var status: TextView
    private lateinit var transcript: TextView
    private lateinit var downloadButton: Button
    private lateinit var recordButton: Button
    private lateinit var stopButton: Button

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
        status.text = "جارٍ تنزيل النموذج الرسمي والتحقق من سلامته… حجمه نحو 279 MB."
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installer = ModelInstaller(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(18, 22, 18, 22)
        }
        root.addView(text("Alaa.Translate", 28f, true))
        root.addView(text("مترجمك المحلي", 21f, true))
        root.addView(text("مختبر الترجمة دون إنترنت — نسخة تجريبية", 13f))

        val languages = listOf("العربية" to "ar", "Français" to "fr", "English" to "en")
        fun languagePicker(): Spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                languages.map { it.first }
            )
        }
        root.addView(text("لغة الكلام"))
        root.addView(languagePicker())

        root.addView(text("1 — نموذج التعرف على الكلام", 19f, true))
        root.addView(text("نموذج متعدد اللغات مفتوح المصدر، حجمه بعد فك الضغط نحو 350 MB. يحتاج تنزيله مرة واحدة، ثم يعمل محلياً."))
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

        root.addView(text(
            "مهم: هذه المرحلة تنفذ التعرف على الكلام محلياً فقط (ASR). الترجمة النصية المحلية والنطق الصوتي المحلي سيضافان بعد اختيار نماذج مناسبة واختبارها. لا يوجد تحويل سحابي احتياطي.",
            13f
        ))
        setContentView(ScrollView(this).apply { addView(root) })
        refreshModelState()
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
        worker.shutdown()
        super.onDestroy()
    }
}
