package com.motarjem.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread
import kotlin.math.sqrt

class MainActivity : Activity() {
    private val captureRequest = 501
    private var projection: MediaProjection? = null
    private var recorder: AudioRecord? = null
    @Volatile private var capturing = false
    private lateinit var status: TextView
    private lateinit var meter: TextView
    private lateinit var start: Button
    private lateinit var stop: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.keepScreenOn = true
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 38, 28, 24)
            setBackgroundColor(0xFF101827.toInt())
        }
        fun text(value: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) =
            TextView(this).apply {
                this.text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                setPadding(8, 14, 8, 14)
            }
        layout.addView(text("مترجم", 30f))
        layout.addView(text("التقاط صوت الجهاز", 19f, 0xFFB8C5D9.toInt()))
        status = text("جاهز — لا يستخدم الميكروفون", 15f, 0xFF69D6B0.toInt())
        layout.addView(status)
        meter = text("بانتظار صوت النظام", 18f)
        layout.addView(meter)
        start = Button(this).apply {
            this.text = "ابدأ التقاط صوت الجهاز"
            setOnClickListener { requestCapture() }
        }
        stop = Button(this).apply {
            this.text = "إيقاف"
            isEnabled = false
            setOnClickListener { stopCapture() }
        }
        layout.addView(start, LinearLayout.LayoutParams(-1, 56))
        layout.addView(stop, LinearLayout.LayoutParams(-1, 56))
        layout.addView(text(
            "ملاحظة: أندرويد يسمح بالتقاط صوت التطبيقات التي تتيح المشاركة فقط. قد تمنع بعض التطبيقات أو الفيديوهات المحمية الالتقاط.",
            13f, 0xFFFFC66D.toInt()
        ))
        layout.addView(text(
            "هذه النسخة تختبر التقاط صوت النظام فقط؛ محرك تحويل الصوت إلى كلام وترجمته والدبلجة النسائية لم يكتمل بعد.",
            13f, 0xFFB8C5D9.toInt()
        ))
        setContentView(ScrollView(this).apply { addView(layout) })
    }

    private fun requestCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }

    @Deprecated("Deprecated in Android API, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != captureRequest) return
        if (resultCode != RESULT_OK || data == null) {
            status.text = "لم تسمح بالتقاط صوت الجهاز"
            return
        }
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            beginAudioCapture()
        } catch (e: Exception) {
            status.text = "تعذر بدء التقاط الصوت: ${e.message ?: "خطأ"}"
        }
    }

    private fun beginAudioCapture() {
        val mp = projection ?: return
        val sampleRate = 16000
        val config = AudioPlaybackCaptureConfiguration.Builder(mp)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_GAME)
            .addMatchingUsage(android.media.AudioAttributes.USAGE_UNKNOWN)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val minSize = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = (minSize.coerceAtLeast(4096) * 2)
        val audioRecord = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSize)
            .setAudioPlaybackCaptureConfig(config)
            .build()
        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            status.text = "فشل تهيئة التقاط صوت الجهاز"
            return
        }
        recorder = audioRecord
        capturing = true
        audioRecord.startRecording()
        start.isEnabled = false
        stop.isEnabled = true
        status.text = "يلتقط صوت التطبيقات المسموح بها الآن"
        thread(name = "SystemAudioCapture") {
            val buffer = ShortArray(bufferSize / 2)
            while (capturing) {
                val count = try { audioRecord.read(buffer, 0, buffer.size) } catch (_: Exception) { -1 }
                if (count > 0) {
                    var sum = 0.0
                    for (i in 0 until count) {
                        val v = buffer[i].toDouble()
                        sum += v * v
                    }
                    val rms = sqrt(sum / count).toInt()
                    runOnUiThread {
                        if (capturing) meter.text = if (rms > 80) "وصل صوت من الجهاز  •  مستوى $rms" else "التقاط يعمل — بانتظار صوت"
                    }
                } else if (count < 0) {
                    runOnUiThread { status.text = "توقف التقاط الصوت (رمز $count)" }
                    break
                }
            }
        }
    }

    private fun stopCapture() {
        capturing = false
        try { recorder?.stop() } catch (_: Exception) {}
        recorder?.release()
        recorder = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        start.isEnabled = true
        stop.isEnabled = false
        status.text = "متوقف"
        meter.text = "بانتظار صوت النظام"
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }
}
