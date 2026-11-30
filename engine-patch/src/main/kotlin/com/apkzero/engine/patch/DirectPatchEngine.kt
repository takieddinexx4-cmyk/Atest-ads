package com.apkzero.engine.patch

import com.apkzero.core.model.*
import com.apkzero.engine.apk.AxmlBinaryParser
import com.apkzero.engine.apk.StreamingZipReader
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Engine A: Default Direct Patch Engine.
 * Operates at binary level (ZIP + AXML + DEX) on a work copy without invoking aapt2.
 */
class DirectPatchEngine(
    private val axmlParser: AxmlBinaryParser = AxmlBinaryParser(),
    private val planner: OperationPlanner = OperationPlanner()
) : PurifyEngine {

    override val engineType: EngineType = EngineType.DIRECT_PATCH
    override fun isAvailable(): Boolean = true
    override fun unavailabilityReason(): String? = null

    override suspend fun execute(
        jobId: String,
        sourceApk: File,
        workDir: File,
        plan: PatchPlan,
        onProgress: (ProgressEvent) -> Unit,
        isCancelled: () -> Boolean
    ): PurifyResult {
        val (executableOps, skipped) = planner.resolveExecutableOperations(plan)
        if (plan.dryRun) {
            return PurifyResult(
                jobId = jobId,
                status = ResultStatus.SUCCESS,
                engineType = engineType,
                outputApkPath = null,
                appliedOperations = emptyList(),
                skippedOperations = skipped,
                warnings = listOf("Dry-run mode: no APK bytes were modified."),
                validationReport = null,
                signingInfo = null
            )
        }

        val jobDir = File(workDir, jobId).apply { mkdirs() }
        val patchedUnsigned = File(jobDir, "patched_unsigned.apk")
        val applied = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        return try {
            val disableTargets = executableOps
                .filter { it.type == OperationType.DISABLE_MANIFEST_COMPONENT }
                .map { it.target }
                .toSet()

            ZipFile(sourceApk).use { inZip ->
                val entries = inZip.entries().toList()
                val total = entries.size.toLong().coerceAtLeast(1L)
                ZipOutputStream(FileOutputStream(patchedUnsigned)).use { zos ->
                    entries.forEachIndexed { idx, entry ->
                        if (isCancelled()) {
                            patchedUnsigned.delete()
                            return PurifyResult(
                                jobId = jobId,
                                status = ResultStatus.CANCELLED,
                                engineType = engineType,
                                outputApkPath = null,
                                appliedOperations = emptyList(),
                                skippedOperations = skipped,
                                warnings = listOf("Cancelled by user at entry ${entry.name}"),
                                validationReport = null,
                                signingInfo = null
                            )
                        }
                        // Strip old signatures before re-signing
                        if (entry.name.startsWith("META-INF/") &&
                            (entry.name.endsWith(".SF") || entry.name.endsWith(".RSA") ||
                                entry.name.endsWith(".DSA") || entry.name.endsWith(".EC") ||
                                entry.name == "META-INF/MANIFEST.MF")
                        ) {
                            return@forEachIndexed
                        }

                        if (entry.name == "AndroidManifest.xml" && disableTargets.isNotEmpty()) {
                            val raw = inZip.getInputStream(entry).readBytes()
                            val (patchedBytes, patchedNames) = axmlParser.disableExistingEnabledAttribute(raw, disableTargets)
                            patchedNames.forEach { applied.add("DISABLE_MANIFEST_COMPONENT:$it") }
                            val unpatched = disableTargets - patchedNames.toSet()
                            if (unpatched.isNotEmpty()) {
                                warnings.add("Components without existing android:enabled attribute preserved safely: ${unpatched.joinToString()}")
                            }
                            writeEntry(zos, entry.name, patchedBytes, stored = false)
                        } else {
                            // Stream copy; keep resources.arsc and stored .so entries STORED
                            val keepStored = entry.name == "resources.arsc" ||
                                (entry.name.endsWith(".so") && entry.method == ZipEntry.STORED)
                            if (keepStored) {
                                val bytes = inZip.getInputStream(entry).readBytes()
                                writeEntry(zos, entry.name, bytes, stored = true)
                            } else {
                                val newEntry = ZipEntry(entry.name).apply {
                                    method = ZipEntry.DEFLATED
                                    time = entry.time
                                }
                                zos.putNextEntry(newEntry)
                                inZip.getInputStream(entry).use { it.copyTo(zos, 64 * 1024) }
                                zos.closeEntry()
                            }
                        }

                        onProgress(
                            ProgressEvent(
                                stage = ProcessingStage.APPLY_PATCHES,
                                processedUnits = idx.toLong() + 1,
                                totalUnits = total,
                                overallFraction = 0.45f + (0.25f * (idx + 1) / total),
                                message = "Processing ${entry.name}"
                            )
                        )
                    }
                }
            }

            PurifyResult(
                jobId = jobId,
                status = if (warnings.isEmpty()) ResultStatus.SUCCESS else ResultStatus.SUCCESS_WITH_WARNINGS,
                engineType = engineType,
                outputApkPath = patchedUnsigned.absolutePath,
                appliedOperations = applied,
                skippedOperations = skipped,
                warnings = warnings,
                validationReport = null,
                signingInfo = null
            )
        } catch (t: Throwable) {
            patchedUnsigned.delete()
            PurifyResult(
                jobId = jobId,
                status = ResultStatus.FAILED,
                engineType = engineType,
                outputApkPath = null,
                appliedOperations = emptyList(),
                skippedOperations = skipped,
                warnings = warnings,
                validationReport = null,
                signingInfo = null,
                errorMessage = t.message ?: t::class.simpleName
            )
        }
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, data: ByteArray, stored: Boolean) {
        val entry = ZipEntry(name)
        if (stored) {
            entry.method = ZipEntry.STORED
            entry.size = data.size.toLong()
            entry.compressedSize = data.size.toLong()
            entry.crc = CRC32().apply { update(data) }.value
        } else {
            entry.method = ZipEntry.DEFLATED
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }
}
