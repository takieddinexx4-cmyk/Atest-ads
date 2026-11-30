package com.apkzero.engine.detect

import com.apkzero.core.model.ConfidenceLevel
import com.apkzero.core.model.SdkTier
import org.junit.Assert.*
import org.junit.Test

class AdDetectionEngineTest {

    private val testDb = SignatureDatabase(
        schemaVersion = 2,
        dbVersion = 1,
        sdks = listOf(
            SdkSignature(
                id = "applovin",
                name = "AppLovin",
                tier = SdkTier.AD_NETWORK,
                classPrefixes = listOf("Lcom/applovin/"),
                manifestComponents = listOf("com.applovin.adview.AppLovinFullscreenActivity"),
                domains = listOf("applovin.com"),
                initHints = listOf("Lcom/applovin/sdk/AppLovinSdk;->initializeSdk")
            ),
            SdkSignature(
                id = "firebase_analytics",
                name = "Firebase Analytics",
                tier = SdkTier.NOT_ADS,
                classPrefixes = listOf("Lcom/google/firebase/analytics/")
            ),
            SdkSignature(
                id = "crashlytics",
                name = "Firebase Crashlytics",
                tier = SdkTier.NOT_ADS,
                classPrefixes = listOf("Lcom/google/firebase/crashlytics/")
            ),
            SdkSignature(
                id = "facebook_login",
                name = "Facebook Login",
                tier = SdkTier.NOT_ADS,
                classPrefixes = listOf("Lcom/facebook/login/"),
                domains = listOf("graph.facebook.com")
            )
        ),
        allowlist = AllowlistConfig(
            classes = listOf("Lcom/google/android/gms/auth/", "Lcom/android/billingclient/", "Lokhttp3/", "Lretrofit2/", "Lcom/unity3d/player/"),
            domains = listOf("graph.facebook.com", "unity3d.com")
        )
    )

    @Test
    fun `negative corpus libraries must NEVER be reported as HIGH`() {
        val engine = AdDetectionEngine(testDb)
        val input = AdDetectionEngine.DetectionInput(
            manifestComponents = listOf(
                "com.google.android.gms.auth.api.signin.internal.SignInHubActivity",
                "com.facebook.FacebookActivity",
                "com.unity3d.player.UnityPlayerActivity"
            ),
            dexClassDescriptors = listOf(
                "Lcom/google/firebase/analytics/FirebaseAnalytics;",
                "Lcom/google/firebase/crashlytics/FirebaseCrashlytics;",
                "Lcom/google/android/gms/auth/api/signin/GoogleSignIn;",
                "Lcom/facebook/login/LoginManager;",
                "Lcom/android/billingclient/api/BillingClient;",
                "Lokhttp3/OkHttpClient;",
                "Lretrofit2/Retrofit;",
                "Lcom/unity3d/player/UnityPlayer;"
            ),
            invokedInitMethods = emptyList(),
            nativeLibs = listOf("lib/arm64-v8a/libunity.so"),
            sdkScopedDomains = mapOf("Lcom/facebook/login/LoginManager;" to setOf("graph.facebook.com")),
            assetPaths = emptyList(),
            resourcePaths = emptyList()
        )
        val findings = engine.analyze(input)
        assertTrue("Negative corpus must produce zero HIGH findings", findings.none { it.confidence == ConfidenceLevel.HIGH })
    }

    @Test
    fun `confirmed ad sdk with manifest and dex evidence scores HIGH`() {
        val engine = AdDetectionEngine(testDb)
        val input = AdDetectionEngine.DetectionInput(
            manifestComponents = listOf("com.applovin.adview.AppLovinFullscreenActivity"),
            dexClassDescriptors = listOf(
                "Lcom/applovin/sdk/AppLovinSdk;",
                "Lcom/applovin/adview/AppLovinAdView;",
                "Lcom/applovin/impl/sdk/CoreSdk;"
            ),
            invokedInitMethods = listOf("Lcom/applovin/sdk/AppLovinSdk;->initializeSdk"),
            nativeLibs = emptyList(),
            sdkScopedDomains = mapOf("Lcom/applovin/sdk/AppLovinSdk;" to setOf("applovin.com")),
            assetPaths = emptyList(),
            resourcePaths = emptyList()
        )
        val findings = engine.analyze(input)
        assertEquals(1, findings.size)
        assertEquals(ConfidenceLevel.HIGH, findings.first().confidence)
        assertTrue(findings.first().score >= 70)
    }

    @Test
    fun `single domain match never exceeds LOW`() {
        val engine = AdDetectionEngine(testDb)
        val input = AdDetectionEngine.DetectionInput(
            manifestComponents = emptyList(),
            dexClassDescriptors = listOf("Lcom/applovin/sdk/AppLovinSdk;"), // < 3 classes
            invokedInitMethods = emptyList(),
            nativeLibs = emptyList(),
            sdkScopedDomains = mapOf("Lcom/applovin/sdk/AppLovinSdk;" to setOf("applovin.com")),
            assetPaths = emptyList(),
            resourcePaths = emptyList()
        )
        val findings = engine.analyze(input)
        assertEquals(1, findings.size)
        assertEquals(ConfidenceLevel.LOW, findings.first().confidence)
    }
}
