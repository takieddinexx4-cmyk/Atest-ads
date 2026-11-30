# APK ZERO — Architecture

## 8-Module Structure
- `:core-model` (pure JVM): domain models, enums (`SdkTier`, `ConfidenceLevel`, `RiskLevel`, `PurifyMode`, `ResultStatus`), `PurifyEngine` contract.
- `:engine-apk` (pure JVM): streaming ZIP auditor (`StreamingZipReader`), pure-Kotlin AXML parser/patcher (`AxmlBinaryParser`), DEX header/checksum validator (`DexIndexReader`), split/bundle detector (`SplitDetector`).
- `:engine-detect` (pure JVM): schema-v2 signature loader (`SignatureDatabaseLoader`) and weighted evidence scorer (`AdDetectionEngine`).
- `:engine-patch` (pure JVM): dependency-graph planner (`OperationPlanner`), `DirectPatchEngine` (Engine A), and `FullRebuildBackend` (Engine B, disabled unless `libaapt2.so` passes Phase 0).
- `:engine-sign` (Android): 4-byte / 16 KB `ZipAligner`, per-installation key management, Google `apksig` v1/v2/v3 signing & verification.
- `:engine-validate` (Android): 8-gate `ValidationGateRunner` enforcing hard pass/fail integrity before any export or install.
- `:data` (Android): Room (`job_history`, `job_journal`), DataStore 1.3.0, Ed25519-verified `SignatureUpdateManager` with anti-rollback.
- `:app` (Android): Jetpack Compose dark-glass UI (EN + AR RTL), Hilt, WorkManager foreground jobs, SAF export, `PackageInstallerHelper`.
