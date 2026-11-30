plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core-model"))
    implementation(project(":engine-apk"))
    implementation(libs.smali.dexlib2)
    testImplementation(libs.junit4)
}
