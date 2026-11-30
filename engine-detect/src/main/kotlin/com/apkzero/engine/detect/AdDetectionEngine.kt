package com.apkzero.engine.detect

import com.apkzero.core.model.*

/**
 * Evidence-weighted ad SDK detection engine implementing Section 6.2 & 6.3.
 */
class AdDetectionEngine(private val database: SignatureDatabase) {

    data class DetectionInput(
        val manifestComponents: List<String>,
        val dexClassDescriptors: List<String>,
        val invokedInitMethods: List<String>,
        val nativeLibs: List<String>,
        val sdkScopedDomains: Map<String, Set<String>>, // classDescriptor -> domains referenced inside that class
        val assetPaths: List<String>,
        val resourcePaths: List<String>,
        val isObfuscatedLikely: Boolean = false
    )

    fun analyze(input: DetectionInput): List<AdFinding> {
        val findings = mutableListOf<AdFinding>()
        val allowClasses = database.allowlist.classes.toSet()
        val allowDomains = database.allowlist.domains.toSet()

        for (sdk in database.sdks) {
            // NOT_ADS tier is explicitly recorded so it is NEVER flagged as ads
            if (sdk.tier == SdkTier.NOT_ADS) continue

            val evidence = mutableListOf<EvidenceItem>()
            val firedPatterns = mutableListOf<String>()

            // 1. Manifest component exact match (40)
            val matchedComponents = input.manifestComponents.filter { comp ->
                comp !in allowClasses && sdk.manifestComponents.any { pattern -> comp == pattern }
            }
            if (matchedComponents.isNotEmpty()) {
                matchedComponents.forEach { comp ->
                    evidence.add(EvidenceItem(EvidenceType.MANIFEST_COMPONENT, comp, comp, "Exact manifest component match"))
                    firedPatterns.add("manifest:$comp")
                }
            }

            // 2. DEX class prefix with >= 3 distinct classes (30; reduced to 15 if obfuscated)
            val matchedClasses = input.dexClassDescriptors.filter { desc ->
                allowClasses.none { desc.startsWith(it) } &&
                    sdk.classPrefixes.any { prefix -> desc.startsWith(prefix) }
            }.distinct()
            if (matchedClasses.size >= 3) {
                evidence.add(
                    EvidenceItem(
                        type = EvidenceType.DEX_CLASS_PREFIX,
                        location = matchedClasses.first(),
                        matchedPattern = sdk.classPrefixes.firstOrNull { p -> matchedClasses.any { it.startsWith(p) } } ?: "",
                        detail = "${matchedClasses.size} distinct classes matched"
                    )
                )
                firedPatterns.add("dex:${matchedClasses.size}_classes")
            }

            // 3. Init-call reference (15)
            val matchedInits = input.invokedInitMethods.filter { call ->
                sdk.initHints.any { hint -> call.contains(hint) }
            }
            if (matchedInits.isNotEmpty()) {
                evidence.add(
                    EvidenceItem(EvidenceType.INIT_CALL_REFERENCE, matchedInits.first(), matchedInits.first(), "SDK init call found")
                )
                firedPatterns.add("init:${matchedInits.first()}")
            }

            // 4. Native library name (15)
            val matchedLibs = input.nativeLibs.filter { libPath ->
                val fileName = libPath.substringAfterLast('/')
                sdk.nativeLibs.any { expected -> fileName == expected }
            }
            if (matchedLibs.isNotEmpty()) {
                evidence.add(
                    EvidenceItem(EvidenceType.NATIVE_LIBRARY, matchedLibs.first(), matchedLibs.first().substringAfterLast('/'))
                )
                firedPatterns.add("native:${matchedLibs.first().substringAfterLast('/')}")
            }

            // 5. Domain string inside SDK classes (10)
            val matchedDomains = mutableListOf<Pair<String, String>>()
            for ((cls, doms) in input.sdkScopedDomains) {
                val belongsToSdk = sdk.classPrefixes.any { cls.startsWith(it) }
                if (!belongsToSdk) continue
                for (dom in doms) {
                    if (dom in allowDomains) continue
                    if (sdk.domains.any { dom == it || dom.endsWith(".$it") }) {
                        matchedDomains.add(cls to dom)
                    }
                }
            }
            if (matchedDomains.isNotEmpty()) {
                val (cls, dom) = matchedDomains.first()
                evidence.add(EvidenceItem(EvidenceType.DOMAIN_IN_SDK_CLASS, cls, dom, "Domain referenced inside SDK class"))
                firedPatterns.add("domain:$dom")
            }

            // 6. Asset or resource match (10)
            val matchedAssets = input.assetPaths.filter { p -> sdk.assets.any { p.contains(it) } }
            val matchedRes = input.resourcePaths.filter { p ->
                val base = p.substringAfterLast('/')
                sdk.resourcePrefixes.any { base.startsWith(it) }
            }
            if (matchedAssets.isNotEmpty() || matchedRes.isNotEmpty()) {
                val loc = matchedAssets.firstOrNull() ?: matchedRes.first()
                evidence.add(EvidenceItem(EvidenceType.ASSET_OR_RESOURCE, loc, loc, "Asset/resource prefix match"))
                firedPatterns.add("res_asset:$loc")
            }

            if (evidence.isEmpty()) continue

            val distinctTypes = evidence.map { it.type }.distinct()
            var score = distinctTypes.sumOf { type ->
                if (input.isObfuscatedLikely && type == EvidenceType.DEX_CLASS_PREFIX) 15 else type.weight
            }.coerceAtMost(100)

            // Guard: a single keyword/asset or a single domain can never exceed LOW
            if (distinctTypes.size == 1 && distinctTypes.first() in setOf(EvidenceType.DOMAIN_IN_SDK_CLASS, EvidenceType.ASSET_OR_RESOURCE)) {
                score = score.coerceAtMost(39)
            }

            val hasStrongPrimary = EvidenceType.MANIFEST_COMPONENT in distinctTypes ||
                EvidenceType.DEX_CLASS_PREFIX in distinctTypes

            val confidence = when {
                score >= 70 && distinctTypes.size >= 2 && hasStrongPrimary -> ConfidenceLevel.HIGH
                score >= 40 -> ConfidenceLevel.MEDIUM
                else -> ConfidenceLevel.LOW
            }

            val risk = when (sdk.tier) {
                SdkTier.AD_NETWORK -> RiskLevel.LOW
                SdkTier.MEDIATION -> RiskLevel.MEDIUM
                SdkTier.AD_SHARED_LIB -> RiskLevel.HIGH
                SdkTier.NOT_ADS -> RiskLevel.HIGH
            }

            val suggestedAction = when {
                sdk.tier == SdkTier.AD_SHARED_LIB -> "Inspect manually (shared library — never auto-removed)"
                confidence == ConfidenceLevel.HIGH -> "Safe mode: disable ad manifest components; Advanced: stub init/load methods"
                confidence == ConfidenceLevel.MEDIUM -> "Review evidence before patching"
                else -> "Informational only (LOW confidence — never auto-patched)"
            }

            findings.add(
                AdFinding(
                    sdkId = sdk.id,
                    networkName = sdk.name,
                    tier = sdk.tier,
                    score = score,
                    confidence = confidence,
                    riskLevel = risk,
                    primaryLocation = evidence.first().location,
                    evidence = evidence,
                    suggestedAction = suggestedAction,
                    firedPatterns = firedPatterns.distinct(),
                    reducedConfidenceObfuscated = input.isObfuscatedLikely
                )
            )
        }

        return findings.sortedByDescending { it.score }
    }
}
