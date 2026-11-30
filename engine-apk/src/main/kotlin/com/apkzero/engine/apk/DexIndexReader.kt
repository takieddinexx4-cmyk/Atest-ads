package com.apkzero.engine.apk

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Adler32

/**
 * Lightweight streaming DEX header validator & descriptor indexer.
 * Enforces DEX magic, Adler32 checksum, SHA-1 signature, and 64K method/field limits.
 */
class DexIndexReader {

    data class DexHeaderInfo(
        val magic: String,
        val fileSize: Int,
        val checksumValid: Boolean,
        val sha1Valid: Boolean,
        val methodIdsCount: Int,
        val fieldIdsCount: Int,
        val classDefsCount: Int,
        val within64KLimit: Boolean
    )

    fun inspectHeader(dexBytes: ByteArray): DexHeaderInfo {
        require(dexBytes.size >= 112) { "DEX file smaller than 112-byte header" }
        val buf = ByteBuffer.wrap(dexBytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = String(dexBytes, 0, 8, Charsets.US_ASCII)
        require(magic.startsWith("dex\n")) { "Invalid DEX magic: $magic" }

        val storedChecksum = buf.getInt(8).toLong() and 0xFFFFFFFFL
        val adler = Adler32()
        adler.update(dexBytes, 12, dexBytes.size - 12)
        val checksumValid = (adler.value == storedChecksum)

        val storedSha1 = dexBytes.copyOfRange(12, 32)
        val computedSha1 = MessageDigest.getInstance("SHA-1").apply {
            update(dexBytes, 32, dexBytes.size - 32)
        }.digest()
        val sha1Valid = storedSha1.contentEquals(computedSha1)

        val fileSize = buf.getInt(32)
        val fieldIdsCount = buf.getInt(80)
        val methodIdsCount = buf.getInt(88)
        val classDefsCount = buf.getInt(96)

        return DexHeaderInfo(
            magic = magic.trim(),
            fileSize = fileSize,
            checksumValid = checksumValid,
            sha1Valid = sha1Valid,
            methodIdsCount = methodIdsCount,
            fieldIdsCount = fieldIdsCount,
            classDefsCount = classDefsCount,
            within64KLimit = (methodIdsCount <= 65_535 && fieldIdsCount <= 65_535)
        )
    }

    fun recomputeChecksums(dexBytes: ByteArray): ByteArray {
        require(dexBytes.size >= 112) { "DEX truncated" }
        val out = dexBytes.copyOf()
        val sha1 = MessageDigest.getInstance("SHA-1").apply {
            update(out, 32, out.size - 32)
        }.digest()
        System.arraycopy(sha1, 0, out, 12, 20)

        val adler = Adler32()
        adler.update(out, 12, out.size - 12)
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).putInt(8, adler.value.toInt())
        return out
    }
}
