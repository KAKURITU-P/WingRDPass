package com.kakuritu.wingrdpass

import java.io.InputStream
import java.io.OutputStream

object StreamRelay {
    fun copy(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            if (count == 0) continue
            output.write(buffer, 0, count)
            output.flush()
        }
    }
}
