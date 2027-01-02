package com.smartfileorganizer.data.crypto

import android.content.Context
import android.media.MediaScannerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Result of a native AES-256-GCM encrypt or decrypt operation.
 */
data class FileCryptoResult(
    val isSuccess: Boolean,
    val outputPath: String? = null,
    val message: String
)

/**
 * Lightweight, zero-dependency file encryption/decryption engine using built-in Java crypto:
 * - Cipher: `AES/GCM/NoPadding` (128-bit authentication tag)
 * - KDF: `PBKDF2WithHmacSHA256` (120,000 iterations, 256-bit AES key)
 * - Header format: `[6-byte magic "SFOEN1"][1-byte version=1][16-byte salt][12-byte IV][ciphertext+tag]`
 */
object FileEncryptionManager {

    const val ENCRYPTED_EXTENSION = "sfoenc"
    private val MAGIC_HEADER = byteArrayOf('S'.code.toByte(), 'F'.code.toByte(), 'O'.code.toByte(), 'E'.code.toByte(), 'N'.code.toByte(), '1'.code.toByte())
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_LENGTH_BYTES = 16
    private const val IV_LENGTH_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val KEY_LENGTH_BITS = 256
    private const val PBKDF2_ITERATIONS = 120_000
    private const val STREAM_BUFFER_BYTES = 64 * 1024

    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"

    private val secureRandom = SecureRandom()

    fun isEncryptedFile(fileNameOrPath: String): Boolean {
        return fileNameOrPath.trim().endsWith(".$ENCRYPTED_EXTENSION", ignoreCase = true)
    }

    /**
     * Encrypts [inputPath] into `<filename>.<ext>.sfoenc` using AES-256-GCM.
     * Deletes the original file only after encryption and temp-file rename succeed cleanly.
     */
    suspend fun encryptFile(
        context: Context?,
        inputPath: String,
        password: CharArray,
        deleteOriginal: Boolean,
        onProgress: (Float) -> Unit = {}
    ): FileCryptoResult = withContext(Dispatchers.IO) {
        val sourceFile = File(inputPath)
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return@withContext FileCryptoResult(
                isSuccess = false,
                message = "Source file does not exist."
            )
        }
        if (password.isEmpty()) {
            return@withContext FileCryptoResult(
                isSuccess = false,
                message = "Password cannot be empty."
            )
        }
        if (isEncryptedFile(sourceFile.name)) {
            return@withContext FileCryptoResult(
                isSuccess = false,
                message = "\"${sourceFile.name}\" is already encrypted."
            )
        }

        val parentDir = sourceFile.parentFile
            ?: return@withContext FileCryptoResult(
                isSuccess = false,
                message = "Cannot determine output folder."
            )

        val targetFile = resolveUniqueFile(parentDir, "${sourceFile.name}.$ENCRYPTED_EXTENSION")
        val tempFile = File(parentDir, "${targetFile.name}.${System.nanoTime()}.tmp")

        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        var keyBytes: ByteArray? = null

        try {
            keyBytes = deriveKeyBytes(password, salt)
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

            val totalBytes = sourceFile.length().coerceAtLeast(1L)
            var processedBytes = 0L
            val readBuffer = ByteArray(STREAM_BUFFER_BYTES)

            BufferedInputStream(FileInputStream(sourceFile), STREAM_BUFFER_BYTES).use { input ->
                BufferedOutputStream(FileOutputStream(tempFile), STREAM_BUFFER_BYTES).use { output ->
                    output.write(MAGIC_HEADER)
                    output.write(byteArrayOf(FORMAT_VERSION))
                    output.write(salt)
                    output.write(iv)

                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val bytesRead = input.read(readBuffer)
                        if (bytesRead <= 0) break
                        val encryptedChunk = cipher.update(readBuffer, 0, bytesRead)
                        if (encryptedChunk != null && encryptedChunk.isNotEmpty()) {
                            output.write(encryptedChunk)
                        }
                        processedBytes += bytesRead
                        onProgress((processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.98f))
                    }
                    val finalChunk = cipher.doFinal()
                    if (finalChunk != null && finalChunk.isNotEmpty()) {
                        output.write(finalChunk)
                    }
                    output.flush()
                }
            }

            if (!tempFile.renameTo(targetFile)) {
                tempFile.delete()
                return@withContext FileCryptoResult(
                    isSuccess = false,
                    message = "Could not finalize encrypted file \"${targetFile.name}\"."
                )
            }

            onProgress(1f)

            val pathsToScan = mutableListOf(targetFile.absolutePath)
            var originalDeleted = false
            if (deleteOriginal) {
                originalDeleted = runCatching { sourceFile.delete() }.getOrDefault(false)
                if (originalDeleted) {
                    pathsToScan.add(sourceFile.absolutePath)
                }
            }
            notifyMediaScanner(context, pathsToScan)

