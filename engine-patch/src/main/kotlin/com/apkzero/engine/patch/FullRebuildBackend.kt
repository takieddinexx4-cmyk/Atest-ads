package com.apkzero.engine.patch

import com.apkzero.core.model.*
import java.io.File

/**
 * Engine B: Optional Full Rebuild Backend (aapt2 from nativeLibraryDir).
 * Explicitly reports unavailable unless libaapt2.so is bundled and passes Phase 0 verification.
 */
class FullRebuildBackend(private val nativeLibraryDir: File?) : PurifyEngine {

    override val engineType: EngineType = EngineType.FULL_REBUILD

    private val aapt2Binary: File?
        get() = nativeLibraryDir?.let { File(it, "libaapt2.so") }?.takeIf { it.exists() && it.canExecute() }

    override fun isAvailable(): Boolean = aapt2Binary != null

    override fun unavailabilityReason(): String? =
        if (isAvailable()) null
        else "Unavailable on this device: libaapt2.so is not bundled or has not passed Phase 0 execution & 16 KB page-size verification."

    override suspend fun execute(
        jobId: String,
        sourceApk: File,
        workDir: File,
        plan: PatchPlan,
        onProgress: (ProgressEvent) -> Unit,
        isCancelled: () -> Boolean
    ): PurifyResult {
        return PurifyResult(
            jobId = jobId,
            status = ResultStatus.FAILED,
            engineType = engineType,
            outputApkPath = null,
            appliedOperations = emptyList(),
            skippedOperations = emptyMap(),
            warnings = emptyList(),
            validationReport = null,
            signingInfo = null,
            errorMessage = unavailabilityReason()
        )
    }
}
