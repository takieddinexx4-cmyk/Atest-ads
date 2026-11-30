package com.apkzero.data

import com.apkzero.engine.detect.SignatureDatabase
import com.apkzero.engine.detect.SignatureDatabaseLoader
import java.io.File
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Verifies user-triggered offline/online signature database update bundles
 * using Ed25519 public-key verification, SHA-256 manifest checks, anti-rollback
 * version monotonicity, and one-tap rollback to the last known-good version.
 */
class SignatureUpdateManager(
    private val storageDir: File,
    private val embeddedEd25519PublicKeyBase64: String,
    private val loader: SignatureDatabaseLoader = SignatureDatabaseLoader()
) {
    private val activeFile = File(storageDir, "active_db.json")
    private val backupFile = File(storageDir, "last_known_good_db.json")

    fun applyVerifiedUpdate(
        manifestJson: String,
        dbJson: String,
        signatureBase64: String,
        expectedDbSha256Hex: String,
        currentDbVersion: Int
    ): SignatureDatabase {
        // 1. Verify Ed25519 signature over manifest
        val pubBytes = Base64.getDecoder().decode(embeddedEd25519PublicKeyBase64)
        val pubKey = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(pubBytes))
        val sig = Signature.getInstance("Ed25519").apply {
            initVerify(pubKey)
            update(manifestJson.toByteArray(Charsets.UTF_8))
        }
        require(sig.verify(Base64.getDecoder().decode(signatureBase64))) {
            "Ed25519 signature verification failed — bundle rejected"
        }

        // 2. Verify db.json SHA-256 matches signed manifest
        val actualHash = MessageDigest.getInstance("SHA-256")
            .digest(dbJson.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        require(actualHash.equals(expectedDbSha256Hex, ignoreCase = true)) {
            "Database SHA-256 mismatch — bundle rejected"
        }

        // 3. Schema & anti-rollback check
        val parsed = loader.loadAndValidate(dbJson)
        require(parsed.dbVersion > currentDbVersion) {
            "Anti-rollback rejected version ${parsed.dbVersion} (current: $currentDbVersion)"
        }

        // 4. Preserve last known-good for one-tap rollback
        storageDir.mkdirs()
        if (activeFile.exists()) {
            activeFile.copyTo(backupFile, overwrite = true)
        }
        activeFile.writeText(dbJson, Charsets.UTF_8)
        return parsed
    }

    fun rollbackToLastKnownGood(): Boolean {
        if (!backupFile.exists()) return false
        backupFile.copyTo(activeFile, overwrite = true)
        return true
    }
}
