import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.zameel.speaknib"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    ndkVersion = "28.2.13676358"
    defaultConfig {
        applicationId = "dev.zameel.speaknib"
        // the first with an input connection for accessibility services, which is how text gets into other apps
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += "arm64-v8a" }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.1")
}

/** Builds ../engine with cargo. Needs `rustup target add aarch64-linux-android`. */
abstract class Engine @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sources: ConfigurableFileCollection
    @get:Internal abstract val crate: DirectoryProperty
    @get:Internal abstract val ndk: DirectoryProperty
    @get:OutputDirectory abstract val out: DirectoryProperty

    @TaskAction
    fun build() {
        val bin = ndk.get().asFile.resolve("toolchains/llvm/prebuilt").listFiles()!!.first { it.isDirectory }.resolve("bin")
        // Android Studio does not get the shell's PATH
        val cargo = File(System.getProperty("user.home"), ".cargo/bin/cargo").takeIf { it.exists() }?.path ?: "cargo"
        exec.exec {
            workingDir = crate.get().asFile
            environment("CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER", bin.resolve("aarch64-linux-android33-clang").path)
            commandLine(cargo, "build", "--release", "--locked", "--target", "aarch64-linux-android")
        }
        crate.get().asFile.resolve("target/aarch64-linux-android/release/libspeaknib_engine.so")
            .copyTo(out.get().asFile.resolve("arm64-v8a/libspeaknib_engine.so"), overwrite = true)
    }
}

/** The models and the languages' names are the desktop app's. */
abstract class Shared : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val files: ConfigurableFileCollection
    @get:OutputDirectory abstract val out: DirectoryProperty

    @TaskAction
    fun copy() = files.forEach { it.copyTo(out.get().asFile.resolve(it.name), overwrite = true) }
}

val repo = rootDir.parentFile
val engine = tasks.register<Engine>("engine") {
    crate = rootDir.resolve("engine")
    ndk = androidComponents.sdkComponents.ndkDirectory
    sources.from(fileTree(rootDir.resolve("engine")) { include("src/**", "Cargo.*") }, fileTree(repo.resolve("src-tauri/vendor/tinyasr/src")), repo.resolve("src-tauri/resources/silero_vad.onnx"), repo.resolve("src-tauri/resources/tinylid.bin"))
}
val shared = tasks.register<Shared>("shared") {
    files.from(repo.resolve("src-tauri/catalog.json"), repo.resolve("src-tauri/names.json"), repo.resolve("src-tauri/resources/THIRD_PARTY.txt"))
}
androidComponents.onVariants {
    it.sources.jniLibs?.addGeneratedSourceDirectory(engine, Engine::out)
    it.sources.assets?.addGeneratedSourceDirectory(shared, Shared::out)
}
