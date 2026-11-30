package com.apkzero.engine.sign

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Aligns STORED ZIP entries:
 * - resources.arsc -> 4-byte alignment
 * - uncompressed .so native libraries -> 16384-byte (16 KB) page-size alignment
 */
class ZipAligner {
    companion object {
        const val ALIGN_4 = 4
        const val ALIGN_16KB = 16_384
    }

    fun align(inputApk: File, outputApk: File) {
        ZipFile(inputApk).use { inZip ->
            val fos = FileOutputStream(outputApk)
            ZipOutputStream(fos).use { zos ->
                var offset = 0L
                val entries = inZip.entries()
                while (entries.hasMoreElements()) {
                    val src = entries.nextElement()
                    val data = inZip.getInputStream(src).readBytes()
                    val isStored = src.method == ZipEntry.STORED || src.name == "resources.arsc"
                    val alignment = when {
                        !isStored -> 1
                        src.name.endsWith(".so") -> ALIGN_16KB
                        else -> ALIGN_4
                    }
                    val dest = ZipEntry(src.name).apply {
                        time = src.time
                        if (isStored) {
                            method = ZipEntry.STORED
                            size = data.size.toLong()
                            compressedSize = data.size.toLong()
                            crc = CRC32().apply { update(data) }.value
                            val nameLen = src.name.toByteArray(Charsets.UTF_8).size
                            val dataOffset = offset + 30 + nameLen
                            val pad = ((alignment - (dataOffset % alignment)) % alignment).toInt()
                            if (pad > 0) {
                                extra = ByteArray(pad)
                            }
                        } else {
                            method = ZipEntry.DEFLATED
                        }
                    }
                    zos.putNextEntry(dest)
                    zos.write(data)
                    zos.closeEntry()
                    zos.flush()
                    offset = fos.channel.position()
                }
            }
        }
    }
}
