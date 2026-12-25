package com.example.newproject.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 端末内（`noBackupFilesDir` の下）のフォルダ1つに、名前ごとに1ファイルを**丸ごと置き換えて**持つ。
 *
 * 一時ファイルへ書いて端末へ落としてから置き換えるので、途中で落ちても残るのは前の中身か新しい中身で、書きかけにはならない。
 * SAF の書き込みではこの置き換えが成り立たないので、Vault へ書く前の控えに使う
 * （→ features/reflect_reading_trace.md 判断8）。
 */
internal class DeviceFolder(private val directory: File) {

    /** 書けなければ投げる。**控えられたと言えるときだけ戻る。** */
    @Synchronized
    fun write(name: String, bytes: ByteArray) {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("端末内の控えの置き場を作れませんでした。")
        val temporary = File(directory, name + TEMPORARY_SUFFIX)
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            Files.move(
                temporary.toPath(),
                File(directory, name).toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } finally {
            temporary.delete()
        }
    }

    /** 無い・読めないなら null。 */
    @Synchronized
    fun read(name: String): ByteArray? = read(File(directory, name))

    @Synchronized
    fun readAll(): List<ByteArray> = files().mapNotNull(::read)

    /** 消せたか、元から無いなら true。 */
    @Synchronized
    fun delete(name: String): Boolean = File(directory, name).let { !it.exists() || it.delete() }

    @Synchronized
    fun clear() {
        directory.listFiles().orEmpty().forEach { it.delete() }
    }

    private fun files(): List<File> =
        directory.listFiles().orEmpty().filter { it.isFile && !it.name.endsWith(TEMPORARY_SUFFIX) }

    private fun read(file: File): ByteArray? = try {
        file.takeIf { it.isFile }?.readBytes()
    } catch (_: IOException) {
        null
    }

    private companion object {
        const val TEMPORARY_SUFFIX = ".tmp"
    }
}
