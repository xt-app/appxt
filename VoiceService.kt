package com.example.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.net.URLEncoder

class VoiceService : Service() {

    // தமிழ் பெயர் to contacts-ல் உள்ள பெயர். தேவையானதைச் சேர்க்கலாம்.
    private val aliases = mapOf(
        "பாஸ்" to "Boss",
        "ரஞ்சித்" to "Ranjith"
    )

    // தமிழில் சொல்லும் ஆப் பெயர் to English. தேவையானதைச் சேர்க்கலாம்.
    private val appWords = listOf(
        "கூகுள் ஃபோன்" to "phone",
        "கூகுள் போன்" to "phone",
        "google phone" to "phone",
        "வாட்ஸ்அப்" to "whatsapp",
        "வாட்ஸ் அப்" to "whatsapp",
        "வாட்சப்" to "whatsapp",
        "வாட்ஸ்ஆப்" to "whatsapp",
        "கூகுள்" to "google",
        "கூகிள்" to "google",
        "யூடியூப்" to "youtube",
        "குரோம்" to "chrome",
        "கேமரா" to "camera",
        "கேலரி" to "gallery",
        "செட்டிங்ஸ்" to "settings",
        "ஃபோன்" to "phone",
        "போன்" to "phone",
        "மெசேஜ்" to "messages",
        "மேப்ஸ்" to "maps",
        "டெலிகிராம்" to "telegram",
        "இன்ஸ்டாகிராம்" to "instagram",
        "பேஸ்புக்" to "facebook",
        "கால்குலேட்டர்" to "calculator"
    )

    private var sr: SpeechRecognizer? = null
    private val h = Handler(Looper.getMainLooper())
    private var tamil = true

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("v", "Voice", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "v")
            .setContentTitle("குரல் உதவியாளர் கேட்கிறது")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, n)
        }
        listen()
        return START_STICKY
    }

    private fun listen() {
        sr?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        sr = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t != null) {
                    try {
                        handle(t)
                    } catch (e: Exception) {
                    }
                }
                again(700)
            }
            override fun onError(e: Int) { again(1200) }
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(t: Int, p: Bundle?) {}
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (tamil) "ta-IN" else "en-IN")
        r.startListening(i)
    }

    private fun again(delay: Long) {
        tamil = !tamil
        h.postDelayed({ listen() }, delay)
    }

    private fun norm(text: String): String {
        var s = text.lowercase()
        for ((k, v) in appWords) {
            s = s.replace(k, v)
        }
        return s
    }

    private fun handle(t: String) {
        val s = norm(t)
        val isYt = Regex("யூ ?டி?யூப்|யூட்யூப்|youtube|you tube").containsMatchIn(s)
        val isWa = s.contains("whatsapp")
        val isCall = Regex("\\bcall\\b|கால்|கூப்பிடு|அழை").containsMatchIn(s)
        val isSearch = Regex("\\bsearch\\b|சர்ச்|தேடு").containsMatchIn(s)
        val isOpen = Regex("\\b(open|go to|launch|start)\\b|ஓபன்|கோ டு|திற").containsMatchIn(s)

        if (isYt) {
            youtube(s)
        } else if (isWa && isCall) {
            if (!whatsappCall(s)) openApp(s)
        } else if (isCall) {
            val num = findNumber(s) ?: return
            startActivity(
                Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } else if (isSearch) {
            webSearch(s)
        } else if (isOpen) {
            openApp(s)
        }
    }

    private fun youtube(s: String) {
        val q = s
            .replace(Regex("(யூ ?டி?யூப்|யூட்யூப்|youtube|you tube)\\S*"), " ")
            .replace(Regex("\\b(go to|open|search|play|for|the|in|on)\\b|சர்ச்|தேடு|பண்ணு\\S*|போடு|ஓபன்|கோ டு|போய்"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (q.isEmpty()) {
            val li = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            if (li != null) {
                startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            }
        }
        val u = Uri.parse("https://www.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8"))
        val yt = Intent(Intent.ACTION_VIEW, u)
            .setPackage("com.google.android.youtube")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(yt)
        } catch (e: Exception) {
            startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun webSearch(s: String) {
        val q = s
            .replace(Regex("\\b(search|google|go to|open|for|the|in|on|please)\\b|சர்ச்|தேடு\\S*|பண்ணு\\S*|போடு|ஓபன்|கோ டு|போய்"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (q.isEmpty()) return
        val u = Uri.parse("https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8"))
        startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun openApp(s: String): Boolean {
        val pm = packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        var best: String? = null
        var bestLen = 0
        for (ri in pm.queryIntentActivities(main, 0)) {
            val label = ri.loadLabel(pm).toString().lowercase()
            if (label.length >= 3 && s.contains(label) && label.length > bestLen) {
                best = ri.activityInfo.packageName
                bestLen = label.length
            }
        }
        val pkg = best ?: return false
        val li = pm.getLaunchIntentForPackage(pkg) ?: return false
        startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private fun nameCandidates(s: String): List<String> {
        val names = LinkedHashSet<String>()
        for ((k, v) in aliases) {
            if (s.contains(k)) names.add(v)
        }
        val cleaned = s
            .replace(Regex("\\b(call|whatsapp|video|on|to|please|open)\\b|கால்|கூப்பிடு\\S*|அழை\\S*|பண்ணு\\S*|போடு"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        for (w in cleaned.split(" ")) {
            if (w.length > 2) names.add(w)
        }
        return names.toList()
    }

    private fun whatsappCall(s: String): Boolean {
        val mime = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call"
        for (n in nameCandidates(s)) {
            val c = contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID),
                ContactsContract.Data.MIMETYPE + "=? AND " + ContactsContract.Data.DISPLAY_NAME + " LIKE ?",
                arrayOf(mime, "%" + n + "%"),
                null
            )
            c?.use {
                if (it.moveToFirst()) {
                    val id = it.getLong(0)
                    val i = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(Uri.parse("content://com.android.contacts/data/" + id), mime)
                        .setPackage("com.whatsapp")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(i)
                    return true
                }
            }
        }
        return false
    }

    private fun findNumber(s: String): String? {
        val col = ContactsContract.CommonDataKinds.Phone.NUMBER
        for (n in nameCandidates(s)) {
            val c = contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(col),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                arrayOf("%" + n + "%"),
                null
            )
            c?.use {
                if (it.moveToFirst()) return it.getString(0)
            }
        }
        return null
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        sr?.destroy()
        super.onDestroy()
    }
}
