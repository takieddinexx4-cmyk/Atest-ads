package com.apkzero.engine.apk

import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Hostile-input-hardened streaming ZIP reader.
 * Enforces path traversal checks, duplicate entry detection, and zip-bomb ratio limits
 * without loading entire APKs into RAM.
 */
class StreamingZipReader(
    private val maxEntries: Int = 65_535,
    private val maxUncompressedBytes: Long = 2L * 1024 * 1024 * 1024, // 2 GiB cap
    private val maxCompressionRatio: Double = 100.0
) {
    data class ZipAuditSummary(
        val entryCount: Int,
        val totalUncompressedBytes: Long,
        val entryNames: List<String>,
        val hasResourcesArscStored: Boolean,
        val nativeLibs: List<String>,
        val dexEntries: List<String>,
        val assetPaths: List<String>,
        val resourcePaths: List<String>
    )

    fun auditAndIndex(apkFile: File, isCancelled: () -> Boolean = { false }): ZipAuditSummary {
        require(apkFile.exists() && apkFile.isFile) { "APK file does not exist: ${apkFile.name}" }
        val seenNames = HashSet<String>()
        val nativeLibs = mutableListOf<String>()
        val dexEntries = mutableListOf<String>()
        val assetPaths = mutableListOf<String>()
        val resourcePaths = mutableListOf<String>()
        var totalUncompressed = 0L
        var resourcesArscStored = false

        ZipFile(apkFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                if (isCancelled()) throw InterruptedException("Cancelled during ZIP audit")
                val entry = entries.nextElement()
                validateEntrySafety(entry, seenNames)

                if (entry.size > 0) {
                    totalUncompressed += entry.size
                    if (totalUncompressed > maxUncompressedBytes) {
                        throw SecurityException("ZIP bomb protection triggered: uncompressed size exceeds limit")
                    }
                    if (entry.compressedSize > 0) {
                        val ratio = entry.size.toDouble() / entry.compressedSize.toDouble()
                        if (ratio > maxCompressionRatio && entry.size > 10 * 1024 * 1024) {
                            throw SecurityException("Suspicious compression ratio (${"%.1f".format(ratio)}x) on ${entry.name}")
                        }
                    }
                }

                val name = entry.name
                when {
                    name == "resources.arsc" -> resourcesArscStored = (entry.method == ZipEntry.STORED)
                    name.startsWith("lib/") && name.endsWith(".so") -> nativeLibs.add(name)
                    name.matches(Regex("^classes\d*\.dex$")) -> dexEntries.add(name)
                    name.startsWith("assets/") && !entry.isDirectory -> assetPaths.add(name)
                    name.startsWith("res/") && !entry.isDirectory -> resourcePaths.add(name)
                }
            }
        }

        return ZipAuditSummary(
            entryCount = seenNames.size,
            totalUncompressedBytes = totalUncompressed,
            entryNames = seenNames.toList(),
            hasResourcesArscStored = resourcesArscStored,
            nativeLibs = nativeLibs,
            dexEntries = dexEntries.sorted(),
            assetPaths = assetPaths,
            resourcePaths = resourcePaths
        )
    }

    fun <T> streamEntry(apkFile: File, entryName: String, block: (InputStream) -> T): T {
        ZipFile(apkFile).use { zip ->
            val entry = zip.getEntry(entryName)
                ?: throw IllegalArgumentException("Entry not found: $entryName")
            validateEntryPathOnly(entry.name)
            zip.getInputStream(entry).use(block)
        }
    }

    private fun validateEntrySafety(entry: ZipEntry, seenNames: MutableSet<String>) {
        if (seenNames.size >= maxEntries) {
            throw SecurityException("ZIP entry count exceeds limit ($maxEntries)")
        }
        validateEntryPathOnly(entry.name)
        if (!seenNames.add(entry.name)) {
            throw SecurityException("Duplicate ZIP entry detected: ${entry.name}")
        }
    }

    private fun validateEntryPathOnly(name: String) {
        if (name.startsWith("/") || name.startsWith("\\") || name.contains("../") || name.contains("..\\") || name == "..") {
            throw SecurityException("Path traversal entry rejected: $name")
        }
    }
}
