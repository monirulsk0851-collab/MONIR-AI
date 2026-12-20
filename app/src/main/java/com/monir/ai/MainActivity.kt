package com.monir.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var ttsReady = false

    private lateinit var statusText: TextView
    private lateinit var resultText: TextView
    private lateinit var listenButton: Button

    companion object {
        private const val REQUEST_RECORD_AUDIO = 100
        private const val LANGUAGE_BENGALI = "bn-BD"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildScreen()
    }

    private fun buildScreen() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(8, 15, 30))
        }

        val title = TextView(this).apply {
            text = "MONIR AI"
            textSize = 32f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            text = "আমি MONIR AI। কথা বলতে মাইক্রোফোন বোতামে চাপ দাও।"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        resultText = TextView(this).apply {
            text = "তোমার কথা এখানে দেখা যাবে।"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        listenButton = Button(this).apply {
            text = "🎤 কথা বলো"
            setOnClickListener { requestMicrophoneAndListen() }
        }

        layout.addView(title)
        layout.addView(statusText)
        layout.addView(resultText)
        layout.addView(listenButton)
        setContentView(layout)
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            val languageResult = tts?.setLanguage(Locale("bn", "BD"))
            if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                statusText.text = "এই ফোনে বাংলা Text-to-Speech ভাষা উপলব্ধ নেই।"
                ttsReady = false
            }
        } else {
            statusText.text = "Text-to-Speech চালু করা যায়নি।"
        }
    }

    private fun requestMicrophoneAndListen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                REQUEST_RECORD_AUDIO
            )
            return
        }
        startListening()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startListening()
            } else {
                statusText.text = "কথা শুনতে Microphone permission দিতে হবে।"
            }
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusText.text = "এই ফোনে Speech Recognition পরিষেবা পাওয়া যাচ্ছে না।"
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                statusText.text = "আমি শুনছি..."
                listenButton.isEnabled = false
            }

            override fun onBeginningOfSpeech() {
                statusText.text = "বলতে থাকো..."
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                statusText.text = "তোমার কথা বুঝতে চেষ্টা করছি..."
            }

            override fun onError(error: Int) {
                listenButton.isEnabled = true
                statusText.text = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "মাইক্রোফোনে সমস্যা হয়েছে। আবার চেষ্টা করো।"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission প্রয়োজন।"
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করো।"
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কথা বোঝা যায়নি। আবার বলো।"
                    else -> "Speech Recognition-এ সমস্যা হয়েছে। আবার চেষ্টা করো।"
                }
            }

            override fun onResults(results: Bundle?) {
                listenButton.isEnabled = true
                val spokenText = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()

                if (spokenText.isBlank()) {
                    statusText.text = "কোনো কথা শনাক্ত করা যায়নি। আবার চেষ্টা করো।"
                    return
                }

                resultText.text = "তুমি বলেছো: $spokenText"
                val reply = "তোমার কথা শুনেছি। আমি MONIR AI।"
                statusText.text = reply
                if (ttsReady) {
                    tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "monir_reply")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE_BENGALI)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer?.startListening(intent)
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
