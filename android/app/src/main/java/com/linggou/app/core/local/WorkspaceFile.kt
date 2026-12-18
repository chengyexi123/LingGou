package com.linggou.app.core.local

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Caller serializes access. Never replace unreadable user data with sample data. */
internal class WorkspaceFile<T : Any>(
    private val file: File,
    private val decode: (String) -> T,
    private val encode: (T) -> String,
) {
    private val backup = File(file.path + ".bak")

    fun readOrCreate(seed: () -> T): T {
        if (!file.exists() && !backup.exists()) return seed().also { save(it) }
        if (file.exists()) {
            try {
                return decode(file.readText())
            } catch (_: IllegalArgumentException) {
                // Only malformed content should trigger recovery. Propagate I/O failures.
            }
        }
        check(backup.exists()) { "本地数据无法读取，已保留原文件" }
        val text = backup.readText()
        val recovered = decode(text)
        if (file.exists()) file.copyTo(File(file.path + ".damaged-" + System.currentTimeMillis()))
        replace(file, text)
        return recovered
    }

    fun save(value: T) {
        val text = encode(value)
        if (file.exists()) {
            val previous = file.readText()
            try {
                decode(previous)
                replace(backup, previous)
            } catch (_: IllegalArgumentException) {
                file.copyTo(File(file.path + ".damaged-" + System.currentTimeMillis()))
            }
        } else if (!backup.exists()) {
            replace(backup, text)
        }
        replace(file, text)
    }

    private fun replace(target: File, text: String) {
        val temp = File(target.path + ".tmp")
        temp.outputStream().use { it.write(text.toByteArray()); it.fd.sync() }
        Files.move(temp.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }
}
