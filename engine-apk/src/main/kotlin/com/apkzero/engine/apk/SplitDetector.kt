package com.apkzero.engine.apk

import com.apkzero.core.model.SplitInfo
import java.io.File
import java.util.zip.ZipFile

class SplitDetector {
    fun detect(file: File, isSplitRequiredInManifest: Boolean): SplitInfo {
        val ext = file.extension.lowercase()
        if (ext in setOf("apks", "xapk", "apkm")) {
            val splits = mutableListOf<String>()
            ZipFile(file).use { zip ->
                val e = zip.entries()
                while (e.hasMoreElements()) {
                    val name = e.nextElement().name
                    if (name.endsWith(".apk")) splits.add(name)
                }
            }
            return SplitInfo(
                isSplitArchive = true,
                isSplitRequired = true,
                archiveFormat = ext.uppercase(),
                splitEntries = splits.sorted()
            )
        }
        val looksLikeSplitApk = file.name.startsWith("split_config.")
        return SplitInfo(
            isSplitArchive = looksLikeSplitApk,
            isSplitRequired = isSplitRequiredInManifest || looksLikeSplitApk,
            archiveFormat = "APK",
            splitEntries = if (looksLikeSplitApk) listOf(file.name) else emptyList()
        )
    }
}
