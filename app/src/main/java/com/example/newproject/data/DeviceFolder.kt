package com.example.newproject.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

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
            syncDirectory()
        } finally {
            temporary.delete()
        }
    }

    /** 無ければ null。**在るのに読めなければ投げる** — 無いと読むと、呼び出し側が置き換えて前の控えを失う。 */
    @Synchronized
    fun read(name: String): ByteArray? = read(File(directory, name))

    /** 読めないものは飛ばす。**無いことの根拠にしない** — 1件を確かめるときは [read] を使う。 */
    @Synchronized
    fun readAll(): List<ByteArray> =
        directory.listFiles().orEmpty().filter { !it.name.endsWith(TEMPORARY_SUFFIX) }.mapNotNull { file ->
            try {
                read(file)
            } catch (_: IOException) {
                null
            }
        }

    /** 消せたか、元から無いなら true。 */
    @Synchronized
    fun delete(name: String): Boolean {
        val file = File(directory, name)
        if (!file.exists()) return true
        return file.delete().also { syncDirectory() }
    }

    @Synchronized
    fun clear() {
        directory.listFiles().orEmpty().forEach { it.delete() }
    }

    private fun read(file: File): ByteArray? = try {
        Files.readAllBytes(file.toPath())
    } catch (_: NoSuchFileException) {
        null
    }

    /**
     * 名前の付け替えと削除を端末へ落とす。落とさないと、直後に電源が切れたときに**消した控えが戻り**、
     * 終わった保存が取り消される。フォルダを落とせない端末では諦める（中身は落とし終えている）。
     */
    private fun syncDirectory() {
        try {
            FileChannel.open(directory.toPath(), StandardOpenOption.READ).use { it.force(true) }
        } catch (_: IOException) {
        }
    }

    private companion object {
        const val TEMPORARY_SUFFIX = ".tmp"
    }
}
