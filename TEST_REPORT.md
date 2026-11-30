# APK ZERO — Test Report

**Status: NOT YET EXECUTED ON ANDROID SDK / EMULATORS**

Run fast JVM tests locally or in GitHub Actions CI:
```bash
./gradlew :core-model:test :engine-apk:test :engine-detect:test :engine-patch:test
```
Validate signature database JSON against schema:
```bash
python3 -m json.tool assets/signatures/ad_signatures_v2.json > /dev/null
```
Assemble the authorized corpus per Section 14 (self-built test-ad apps, F-Droid OSS apps, and negative corpus without ads) and record real emulator/device results here.
