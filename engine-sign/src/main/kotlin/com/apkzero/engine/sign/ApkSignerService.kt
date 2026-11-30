package com.apkzero.engine.sign

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.apkzero.core.model.SigningInfo
import java.io.File
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.cert.X509Certificate

/**
 * Signs and verifies APKs using Google apksig (v1, v2, v3) with a unique per-user key.
 */
class ApkSignerService {

    fun signAndVerify(
        alignedUnsignedApk: File,
        signedOutputApk: File,
        privateKey: PrivateKey,
        certChain: List<X509Certificate>,
        minSdk: Int
    ): SigningInfo {
        val signerConfig = ApkSigner.SignerConfig.Builder("apkzero-user-key", privateKey, certChain).build()
        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(alignedUnsignedApk)
            .setOutputApk(signedOutputApk)
            .setMinSdkVersion(minSdk.coerceAtLeast(26))
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()

        val verifyResult = ApkVerifier.Builder(signedOutputApk)
            .setMinCheckedPlatformVersion(minSdk.coerceAtLeast(26))
            .build()
            .verify()

        check(verifyResult.isVerified) {
            "apksig verification failed: ${verifyResult.errors.joinToString()}"
        }

        val schemes = buildList {
            if (verifyResult.isVerifiedUsingV1Scheme) add("v1")
            if (verifyResult.isVerifiedUsingV2Scheme) add("v2")
            if (verifyResult.isVerifiedUsingV3Scheme) add("v3")
        }

        return SigningInfo(
            apkSha256 = sha256Hex(signedOutputApk.readBytes()),
            certSha256 = sha256Hex(certChain.first().encoded),
            schemeVersions = schemes
        )
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
