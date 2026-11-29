package com.nirune.potreta.stamp

import android.content.Context
import android.net.Uri
import java.io.IOException
import java.security.MessageDigest

/**
 * 14 character code derived from the SHA-256 digest of the original file bytes.
 * Alphabet omits I and O so the code stays readable.
 */
object PhotoCode {

    const val ALPHABET = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LENGTH = 14
    private const val BUFFER = 64 * 1024

    fun fromDigest(digest: ByteArray, length: Int = LENGTH): String {
        require(digest.size >= length)
        val builder = StringBuilder(length)
        for (index in 0 until length) {
            val value = digest[index].toInt() and 0xFF
            builder.append(ALPHABET[value % ALPHABET.length])
        }
        return builder.toString()
    }

    fun of(context: Context, uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        } ?: throw IOException("Tidak bisa membaca file foto")
        return fromDigest(digest.digest())
    }

    fun ofBytes(bytes: ByteArray): String =
        fromDigest(MessageDigest.getInstance("SHA-256").digest(bytes))
}