package com.apkzero.engine.detect

import com.apkzero.core.model.SdkTier
import kotlinx.serialization.Serializable

@Serializable
data class AllowlistConfig(
    val classes: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val domains: List<String> = emptyList(),
    val packages: List<String> = emptyList()
)

@Serializable
data class SdkSignature(
    val id: String,
    val name: String,
    val tier: SdkTier,
    val classPrefixes: List<String> = emptyList(),
    val manifestComponents: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val nativeLibs: List<String> = emptyList(),
    val assets: List<String> = emptyList(),
    val resourcePrefixes: List<String> = emptyList(),
    val domains: List<String> = emptyList(),
    val initHints: List<String> = emptyList(),
    val dependsOn: List<String> = emptyList(),
    val notes: String = ""
)

@Serializable
data class SignatureDatabase(
    val schemaVersion: Int,
    val dbVersion: Int,
    val sdks: List<SdkSignature>,
    val allowlist: AllowlistConfig = AllowlistConfig()
)
