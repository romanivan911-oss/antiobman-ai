plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
android {
    namespace = "com.sovetchik.health"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sovetchik.health"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "1.0-health"
        multiDexEnabled = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures { compose = true; buildConfig = true }
    sourceSets { getByName("main").java.directories.add("src/main/kotlin") }
}
dependencies {
    implementation(project(":core"))
    implementation(project(":core-platform"))
    implementation("androidx.health.connect:connect-client:1.1.0-alpha11")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
}
configurations.all { resolutionStrategy { force("com.google.protobuf:protobuf-javalite:3.25.5") } }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17); freeCompilerArgs.add("-Xskip-metadata-version-check") } }
