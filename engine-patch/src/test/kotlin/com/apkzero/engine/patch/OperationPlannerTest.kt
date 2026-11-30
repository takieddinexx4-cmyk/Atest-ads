package com.apkzero.engine.patch

import com.apkzero.core.model.*
import org.junit.Assert.*
import org.junit.Test

class OperationPlannerTest {

    @Test
    fun `shared libraries and NOT_ADS are never planned for patching`() {
        val planner = OperationPlanner()
        val meta = ApkMetadata(
            packageName = "com.example.test",
            versionCode = 1,
            versionName = "1.0",
            minSdk = 26,
            targetSdk = 35,
            fileSizeBytes = 1024,
            dexFileCount = 1,
            isObfuscatedLikely = false,
            components = emptyList(),
            permissions = emptyList(),
            metaDataNames = emptyList(),
            nativeLibs = emptyList(),
            assetPaths = emptyList(),
            resourcePaths = emptyList(),
            splitInfo = SplitInfo(false, false, "APK")
        )
        val findings = listOf(
            AdFinding("shared_webview", "Shared WebView", SdkTier.AD_SHARED_LIB, 80, ConfidenceLevel.HIGH, RiskLevel.HIGH, "x", emptyList(), "", emptyList()),
            AdFinding("firebase", "Firebase", SdkTier.NOT_ADS, 90, ConfidenceLevel.HIGH, RiskLevel.HIGH, "y", emptyList(), "", emptyList())
        )
        val plan = planner.buildPlan(meta, findings, PurifyMode.ADVANCED)
        assertTrue(plan.operations.isEmpty())
        assertTrue(plan.skippedReasons.containsKey("shared_webview"))
        assertTrue(plan.skippedReasons.containsKey("firebase"))
    }
}
