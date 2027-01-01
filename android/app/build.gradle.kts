import java.util.Properties
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val rustAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")
val rustRoot: File = rootDir.parentFile

/** Not in git. Without it, release builds stay unsigned. */
val signing = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

/** Not in git either: holds the UPI ID for donations. Without it, the app offers no donations. */
val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

android {
    namespace = "org.nexus.app"
    compileSdk = 36
    ndkVersion = "30.0.16248370"
    defaultConfig {
        applicationId = "org.nexus.app"
        minSdk = 26 // Wi-Fi Aware
        targetSdk = 36
        versionCode = 3
        versionName = "0.2.0"
        buildConfigField("String", "UPI_ID", "\"${local.getProperty("donation.upiId", "")}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (!signing.isEmpty) create("release") {
            storeFile = rootProject.file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    splits.abi {
        isEnable = true
        reset()
        include(*rustAbis.toTypedArray())
        isUniversalApk = true // when the kind of phone is unknown
    }
    packaging.jniLibs {
        // Compressed: a smaller download over the hotspot, for more space once installed.
        useLegacyPackaging = true
        // Libraries bring these too, but the Rust core is not built for them.
        excludes += listOf("lib/x86/**", "lib/armeabi/**", "lib/mips/**", "lib/mips64/**")
    }
    buildFeatures {
        compose = true
        buildConfig = true // the donation check is stricter in releases
    }
    sourceSets["main"].assets.directories.add(rustRoot.resolve("docs/contributors").path) // who gets which share of donations
    testOptions.unitTests.isReturnDefaultValues = true // android.util.Log
}

/** Compiles `nexus-core` for every ABI. Needs `cargo install cargo-ndk` and the NDK above. */
abstract class CargoNdkBuild : DefaultTask() {
    @get:Input abstract val abis: ListProperty<String>
    @get:Input abstract val minSdk: Property<Int>
    @get:Internal abstract val ndk: DirectoryProperty
    @get:Input abstract val ndkVersion: Property<String>
    @get:Internal abstract val root: DirectoryProperty
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sources: ConfigurableFileCollection
    @get:OutputDirectory abstract val output: DirectoryProperty
    @get:Inject abstract val exec: ExecOperations

    @TaskAction
    fun build() {
        exec.exec {
            workingDir(root)
            environment("ANDROID_NDK_HOME", ndk.get().asFile.path)
            commandLine(
                listOf("cargo", "ndk", "-P", "${minSdk.get()}", "-o", output.get().asFile.path) +
                    abis.get().flatMap { listOf("-t", it) } +
                    listOf("build", "--quiet", "--locked", "--release", "--lib", "-p", "nexus-core"),
            )
        }
    }
}

val rustSources = fileTree(rustRoot) {
    include("Cargo.toml", "Cargo.lock", "nexus-core/Cargo.toml", "nexus-core/uniffi.toml", "nexus-core/src/**")
}

// Always the release build of Rust: the debug one is many times larger and slower.
val cargoNdkBuild = tasks.register<CargoNdkBuild>("cargoNdkBuild") {
    abis = rustAbis
    minSdk = 26
    ndk = androidComponents.sdkComponents.ndkDirectory
    ndkVersion = android.ndkVersion
    root = rustRoot
    sources.from(rustSources)
}

androidComponents.onVariants { variant ->
    variant.sources.jniLibs?.addGeneratedSourceDirectory(cargoNdkBuild, CargoNdkBuild::output)
}

// The same Rust code built for this computer, so unit tests run against the real core.
val cargoHostBuild = tasks.register<Exec>("cargoHostBuild") {
    workingDir(rustRoot)
    commandLine("cargo", "build", "--quiet", "--locked", "--lib", "-p", "nexus-core")
}

tasks.withType<Test>().configureEach {
    dependsOn(cargoHostBuild)
    inputs.files(rustSources)
    systemProperty("jna.library.path", rustRoot.resolve("target/debug").path)
}

// Run after changing `ffi.rs`. If forgotten, the unit tests fail on a checksum mismatch.
tasks.register<Exec>("generateBindings") {
    dependsOn(cargoHostBuild)
    workingDir(rustRoot)
    commandLine(
        "cargo", "run", "--quiet", "--locked", "--features", "bindgen", "--bin", "uniffi-bindgen", "--",
        "generate", "--language", "kotlin", "--no-format", "--out-dir", file("src/main/kotlin").path,
        "target/debug/${System.mapLibraryName("nexus_core")}",
    )
}

// Newest stable versions that build with platform 36. Later ones need platform 37 installed.
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    // Calls the Rust library; the generated bindings require it.
    implementation("net.java.dev.jna:jna:5.19.1@aar")
    // Voice and video calls. Current Chromium code, and no other libraries come with it.
    implementation("io.github.webrtc-sdk:android:150.7871.10")
    // QR codes, written and read on the phone itself. R8 drops the other kinds of barcodes.
    implementation("com.google.zxing:core:3.6.0")
    // Camera for scanning. No Google Play services.
    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("net.java.dev.jna:jna:5.19.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
