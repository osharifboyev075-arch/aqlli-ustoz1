package uz.aqlliustoz.app

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var chat: TextView
    private lateinit var question: EditText
    private lateinit var tts: TextToSpeech
    private var aiEndpoint = "" // Set your secure HTTPS backend URL after deploying it.
    private val offlineLessons = mapOf(
        "matematika" to "Matematika — sonlar, amallar va masalalarni o‘rganamiz. Masalangizni yozing.",
        "ingliz" to "Ingliz tili: Hello — Salom, Thank you — Rahmat, How are you? — Ahvolingiz qanday?",
        "tarix" to "Tarix — o‘tmishdagi voqealar va insoniyat taraqqiyotini o‘rganadigan fan.",
        "fizika" to "Fizika — tabiat hodisalari, harakat, kuch, energiya va moddalarning xossalarini o‘rganadi."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildScreen()
        addMessage("Aqlli Ustoz", "Assalomu alaykum! Men sizning o‘quv yordamchingizman. Savolingizni yozing yoki mikrofonni bosing.")
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 20)
            setBackgroundColor(0xFFF4F6FB.toInt())
        }
        val title = TextView(this).apply {
            text = "🎓 Aqlli Ustoz"
            textSize = 28f
            setTextColor(0xFF243B73.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(title, LinearLayout.LayoutParams(-1, 64))
        val subtitle = TextView(this).apply {
            text = "AI yordamchi • O‘zbek tilida"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFF52617A.toInt())
        }
        root.addView(subtitle)
        val scroll = ScrollView(this)
        chat = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFF172033.toInt())
            setPadding(14, 18, 14, 18)
        }
        scroll.addView(chat)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        question = EditText(this).apply {
            hint = "Savolingizni yozing..."
            textSize = 16f
            setSingleLine(false)
        }
        root.addView(question, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val mic = Button(this).apply { text = "🎤 Ovoz"; setOnClickListener { listen() } }
        val send = Button(this).apply { text = "Yuborish"; setOnClickListener { ask(question.text.toString().trim()) } }
        buttons.addView(mic, LinearLayout.LayoutParams(0, -2, 1f))
        buttons.addView(send, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(buttons)
        val offline = TextView(this).apply {
            text = "Internet bo‘lmasa ham darslar va oddiy yordam ishlaydi."
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 0)
            setTextColor(0xFF64748B.toInt())
        }
        root.addView(offline)
        setContentView(root)
    }

    private fun addMessage(who: String, text: String) {
        runOnUiThread { chat.append("\n$who:\n$text\n"); if (who == "Aqlli Ustoz" && ::tts.isInitialized) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aqlli-reply") }
    }

    private fun ask(text: String) {
        if (text.isBlank()) return
        question.setText("")
        addMessage("Siz", text)
        if (aiEndpoint.isBlank()) {
            addMessage("Aqlli Ustoz", offlineAnswer(text) + "\n\nEslatma: haqiqiy onlayn AI hali server manzili ulanmagan. API kalitini telefondagi ilovaga joylashtirmaymiz; xavfsiz server orqali ulaymiz.")
            return
        }
        addMessage("Aqlli Ustoz", "Javob tayyorlanmoqda...")
        thread {
            try {
                val connection = (URL(aiEndpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                connection.outputStream.use { it.write(JSONObject().put("message", text).toString().toByteArray(Charsets.UTF_8)) }
                val body = (if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream)
                    .bufferedReader().use { it.readText() }
                val reply = JSONObject(body).optString("reply", "Server javobida reply topilmadi.")
                addMessage("Aqlli Ustoz", reply)
            } catch (e: Exception) {
                addMessage("Aqlli Ustoz", "Onlayn xizmatga ulanib bo‘lmadi. Internet yoki server manzilini tekshiring.")
            }
        }
    }

    private fun offlineAnswer(text: String): String {
        val lower = text.lowercase(Locale("uz"))
        val lesson = offlineLessons.entries.firstOrNull { lower.contains(it.key) }?.value
        if (lesson != null) return lesson
        val math = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([+*/-])\\s*(-?\\d+(?:\\.\\d+)?)").find(text)
        if (math != null) {
            val a = math.groupValues[1].toDouble()
            val b = math.groupValues[3].toDouble()
            val result = when (math.groupValues[2]) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b != 0.0) a / b else return "Nolga bo‘lish mumkin emas."
                else -> return "Misolni tushunmadim."
            }
            return "Hisoblaymiz: $a ${math.groupValues[2]} $b = $result"
        }
        return "Bu savol bo‘yicha hozircha internetdagi AI xizmatiga ulanish kerak. Mavzuni tanlang: matematika, ingliz tili, tarix yoki fizika."
    }

    private fun listen() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Savolingizni ayting")
            }
            startActivityForResult(intent, 100)
        } catch (_: Exception) {
            addMessage("Aqlli Ustoz", "Ovozli kiritish qurilmangizda mavjud emas.")
        }
    }

    @Deprecated("Deprecated by Android, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) { question.setText(spoken); ask(spoken) }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts.language = Locale("uz")
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
