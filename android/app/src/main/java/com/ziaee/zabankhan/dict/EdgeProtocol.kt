package com.ziaee.zabankhan.dict

import okio.ByteString.Companion.encodeUtf8
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Dictionary-sized subset of the reader's Edge speech protocol. */
internal object EdgeProtocol {
    const val TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    const val VERSION = "1-143.0.3650.75"
    const val ENDPOINT = "wss://api.msedgeservices.com/tts/cognitiveservices/websocket/v1"

    fun gec(nowMillis: Long): String {
        val seconds = nowMillis / 1000 + 11_644_473_600L
        val ticks = (seconds - seconds % 300) * 10_000_000L
        return "$ticks$TOKEN".encodeUtf8().sha256().hex().uppercase()
    }

    fun timestamp(nowMillis: Long): String = SimpleDateFormat(
        "EEE MMM dd yyyy HH:mm:ss 'GMT+0000 (Coordinated Universal Time)'", Locale.US,
    ).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(nowMillis))

    private fun escape(text: String): String = buildString {
        text.forEach { c -> append(when (c) {
            '&' -> "&amp;"; '<' -> "&lt;"; '>' -> "&gt;"; '\'' -> "&apos;"; '"' -> "&quot;"
            else -> if (c.code in 0..8 || c.code in 11..12 || c.code in 14..31) " " else c.toString()
        }) }
    }

    fun ssml(text: String, lang: LanguageSpec) =
        "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='${lang.ttsLocale}'>" +
        "<voice name='${lang.onlineVoice}'><prosody pitch='+0Hz' rate='+0%' volume='+0%'>" +
        escape(text) + "</prosody></voice></speak>"

    fun config(timestamp: String) = "X-Timestamp:$timestamp\r\nContent-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n" +
        """{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"false"},"outputFormat":"audio-24khz-48kbitrate-mono-mp3"}}}}""" + "\r\n"

    fun ssmlFrame(id: String, timestamp: String, text: String, lang: LanguageSpec) =
        "X-RequestId:$id\r\nContent-Type:application/ssml+xml\r\nX-Timestamp:${timestamp}Z\r\nPath:ssml\r\n\r\n${ssml(text, lang)}"

    fun headers(raw: String): Map<String, String> = raw.split("\r\n").mapNotNull {
        val colon = it.indexOf(':')
        if (colon <= 0) null else it.substring(0, colon).lowercase() to it.substring(colon + 1).trim()
    }.toMap()

    fun binaryAudio(bytes: ByteArray): ByteArray {
        require(bytes.size >= 2) { "Missing binary header length" }
        val length = ((bytes[0].toInt() and 255) shl 8) or (bytes[1].toInt() and 255)
        require(length <= bytes.size - 2) { "Truncated audio header" }
        val headers = headers(bytes.decodeToString(2, 2 + length))
        require(headers["path"] == "audio") { "Unexpected binary path" }
        val audio = bytes.copyOfRange(2 + length, bytes.size)
        val type = headers["content-type"]
        require(type == "audio/mpeg" || (type == null && audio.isEmpty())) { "Invalid audio content type" }
        require(audio.isNotEmpty() || type == null) { "Empty audio frame" }
        return audio
    }
}
