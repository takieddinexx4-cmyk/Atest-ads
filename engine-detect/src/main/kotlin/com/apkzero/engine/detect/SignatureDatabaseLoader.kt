package com.apkzero.engine.detect

import kotlinx.serialization.json.Json

class SignatureDatabaseLoader(
    private val maxJsonSizeBytes: Int = 5 * 1024 * 1024
) {
    private val json = Json { ignoreUnknownKeys = false }

    fun loadAndValidate(rawJson: String): SignatureDatabase {
        require(rawJson.toByteArray(Charsets.UTF_8).size <= maxJsonSizeBytes) {
            "Signature database exceeds maximum allowed size"
        }
        val db = json.decodeFromString<SignatureDatabase>(rawJson)
        require(db.schemaVersion == 2) { "Unsupported signature schemaVersion: ${db.schemaVersion}" }
        require(db.dbVersion >= 1) { "Invalid dbVersion: ${db.dbVersion}" }

        val ids = HashSet<String>()
        for (sdk in db.sdks) {
            require(sdk.id.isNotBlank()) { "Blank SDK id detected" }
            require(ids.add(sdk.id)) { "Duplicate SDK id in database: ${sdk.id}" }
            require(sdk.classPrefixes.size <= 100) { "Pattern cap exceeded for ${sdk.id}" }
        }
        return db
    }
}
