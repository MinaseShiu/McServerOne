package com.mcserverone.app

import java.io.File
import java.io.RandomAccessFile

/** Reads at most [maxBytes] from the end of [file], so huge command output cannot exhaust memory. */
internal fun readFileTail(file: File, maxBytes: Int = 65536): String {
    if (!file.isFile) return ""
    RandomAccessFile(file, "r").use { raf ->
        val length = raf.length()
        val start = maxOf(0L, length - maxBytes)
        val buffer = ByteArray((length - start).toInt())
        raf.seek(start)
        raf.readFully(buffer)
        val text = String(buffer, Charsets.UTF_8)
        return if (start > 0) "…（输出过长，仅显示末尾 ${maxBytes / 1024} KB）\n$text" else text
    }
}
