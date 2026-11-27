import org.gradle.internal.os.OperatingSystem

val rustRoot = rootProject.layout.projectDirectory.dir("rust-core")
val windows = OperatingSystem.current().isWindows
val hostLibraryName = if (windows) "spokojny_core.dll" else if (OperatingSystem.current().isMacOsX) "libspokojny_core.dylib" else "libspokojny_core.so"
val ndkRoot = providers.environmentVariable("ANDROID_NDK_HOME")
val cargoCommand = providers.environmentVariable("CARGO").orElse("cargo")
val rustTargets = mapOf(
    "aarch64-linux-android" to ("arm64-v8a" to "aarch64-linux-android26"),
    "armv7-linux-androideabi" to ("armeabi-v7a" to "armv7a-linux-androideabi26"),
    "x86_64-linux-android" to ("x86_64" to "x86_64-linux-android26"),
)
val nativeTasks = rustTargets.map { (target, config) ->
    tasks.register<Exec>("rust" + config.first.replace("-", "").replace("_", "")) {
        inputs.dir(rustRoot.dir("src"))
        inputs.file(rustRoot.file("Cargo.toml"))
        inputs.file(rustRoot.file("Cargo.lock"))
        inputs.file(layout.projectDirectory.file("rust.gradle.kts"))
        outputs.file(layout.projectDirectory.file("src/main/jniLibs/" + config.first + "/libspokojny_core.so"))
        workingDir(rustRoot)
        val host = if (windows) "windows-x86_64" else if (OperatingSystem.current().isMacOsX) "darwin-x86_64" else "linux-x86_64"
        doFirst {
            val ndk = ndkRoot.orNull ?: error("Set ANDROID_NDK_HOME to Android NDK r27 or newer.")
            val tools = file(ndk).resolve("toolchains/llvm/prebuilt/$host/bin")
            val clang = tools.resolve(config.second + "-clang" + if (windows) ".cmd" else "")
            environment("CARGO_TARGET_" + target.uppercase().replace("-", "_") + "_LINKER", clang.path)
            environment("CARGO_TARGET_" + target.uppercase().replace("-", "_") + "_RUSTFLAGS", "-C link-arg=-Wl,-z,max-page-size=16384")
            environment("CC_" + target.replace("-", "_"), clang.path)
            environment("AR_" + target.replace("-", "_"), tools.resolve("llvm-ar" + if (windows) ".exe" else "").path)
        }
        commandLine(cargoCommand.get(), "build", "--release", "--locked", "--target", target)
        doLast {
            copy {
                from(rustRoot.file("target/$target/release/libspokojny_core.so"))
                into(layout.projectDirectory.dir("src/main/jniLibs/" + config.first))
            }
        }
    }
}
tasks.named("preBuild").configure { dependsOn(nativeTasks) }
val rustHost = tasks.register<Exec>("rustHost") {
    workingDir(rustRoot)
    commandLine(cargoCommand.get(), "build", "--locked")
    inputs.dir(rustRoot.dir("src"))
    inputs.file(rustRoot.file("Cargo.toml"))
    inputs.file(rustRoot.file("Cargo.lock"))
    outputs.file(rustRoot.file("target/debug/$hostLibraryName"))
}
tasks.withType<Test>().configureEach {
    dependsOn(rustHost)
    systemProperty("spokojny.native", rustRoot.file("target/debug/$hostLibraryName").asFile.absolutePath)
}