            val msg = if (deleteOriginal && originalDeleted) {
                "Locked \"${sourceFile.name}\" & removed original."
            } else if (deleteOriginal && !originalDeleted) {
                "Locked \"${sourceFile.name}\" (could not delete original)."
            } else {
                "Locked as \"${targetFile.name}\"."
            }
            FileCryptoResult(
                isSuccess = true,
                outputPath = targetFile.absolutePath,
                message = msg
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            FileCryptoResult(
                isSuccess = false,
                message = "Encryption failed: ${e.message ?: "unknown error"}"
            )
        } finally {
            keyBytes?.let { Arrays.fill(it, 0.toByte()) }
            Arrays.fill(salt, 0.toByte())
            Arrays.fill(iv, 0.toByte())
        }
    }

    /**
     * Decrypts a `.sfoenc` file created by [encryptFile] using AES-256-GCM authentication.
     * Deletes the temp file and returns a clear error message if the password is incorrect or corrupted.
     */
    suspend fun decryptFile(
        context: Context?,
        inputPath: String,
        password: CharArray,
        deleteEncryptedAfterSuccess: Boolean = false,
        onProgress: (Float) -> Unit = {}
    ): FileCryptoResult = withContext(Dispatchers.IO) {
        val sourceFile = File(inputPath)
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return@withContext FileCryptoResult(
                isSuccess = false,
                message = "Encrypted file not found."
            )
        }
        if (password.isEmpty()) {
            return@withContext FileCryptoResult(
                isSuccess = false,
                message = "Please enter the password."
            )
        }
        val parentDir = sourceFile.parentFile
            ?: return@withContext FileCryptoResult(
                isSuccess = false,
                message = "Cannot determine destination folder."
            )

        val restoredBaseName = if (isEncryptedFile(sourceFile.name)) {
            sourceFile.name.dropLast(ENCRYPTED_EXTENSION.length + 1).ifBlank { "unlocked_file" }
        } else {
            "${sourceFile.name}.unlocked"
        }
        val targetFile = resolveUniqueFile(parentDir, restoredBaseName)
        val tempFile = File(parentDir, "${targetFile.name}.${System.nanoTime()}.tmp")

        val headerMagic = ByteArray(MAGIC_HEADER.size)
        val salt = ByteArray(SALT_LENGTH_BYTES)
        val iv = ByteArray(IV_LENGTH_BYTES)
        var keyBytes: ByteArray? = null

        try {
            val headerSize = MAGIC_HEADER.size + 1 + SALT_LENGTH_BYTES + IV_LENGTH_BYTES
            val totalPayloadBytes = (sourceFile.length() - headerSize).coerceAtLeast(1L)
            var processedBytes = 0L
            val readBuffer = ByteArray(STREAM_BUFFER_BYTES)

            BufferedInputStream(FileInputStream(sourceFile), STREAM_BUFFER_BYTES).use { input ->
                if (!readFully(input, headerMagic) || !headerMagic.contentEquals(MAGIC_HEADER)) {
                    return@withContext FileCryptoResult(
                        isSuccess = false,
                        message = "Not a valid encrypted (.sfoenc) file."
                    )
                }
                val version = input.read()
                if (version != FORMAT_VERSION.toInt()) {
                    return@withContext FileCryptoResult(
                        isSuccess = false,
                        message = "Unsupported encrypted file format version."
                    )
                }
                if (!readFully(input, salt) || !readFully(input, iv)) {
                    return@withContext FileCryptoResult(
                        isSuccess = false,
                        message = "Encrypted file header is corrupted or incomplete."
                    )
                }

                keyBytes = deriveKeyBytes(password, salt)
                val secretKey = SecretKeySpec(keyBytes, "AES")
                val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

                BufferedOutputStream(FileOutputStream(tempFile), STREAM_BUFFER_BYTES).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val bytesRead = input.read(readBuffer)
                        if (bytesRead <= 0) break
                        val decryptedChunk = cipher.update(readBuffer, 0, bytesRead)
                        if (decryptedChunk != null && decryptedChunk.isNotEmpty()) {
                            output.write(decryptedChunk)
                        }
                        processedBytes += bytesRead
                        onProgress((processedBytes.toFloat() / totalPayloadBytes.toFloat()).coerceIn(0f, 0.98f))
                    }
                    // Verifies GCM authentication tag — throws AEADBadTagException on wrong password or tampering.
                    val finalChunk = cipher.doFinal()
                    if (finalChunk != null && finalChunk.isNotEmpty()) {
                        output.write(finalChunk)
                    }
                    output.flush()
                }
            }

            if (!tempFile.renameTo(targetFile)) {
                tempFile.delete()
                return@withContext FileCryptoResult(
                    isSuccess = false,
                    message = "Could not restore unlocked file \"${targetFile.name}\"."
                )
            }

            onProgress(1f)
            val pathsToScan = mutableListOf(targetFile.absolutePath)
            if (deleteEncryptedAfterSuccess) {
                if (runCatching { sourceFile.delete() }.getOrDefault(false)) {
                    pathsToScan.add(sourceFile.absolutePath)
                }
            }
            notifyMediaScanner(context, pathsToScan)

            FileCryptoResult(
                isSuccess = true,
                outputPath = targetFile.absolutePath,
                message = "Unlocked \"${targetFile.name}\"."
            )
        } catch (e: AEADBadTagException) {
            tempFile.delete()
            FileCryptoResult(
                isSuccess = false,
                message = "Wrong password or encrypted file is corrupted."
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            FileCryptoResult(
                isSuccess = false,
                message = "Could not decrypt file: ${e.message ?: "unknown error"}"
            )
        } finally {
            keyBytes?.let { Arrays.fill(it, 0.toByte()) }
            Arrays.fill(salt, 0.toByte())
            Arrays.fill(iv, 0.toByte())
        }
    }

    private fun deriveKeyBytes(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun readFully(input: BufferedInputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) return false
            offset += read
        }
        return true
    }

    private fun resolveUniqueFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val dotIndex = desiredName.lastIndexOf('.')
        val base = if (dotIndex > 0) desiredName.substring(0, dotIndex) else desiredName
        val ext = if (dotIndex > 0) desiredName.substring(dotIndex) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($counter)$ext")
            counter++
        }
        return candidate
    }

    private fun notifyMediaScanner(context: Context?, paths: List<String>) {
        if (context == null || paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }
    }
}
