plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
android {
    namespace = "com.sovetchik"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sovetchik.antiscam"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.0.0-rc1"
        multiDexEnabled = true
    }
    signingConfigs {
        create("release") {
            storeFile = file("prerelease.keystore")
            storePassword = System.getenv("OBEREG_KEYSTORE_PASS") ?: "obereg2026"
            keyAlias = "obereg_prerelease"
            keyPassword = System.getenv("OBEREG_KEY_PASS") ?: "obereg2026"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures { compose = true; buildConfig = true }
    sourceSets {
        getByName("main").java.directories.add("src/main/kotlin")
        getByName("test").java.directories.add("src/test/kotlin")
    }
}
dependencies {
    implementation(project(":core-common"))
    implementation(project(":core-antiscam"))
    implementation(project(":platform-core"))
    implementation(project(":platform-audio"))
    implementation(project(":platform-ai"))
    implementation(project(":platform-alert"))
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.1.20")
}
configurations.all {
    resolutionStrategy { force("com.google.protobuf:protobuf-javalite:3.25.5") }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions { freeCompilerArgs.add("-Xskip-metadata-version-check") }
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
