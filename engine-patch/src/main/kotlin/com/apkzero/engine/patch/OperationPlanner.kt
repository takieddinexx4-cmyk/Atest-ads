package com.apkzero.engine.patch

import com.apkzero.core.model.*

/**
 * Builds a transparent, dependency-aware PatchPlan before modifying any byte.
 */
class OperationPlanner {

    fun buildPlan(
        metadata: ApkMetadata,
        findings: List<AdFinding>,
        mode: PurifyMode,
        dryRun: Boolean = false
    ): PatchPlan {
        val operations = mutableListOf<PatchOperation>()
        val skipped = mutableMapOf<String, String>()

        for (finding in findings) {
            if (finding.tier == SdkTier.NOT_ADS || finding.tier == SdkTier.AD_SHARED_LIB) {
                skipped[finding.sdkId] = "Protected tier (${finding.tier}): never auto-patched"
                continue
            }
            if (finding.confidence == ConfidenceLevel.LOW) {
                skipped[finding.sdkId] = "LOW confidence (${finding.score}): informational only"
                continue
            }
            if (mode == PurifyMode.SAFE && finding.confidence != ConfidenceLevel.HIGH) {
                skipped[finding.sdkId] = "Safe mode requires HIGH confidence (found ${finding.confidence})"
                continue
            }

            // Level 1 (Safe default): disable confirmed ad-only manifest components
            finding.evidence.filter { it.type == EvidenceType.MANIFEST_COMPONENT }.forEach { ev ->
                operations.add(
                    PatchOperation(
                        id = "disable_comp_${finding.sdkId}_${ev.location.hashCode()}",
                        sdkId = finding.sdkId,
                        type = OperationType.DISABLE_MANIFEST_COMPONENT,
                        target = ev.location,
                        riskLevel = RiskLevel.LOW,
                        rationale = "Neutralize confirmed ${finding.networkName} component without deleting class",
                        expectedEffect = "Sets android:enabled=false in AndroidManifest.xml"
                    )
                )
            }

            // Level 2 (Advanced): stub entry-point init/load methods
            if (mode == PurifyMode.ADVANCED) {
                val initOpIds = mutableListOf<String>()
                finding.evidence.filter { it.type == EvidenceType.INIT_CALL_REFERENCE }.forEach { ev ->
                    val opId = "stub_init_${finding.sdkId}_${ev.location.hashCode()}"
                    initOpIds.add(opId)
                    operations.add(
                        PatchOperation(
                            id = opId,
                            sdkId = finding.sdkId,
                            type = OperationType.STUB_DEX_ENTRY_METHOD,
                            target = ev.location,
                            riskLevel = RiskLevel.MEDIUM,
                            rationale = "Replace ${finding.networkName} init/load entry point with verifier-safe stub",
                            expectedEffect = "Keeps class & method signature intact; returns void/false/0",
                            approved = true
                        )
                    )
                }

                // Example dependency rule: AdMob Application ID meta-data removal requires init stubbing
                if (finding.sdkId == "admob" && "com.google.android.gms.ads.APPLICATION_ID" in metadata.metaDataNames) {
                    if (initOpIds.isNotEmpty()) {
                        operations.add(
                            PatchOperation(
                                id = "remove_admob_appid_meta",
                                sdkId = "admob",
                                type = OperationType.REMOVE_MANIFEST_METADATA,
                                target = "com.google.android.gms.ads.APPLICATION_ID",
                                riskLevel = RiskLevel.MEDIUM,
                                rationale = "Remove AdMob Application ID meta-data only after init neutralization",
                                expectedEffect = "Prevents manifest-driven AdMob auto-init",
                                dependsOnOperationIds = initOpIds,
                                approved = false // explicit opt-in
                            )
                        )
                    } else {
                        skipped["admob_appid_meta"] = "Skipped: requires AdMob init neutralization dependency"
                    }
                }
            }
        }

        return PatchPlan(
            apkPackageName = metadata.packageName,
            mode = mode,
            dryRun = dryRun,
            operations = operations,
            skippedReasons = skipped
        )
    }

    /**
     * Resolves approved operations respecting dependency edges: if a dependency is
     * unapproved or failed, dependent operations are skipped with an explicit reason.
     */
    fun resolveExecutableOperations(plan: PatchPlan): Pair<List<PatchOperation>, Map<String, String>> {
        val approvedIds = plan.operations.filter { it.approved }.map { it.id }.toSet()
        val executable = mutableListOf<PatchOperation>()
        val skipped = plan.skippedReasons.toMutableMap()

        for (op in plan.operations) {
            if (!op.approved) {
                skipped[op.id] = "Not approved by user"
                continue
            }
            val missingDeps = op.dependsOnOperationIds.filter { it !in approvedIds }
            if (missingDeps.isNotEmpty()) {
                skipped[op.id] = "Dependency not satisfied: ${missingDeps.joinToString()}"
                continue
            }
            executable.add(op)
        }
        return executable to skipped
    }
}
