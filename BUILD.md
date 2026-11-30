# Building APK ZERO

## Prerequisites
- JDK 17
- Android SDK Platform 37 & Build Tools 36.0.0+
- Gradle 9.6.0 (configured in `gradle/wrapper/gradle-wrapper.properties`)

## Commands
```bash
# Fast JVM unit tests
./gradlew :core-model:test :engine-apk:test :engine-detect:test :engine-patch:test

# Build Debug APK
./gradlew :app:assembleDebug

# Build Release APK (configure signingConfig with your release keystore)
./gradlew :app:assembleRelease
```
