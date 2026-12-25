package com.nabdai.app.audio

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class GeminiLiveClient(
    private val apiKey: String,
    private val model: String = "gemini-4-live",
    private val voice: String = "Sulafat",
    private val profile: String = "أفلام Netflix",
    private val onText: (String) -> Unit,
    private val onPcm: (ByteArray) -> Unit,
    private val onState: (String) -> Unit
) {
    private val client = OkHttpClient.Builder().readTimeout(0, TimeUnit.MILLISECONDS).build()
    private var socket: WebSocket? = null
    private val ready = AtomicBoolean(false)

    private fun profileInstruction(): String {
        val style = when (profile) {
            "لهجة عراقية" -> "Use natural Iraqi Arabic dialect."
            "مشاهدة ليلية همس" -> "Use a calm, soft, quiet delivery while keeping speech clear."
            "مسلسلات طويلة" -> "Keep terminology and character names consistent across the session."
            "ترجمة صامتة" -> "Return accurate Arabic text; do not add commentary."
            else -> "Use clear, natural Modern Standard Arabic suitable for films."
        }
        return "You are a live audiovisual translator. Translate each spoken utterance into Arabic as soon as possible. Output only the Arabic translation, preserve meaning and tone, do not summarize. Speak in a warm feminine voice. $style"
    }

    fun connect() {
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                val setup = JSONObject().put("setup", JSONObject()
                    .put("model", "models/$model")
                    .put("generationConfig", JSONObject()
                        .put("responseModalities", org.json.JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig", JSONObject()
                            .put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))))
                    .put("systemInstruction", JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", profileInstruction()))))
                    .put("inputAudioTranscription", JSONObject())
                    .put("outputAudioTranscription", JSONObject()))
                webSocket.send(setup.toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    if (root.has("setupComplete")) { ready.set(true); onState("متصل بمحرك Gemini Live") }
                    val server = root.optJSONObject("serverContent") ?: return
                    server.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let(onText)
                    val parts = server.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
                    for (i in 0 until parts.length()) {
                        val data = parts.optJSONObject(i)?.optJSONObject("inlineData")?.optString("data")
                        if (!data.isNullOrBlank()) onPcm(Base64.decode(data, Base64.DEFAULT))
                        val transcript = parts.optJSONObject(i)?.optString("text")
                        if (!transcript.isNullOrBlank()) onText(transcript)
                    }
                } catch (_: Exception) { onState("تعذر قراءة استجابة Gemini") }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
                ready.set(false); onState("خطأ اتصال: ${t.message ?: "غير معروف"}")
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { ready.set(false); onState("انتهت جلسة Gemini") }
        })
    }

    fun sendPcm16k(pcm: ByteArray) {
        if (!ready.get()) return
        val encoded = Base64.encodeToString(pcm, Base64.NO_WRAP)
        val msg = JSONObject().put("realtimeInput", JSONObject().put("audio", JSONObject()
            .put("mimeType", "audio/pcm;rate=16000").put("data", encoded)))
        socket?.send(msg.toString())
    }

    fun close() { ready.set(false); socket?.close(1000, "user stopped"); socket = null; client.dispatcher.executorService.shutdown() }
}
