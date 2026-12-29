package com.ziaee.zabankhan.dict

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.*
import okhttp3.*
import okio.Buffer
import okio.ByteString
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Online dictionary voice, with immediate device speech offline and fallback on service failure. */
internal class DictionarySpeech(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val http = OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS).build()
    private var job: Job? = null
    private var player: MediaPlayer? = null
    private val audioFile = File(context.cacheDir, "dictionary-speech.mp3")
    private var deviceReady = false
    private var pending: Pair<String, LanguageSpec>? = null
    private var device: TextToSpeech? = null

    init {
        device = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                deviceReady = true
                pending?.let { (text, lang) -> speakOnDevice(text, lang) }
            }
        }
    }

    fun speak(written: String, lang: LanguageSpec) {
        // Voices read plain Russian; the stress marks of the examples are only for the eye.
        val text = if (lang.code == Languages.RUSSIAN.code) written.replace("\u0301", "") else written
        val previous = job
        stop()
        if (text.isBlank()) return
        job = scope.launch {
            previous?.join()
            val network = context.getSystemService(ConnectivityManager::class.java)
            val online = network.getNetworkCapabilities(network.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            if (!online) { speakOnDevice(text, lang); return@launch }
            try {
                // shortcut: Edge handles up to 4000 characters; add chunking if longer speech is needed.
                require(text.length <= 4000)
                val audio = synthesize(text, lang)
                withContext(Dispatchers.IO) { audioFile.writeBytes(audio) }
                ensureActive()
                player = MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    setDataSource(audioFile.absolutePath)
                    setOnPreparedListener { it.start(); Log.d("DictionarySpeech", "Edge playback started") }
                    setOnCompletionListener { releasePlayer() }
                    setOnErrorListener { _, _, _ -> releasePlayer(); speakOnDevice(text, lang); true }
                    prepareAsync()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                releasePlayer()
                speakOnDevice(text, lang)
            }
        }
    }

    private fun speakOnDevice(text: String, lang: LanguageSpec) {
        if (!deviceReady) { pending = text to lang; return }
        pending = null
        Log.d("DictionarySpeech", "Device playback requested")
        device?.language = Locale.forLanguageTag(lang.ttsLocale)
        device?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "dictionary")
    }

    private suspend fun synthesize(text: String, lang: LanguageSpec): ByteArray = withTimeoutOrNull(8_000) {
        suspendCancellableCoroutine { continuation ->
            fun id() = UUID.randomUUID().toString().replace("-", "")
            val now = System.currentTimeMillis()
            val request = Request.Builder().url("${EdgeProtocol.ENDPOINT}?Ocp-Apim-Subscription-Key=${EdgeProtocol.TOKEN}" +
                "&ConnectionId=${id()}&Sec-MS-GEC=${EdgeProtocol.gec(now)}&Sec-MS-GEC-Version=${EdgeProtocol.VERSION}")
                .header("Pragma", "no-cache").header("Cache-Control", "no-cache")
                .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Cookie", "muid=${id().uppercase()};").build()
            val completed = AtomicBoolean(false)
            val audio = Buffer()
            fun fail(error: Throwable) {
                if (completed.compareAndSet(false, true)) continuation.resumeWithException(error)
            }
            val socket = http.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val timestamp = EdgeProtocol.timestamp(now)
                    webSocket.send(EdgeProtocol.config(timestamp))
                    webSocket.send(EdgeProtocol.ssmlFrame(id(), timestamp, text, lang))
                }
                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    try {
                        audio.write(EdgeProtocol.binaryAudio(bytes.toByteArray()))
                        check(audio.size <= 8_000_000) { "Speech response too large" }
                    } catch (error: Exception) { fail(error); webSocket.cancel() }
                }
                override fun onMessage(webSocket: WebSocket, text: String) {
                    val headers = EdgeProtocol.headers(text.substringBefore("\r\n\r\n"))
                    if (headers["path"] == "turn.end") {
                        if (audio.size == 0L) fail(IllegalStateException("Empty speech response"))
                        else if (completed.compareAndSet(false, true)) continuation.resume(audio.readByteArray())
                        webSocket.close(1000, null)
                    }
                }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = fail(t)
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) =
                    fail(IllegalStateException("Incomplete speech response"))
            })
            continuation.invokeOnCancellation { completed.set(true); socket.cancel() }
        }
    } ?: error("Online speech timed out")

    private fun releasePlayer() {
        player?.apply { setOnPreparedListener(null); setOnCompletionListener(null); setOnErrorListener(null); release() }
        player = null
        audioFile.delete()
    }

    fun stop() {
        job?.cancel()
        job = null
        pending = null
        device?.stop()
        releasePlayer()
    }

    fun close() {
        stop()
        scope.cancel()
        device?.shutdown()
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
    }
}
