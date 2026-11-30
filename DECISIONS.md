# Architectural Decisions (ADR)

1. **Direct Patch Engine (Default)**: Operates on ZIP, AXML, and DEX directly without `aapt2`, avoiding resource-ID corruption and native binary execution issues on API 29+.
2. **Exclude `jadx`**: Memory-heavy and unnecessary for ad neutralization; UI surfaces class-level and component-level evidence instead.
3. **Neutralize Before Delete**: Safe mode disables confirmed ad components (`android:enabled=false`) rather than deleting classes, preventing `NoClassDefFoundError`.
4. **Unique Per-User Signing Key**: Replaces publicly shared debug keys with unique local keys; explicitly informs users of signing-identity change and Android developer verification (Nov 2026).
5. **Ed25519 Signed DB Updates**: Replaces same-origin SHA-256 checks with public-key authenticity and monotonic version anti-rollback.
