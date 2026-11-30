package com.apkzero.core.model

import kotlinx.serialization.Serializable
import java.io.File

@Serializable
enum class SdkTier {
    AD_NETWORK,
    MEDIATION,
    AD_SHARED_LIB,
    NOT_ADS
}

@Serializable
enum class ConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW
}

@Serializable
enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH
}

@Serializable
enum class PurifyMode {
    SAFE,
    ADVANCED
}

@Serializable
enum class EngineType {
    DIRECT_PATCH,
    FULL_REBUILD
}

@Serializable
enum class ResultStatus {
    SUCCESS,
    SUCCESS_WITH_WARNINGS,
    FAILED,
    CANCELLED
}

@Serializable
enum class EvidenceType(val weight: Int) {
    MANIFEST_COMPONENT(40),
    DEX_CLASS_PREFIX(30),
    INIT_CALL_REFERENCE(15),
    NATIVE_LIBRARY(15),
    DOMAIN_IN_SDK_CLASS(10),
    ASSET_OR_RESOURCE(10)
}

@Serializable
data class EvidenceItem(
    val type: EvidenceType,
    val location: String,
    val matchedPattern: String,
    val detail: String = ""
)

@Serializable
data class AdFinding(
    val sdkId: String,
    val networkName: String,
    val tier: SdkTier,
    val score: Int,
    val confidence: ConfidenceLevel,
    val riskLevel: RiskLevel,
    val primaryLocation: String,
    val evidence: List<EvidenceItem>,
    val suggestedAction: String,
    val firedPatterns: List<String>,
    val reducedConfidenceObfuscated: Boolean = false
)

@Serializable
enum class OperationType {
    DISABLE_MANIFEST_COMPONENT,
    DELETE_UNREFERENCED_ASSET,
    DELETE_UNREFERENCED_RESOURCE,
    STUB_DEX_ENTRY_METHOD,
    DELETE_UNREFERENCED_CLASS,
    DELETE_UNREFERENCED_NATIVE_LIB,
    REMOVE_MANIFEST_METADATA
}

@Serializable
data class PatchOperation(
    val id: String,
    val sdkId: String,
    val type: OperationType,
    val target: String,
    val riskLevel: RiskLevel,
    val rationale: String,
    val expectedEffect: String,
    val dependsOnOperationIds: List<String> = emptyList(),
    val approved: Boolean = true
)

@Serializable
data class PatchPlan(
    val apkPackageName: String,
    val mode: PurifyMode,
    val dryRun: Boolean,
    val operations: List<PatchOperation>,
    val skippedReasons: Map<String, String> = emptyMap()
)

@Serializable
data class ApkComponent(
    val name: String,
    val type: String, // activity, service, receiver, provider
    val enabled: Boolean = true
)

@Serializable
data class SplitInfo(
    val isSplitArchive: Boolean,
    val isSplitRequired: Boolean,
    val archiveFormat: String, // APK, APKS, XAPK, APKM
    val splitEntries: List<String> = emptyList()
)

@Serializable
data class ApkMetadata(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSizeBytes: Long,
    val dexFileCount: Int,
    val isObfuscatedLikely: Boolean,
    val components: List<ApkComponent>,
    val permissions: List<String>,
    val metaDataNames: List<String>,
    val nativeLibs: List<String>,
    val assetPaths: List<String>,
    val resourcePaths: List<String>,
    val splitInfo: SplitInfo
)

@Serializable
data class ValidationGateResult(
    val gateNumber: Int,
    val gateName: String,
    val passed: Boolean,
    val detail: String
)

@Serializable
data class DifferentialSummary(
    val componentsDisabled: List<String>,
    val permissionsChanged: List<String>,
    val filesRemoved: List<String>,
    val filesModified: List<String>,
    val originalSizeBytes: Long,
    val rebuiltSizeBytes: Long
)

@Serializable
data class ValidationReport(
    val allPassed: Boolean,
    val gates: List<ValidationGateResult>,
    val diff: DifferentialSummary? = null
)

@Serializable
enum class ProcessingStage(val weight: Float) {
    PREFLIGHT_COPY(0.05f),
    ANALYZE_APK(0.15f),
    DETECT_SDKS(0.15f),
    BUILD_PLAN(0.10f),
    APPLY_PATCHES(0.25f),
    ALIGN_AND_SIGN(0.15f),
    VALIDATE_GATES(0.15f)
}

data class ProgressEvent(
    val stage: ProcessingStage,
    val processedUnits: Long,
    val totalUnits: Long,
    val overallFraction: Float,
    val message: String
)

@Serializable
data class SigningInfo(
    val apkSha256: String,
    val certSha256: String,
    val schemeVersions: List<String>
)

@Serializable
data class PurifyResult(
    val jobId: String,
    val status: ResultStatus,
    val engineType: EngineType,
    val outputApkPath: String?,
    val appliedOperations: List<String>,
    val skippedOperations: Map<String, String>,
    val warnings: List<String>,
    val validationReport: ValidationReport?,
    val signingInfo: SigningInfo?,
    val errorMessage: String? = null
)

interface PurifyEngine {
    val engineType: EngineType
    fun isAvailable(): Boolean
    fun unavailabilityReason(): String?
    suspend fun execute(
        jobId: String,
        sourceApk: File,
        workDir: File,
        plan: PatchPlan,
        onProgress: (ProgressEvent) -> Unit,
        isCancelled: () -> Boolean
    ): PurifyResult
}
