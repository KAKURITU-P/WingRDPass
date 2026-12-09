package com.kakuritu.wingrdpass

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class StreamRelayTest {
    @Test
    fun copyForwardsEveryByteAndFlushesAtEof() {
        val inputBytes = ByteArray(32_768) { index -> (index % 251).toByte() }
        val input = ByteArrayInputStream(inputBytes)
        val output = ByteArrayOutputStream()

        StreamRelay.copy(input, output)

        assertArrayEquals(inputBytes, output.toByteArray())
    }

    @Test
    fun copyHandlesEmptyInput() {
        val output = ByteArrayOutputStream()

        StreamRelay.copy(ByteArrayInputStream(ByteArray(0)), output)

        assertArrayEquals(ByteArray(0), output.toByteArray())
    }
}
