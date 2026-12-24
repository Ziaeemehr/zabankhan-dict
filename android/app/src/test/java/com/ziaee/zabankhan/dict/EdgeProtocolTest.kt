package com.ziaee.zabankhan.dict

import kotlin.test.*

class EdgeProtocolTest {
    @Test fun authenticationUsesTheReadersFiveMinuteWindow() {
        val expected = "B0EDD22C7C09868E2F24C10264A8A3EB877773A7B6040B68AFA4FBCBABEA0238"
        assertEquals(expected, EdgeProtocol.gec(1735689600000))
        assertEquals(expected, EdgeProtocol.gec(1735689899999))
        assertNotEquals(expected, EdgeProtocol.gec(1735689900000))
        assertEquals("Wed Jan 01 2025 00:00:00 GMT+0000 (Coordinated Universal Time)", EdgeProtocol.timestamp(1735689600000))
    }

    @Test fun speechEscapesDictionaryText() {
        val ssml = EdgeProtocol.ssml("L'eau & <air> \"oui\"\u000b", Languages.FRENCH)
        assertTrue(ssml.contains("L&apos;eau &amp; &lt;air&gt; &quot;oui&quot; "))
        assertTrue(ssml.contains("fr-FR-DeniseNeural"))
        val spanish = EdgeProtocol.ssml("¡Hola!", Languages.SPANISH)
        assertTrue(spanish.contains("xml:lang='es-ES'"))
        assertTrue(spanish.contains("name='es-ES-ElviraNeural'"))
    }

    @Test fun rejectsMalformedAudioFrames() {
        val headers = "Path:audio\r\nContent-Type:audio/mpeg\r\n".encodeToByteArray()
        val audio = byteArrayOf(1, 2, 3)
        val frame = byteArrayOf(0, headers.size.toByte()) + headers + audio
        assertContentEquals(audio, EdgeProtocol.binaryAudio(frame))
        assertFailsWith<IllegalArgumentException> { EdgeProtocol.binaryAudio(byteArrayOf(1)) }
        assertFailsWith<IllegalArgumentException> { EdgeProtocol.binaryAudio(byteArrayOf(0, 100)) }
        assertFailsWith<IllegalArgumentException> { EdgeProtocol.binaryAudio(byteArrayOf(0, 0, 1)) }
    }
}
