package com.alphalauncher.app

import android.content.Context
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Read-only ELF inspection. Never loads or executes imported code. */
class RuntimeElfInspector(private val context: Context) {
    private fun dependencies(file: File): List<String> {
        RandomAccessFile(file, "r").use { f ->
            fun read(offset: Long, size: Int): ByteBuffer {
                require(offset >= 0 && size >= 0 && offset <= f.length() - size)
                val bytes = ByteArray(size)
                f.seek(offset)
                f.readFully(bytes)
                return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            }
            val h = read(0, 64)
            require(h.get(0) == 0x7f.toByte() && h.get(1) == 69.toByte() &&
                h.get(2) == 76.toByte() && h.get(3) == 70.toByte() &&
                h.get(4) == 2.toByte() && h.get(5) == 1.toByte() &&
                h.getShort(18).toInt() == 183) { "Not a little-endian ARM64 ELF" }
            val phoff = h.getLong(32)
            val phsize = h.getShort(54).toInt() and 65535
            val phnum = h.getShort(56).toInt() and 65535
            require(phsize >= 56 && phnum in 1..4096)
            data class Segment(val offset: Long, val address: Long, val size: Long)
            val loads = mutableListOf<Segment>()
            var dynamic: Segment? = null
            for (i in 0 until phnum) {
                val p = read(phoff + i.toLong() * phsize, 56)
                val segment = Segment(p.getLong(8), p.getLong(16), p.getLong(32))
                when (p.getInt(0)) {
                    1 -> loads.add(segment)
                    2 -> dynamic = segment
                }
            }
            val d = dynamic ?: return emptyList()
            require(d.size in 0..1048576)
            var strAddress = -1L
            var strSize = 0L
            val needed = mutableListOf<Long>()
            var pos = 0L
            while (pos + 16 <= d.size) {
                val entry = read(d.offset + pos, 16)
                val tag = entry.getLong(0)
                val value = entry.getLong(8)
                if (tag == 0L) break
                when (tag) {
                    1L -> needed.add(value)
                    5L -> strAddress = value
                    10L -> strSize = value
                }
                pos += 16
            }
            if (needed.isEmpty()) return emptyList()
            require(strSize in 1..1048576)
            val segment = loads.firstOrNull { strAddress >= it.address && strAddress - it.address < it.size }
                ?: error("Missing string table")
            val delta = strAddress - segment.address
            require(strSize <= segment.size - delta)
            val strings = read(segment.offset + delta, strSize.toInt())
            return needed.map { index ->
                require(index in 0 until strSize)
                val start = index.toInt()
                var end = start
                while (end < strings.capacity() && strings.get(end) != 0.toByte()) end++
                require(end < strings.capacity())
                val bytes = ByteArray(end - start)
                for (i in bytes.indices) bytes[i] = strings.get(start + i)
                String(bytes, Charsets.UTF_8)
            }.distinct()
        }
    }

    fun report(): String {
        val root = File(context.filesDir, "runtimes")
        val dirs = root.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") } ?: emptyList()
        if (dirs.isEmpty()) return "No runtime imported. Import a compatible Android ARM64 Java runtime first."
        return dirs.sortedBy { it.name }.joinToString("\n\n") { dir ->
            buildString {
                append("Runtime: ${dir.name}\n")
                for (name in listOf("libjvm.so", "libjava.so", "libjli.so")) {
                    val file = File(dir, "lib/$name")
                    if (!file.isFile) { append("$name: missing\n"); continue }
                    try {
                        val deps = dependencies(file)
                        append("$name: ARM64 ELF; dependencies: ${deps.joinToString().ifEmpty { "none declared" }}\n")
                    } catch (e: Exception) {
                        append("$name: invalid or unreadable ELF (${e.message})\n")
                    }
                }
                append("Static inspection only. JVM startup has not been tested.")
            }
        }
    }
}
