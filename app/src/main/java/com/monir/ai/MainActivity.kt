package com.monir.ai

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var ttsReady = false
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val history = mutableListOf<Pair<String, String>>()

    private lateinit var statusText: TextView
    private lateinit var chatLayout: LinearLayout
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private lateinit var listenButton: Button
    private lateinit var scrollView: ScrollView

    private val prefs by lazy { getSharedPreferences("monir_ai_settings", MODE_PRIVATE) }
    private val apiUrl: String
        get() = prefs.getString("backend_url", "")?.trim().orEmpty()

    companion object {
        private const val REQUEST_RECORD_AUDIO = 100
        private const val LANGUAGE_BENGALI = "bn-IN"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        tts = TextToSpeech(this, this)
        addMessage("assistant", "আসসালামু আলাইকুম! আমি MONIR AI। আমাকে লিখে অথবা মাইক্রোফোনে কথা বলে প্রশ্ন করতে পারো।")
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(Color.rgb(8, 15, 30))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "MONIR AI"
            textSize = 27f
            setTextColor(Color.CYAN)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val settings = Button(this).apply {
            text = "⚙"
            setOnClickListener { showBackendSettings() }
        }
        header.addView(title)
        header.addView(settings)

        statusText = TextView(this).apply {
            text = "বাংলা AI সহকারী"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 6, 0, 12)
        }

        chatLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 4, 4, 4)
        }
        scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(chatLayout)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }

        input = EditText(this).apply {
            hint = "এখানে প্রশ্ন লিখুন..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setSingleLine(false)
            minLines = 1
            maxLines = 4
            setPadding(14, 10, 14, 10)
            setBackgroundColor(Color.rgb(28, 39, 58))
        }

        sendButton = Button(this).apply {
            text = "পাঠান"
            setOnClickListener {
                val message = input.text.toString().trim()
                if (message.isNotEmpty()) {
                    input.text.clear()
                    sendMessage(message)
                }
            }
        }
        listenButton = Button(this).apply {
            text = "🎤 কথা বলুন"
            setOnClickListener { requestMicrophoneAndListen() }
        }

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 10, 0, 0)
            addView(input)
            val buttons = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(listenButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(sendButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
            addView(buttons)
        }

        root.addView(header)
        root.addView(statusText)
        root.addView(scrollView)
        root.addView(composer)
        setContentView(root)
    }

    private fun addMessage(role: String, message: String) {
        val label = if (role == "user") "তুমি" else "MONIR AI"
        val bubble = TextView(this).apply {
            text = "$label\n$message"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(14, 10, 14, 10)
            setBackgroundColor(if (role == "user") Color.rgb(30, 75, 105) else Color.rgb(35, 48, 68))
        }
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 5, 0, 5) }
        chatLayout.addView(bubble, params)
        scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun sendMessage(message: String) {
        addMessage("user", message)
        history.add("user" to message)
        if (apiUrl.isBlank()) {
            val notice = "AI সার্ভার এখনো সংযুক্ত করা হয়নি। ⚙ সেটিংসে তোমার নিরাপদ AI সার্ভারের URL বসাতে হবে।"
            addMessage("assistant", notice)
            statusText.text = "AI সার্ভার সেটআপ বাকি"
            history.add("assistant" to notice)
            return
        }
        setBusy(true)
        statusText.text = "MONIR AI উত্তর তৈরি করছে..."
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                val endpoint = apiUrl.trimEnd('/') + "/chat"
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val turns = JSONArray()
                history.dropLast(1).takeLast(10).forEach { (role, text) ->
                    turns.put(JSONObject().put("role", role).put("text", text))
                }
                val payload = JSONObject()
                    .put("message", message)
                    .put("history", turns)
                    .toString()
                connection.outputStream.use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) throw IllegalStateException("সার্ভার Error ($code)")
                val reply = JSONObject(response).optString("reply").trim()
                if (reply.isBlank()) throw IllegalStateException("সার্ভার থেকে উত্তর পাওয়া যায়নি")
                mainHandler.post {
                    addMessage("assistant", reply)
                    history.add("assistant" to reply)
                    statusText.text = "প্রস্তুত"
                    if (ttsReady) tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "monir_reply")
                    setBusy(false)
                }
            } catch (error: Exception) {
                mainHandler.post {
                    val msg = "সংযোগে সমস্যা হয়েছে: ${error.message ?: "আবার চেষ্টা করুন"}"
                    addMessage("assistant", msg)
                    statusText.text = "সংযোগ পরীক্ষা করুন"
                    setBusy(false)
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        sendButton.isEnabled = !busy
        listenButton.isEnabled = !busy
        input.isEnabled = !busy
    }

    private fun showBackendSettings() {
        val field = EditText(this).apply {
            hint = "https://your-worker.workers.dev"
            setText(apiUrl)
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("AI সার্ভার সেটিংস")
            .setMessage("তোমার নিরাপদ backend URL দাও। Gemini API key অ্যাপে নয়, backend-এ থাকবে।")
            .setView(field)
            .setPositiveButton("সংরক্ষণ") { _, _ ->
                val value = field.text.toString().trim().trimEnd('/')
                if (value.isNotBlank() && value.startsWith("https://")) {
                    prefs.edit().putString("backend_url", value).apply()
                    statusText.text = "AI সার্ভার URL সংরক্ষিত"
                    Toast.makeText(this, "সার্ভার URL সংরক্ষণ হয়েছে", Toast.LENGTH_SHORT).show()
                } else if (value.isBlank()) {
                    prefs.edit().remove("backend_url").apply()
                    statusText.text = "AI সার্ভার URL মুছে ফেলা হয়েছে"
                } else {
                    Toast.makeText(this, "নিরাপত্তার জন্য HTTPS URL ব্যবহার করো", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            var result = tts?.setLanguage(Locale("bn", "IN"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                result = tts?.setLanguage(Locale("bn"))
            }
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                statusText.text = "ফোনে বাংলা Text-to-Speech ভাষা নেই"
                ttsReady = false
            }
        }
    }

    private fun requestMicrophoneAndListen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_RECORD_AUDIO)
        } else startListening()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startListening()
            } else {
                Toast.makeText(this, "ভয়েস ব্যবহারে Microphone permission দরকার", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "এই ফোনে Speech Recognition পাওয়া যাচ্ছে না", Toast.LENGTH_LONG).show()
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { statusText.text = "আমি শুনছি..." }
            override fun onBeginningOfSpeech() { statusText.text = "বলতে থাকো..." }
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { statusText.text = "কথা বুঝছি..." }
            override fun onError(error: Int) {
                listenButton.isEnabled = true
                statusText.text = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission দরকার"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ইন্টারনেট পরীক্ষা করো"
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কথা বোঝা যায়নি, আবার বলো"
                    else -> "ভয়েসে সমস্যা হয়েছে, আবার চেষ্টা করো"
                }
            }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) sendMessage(spoken)
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE_BENGALI)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speechRecognizer?.startListening(intent)
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        executor.shutdownNow()
        super.onDestroy()
    }
}
