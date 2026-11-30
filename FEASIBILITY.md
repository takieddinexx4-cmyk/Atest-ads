# Phase 0 — Feasibility Spike Status

**Status: PENDING PHYSICAL DEVICE & EMULATOR EXECUTION**

This project was generated in an offline environment without Android SDK or physical devices. Per Section 0 & Section 5 rules, **no fabricated measurements are reported**. Run the following benchmarks on target hardware and record real metrics before enabling Backend B (`aapt2`):

| # | Spike Item | Target Criteria | Status |
|---|---|---|---|
| 1 | `dexlib2` multi-DEX rewrite (>=50 MB) | Within fixed heap budget, valid DEX Adler32/SHA-1 | PENDING |
| 2 | `apksig` sign & verify on <=3 GB RAM device | Zero OOM, v1/v2/v3 verified | PENDING |
| 3 | Streaming ZIP copy | Constant memory footprint | PENDING |
| 4 | AXML round-trip on 20 real manifests | Semantic equality | PENDING |
| 5 | `libaapt2.so` from `nativeLibraryDir` (API 29+, 16 KB page size) | Executes cleanly or drop Backend B | PENDING (Backend B disabled by default) |
| 6 | `PackageInstaller` session (single + split APK) | Clean user-confirmed install | PENDING |
