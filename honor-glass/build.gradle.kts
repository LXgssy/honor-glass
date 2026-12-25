import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

fun honorSdkRoot(): String {
    System.getenv("ANDROID_HOME")?.takeIf { it.isNotBlank() }?.let { return it }
    System.getenv("ANDROID_SDK_ROOT")?.takeIf { it.isNotBlank() }?.let { return it }
    val localProps = rootProject.file("local.properties")
    if (localProps.exists()) {
        val props = Properties()
        localProps.inputStream().use { props.load(it) }
        props.getProperty("sdk.dir")?.takeIf { it.isNotBlank() }?.let { return it }
    }
    return File(System.getProperty("user.home"), "android-sdk").absolutePath
}

val honorAndroidJar = File(honorSdkRoot(), "platforms/android-37.2/android.jar")

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("maven-publish")
}

group = "com.themekit"
version = "1.0.1"

val generatedHonorRepoAssets = layout.buildDirectory.dir("generated/honorRepoAssets")
val honorStubClasses = layout.buildDirectory.dir("honor-sdk/stub-classes")
val honorRepoClasses = layout.buildDirectory.dir("honor-sdk/repo-classes")

android {
    namespace = "com.themekit.honorglass"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        minSdk = 33
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/honorRepoAssets").get().asFile)

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc06")
    api("top.yukonga.miuix.kmp:miuix-blur:0.9.5-rc06")
    api("top.yukonga.miuix.kmp:miuix-material:0.9.5-rc06")
    api("androidx.compose.material:material-icons-core:1.7.8")
    api("androidx.dynamicanimation:dynamicanimation:1.0.0")
    api("androidx.activity:activity-compose:1.13.0")
}

// ---------------------------------------------------------------------------
// Honor transparency repo dex source build
//
// `honor_transparency.dex` is the vendor-extracted SDK blob. The three custom
// material repos (BaseBar / Follow / Selected) are compiled here from Java
// sources under sdk-src/repos against minimal stubs in sdk-src/stubs, then
// dexed with the SDK's d8. Generated dex files are merged into the AAR assets.
// ---------------------------------------------------------------------------
val compileHonorStubs by tasks.registering(JavaCompile::class) {
    group = "honor-glass"
    description = "Compile minimal stubs used to build the Honor material repo dex sources"
    source = fileTree("sdk-src/stubs")
    destinationDirectory.set(honorStubClasses)
    sourceCompatibility = "17"
    targetCompatibility = "17"
    classpath = files(honorAndroidJar)
    options.compilerArgs.addAll(listOf("-encoding", "UTF-8"))
}

val compileHonorRepos by tasks.registering(JavaCompile::class) {
    group = "honor-glass"
    description = "Compile Honor material repo Java sources against the SDK stubs"
    dependsOn(compileHonorStubs)
    source = fileTree("sdk-src/repos")
    destinationDirectory.set(honorRepoClasses)
    sourceCompatibility = "17"
    targetCompatibility = "17"
    classpath = files(honorAndroidJar, honorStubClasses)
    options.compilerArgs.addAll(listOf("-encoding", "UTF-8"))
}

fun d8Executable(): File {
    val sdkDir = honorSdkRoot()
    val isWindows = System.getProperty("os.name").lowercase().contains("win")
    return File(sdkDir, "build-tools/37.0.0/" + if (isWindows) "d8.bat" else "d8")
}

val buildHonorRepoDex by tasks.registering {
    group = "honor-glass"
    description = "Dex the compiled Honor material repos into generated assets"
    dependsOn(compileHonorRepos)
    val outDir = generatedHonorRepoAssets.get().asFile
    val repoDir = honorRepoClasses.get().asFile
    outputs.dir(outDir)
    doLast {
        outDir.mkdirs()
        val d8 = d8Executable()
        fun dex(outputName: String, vararg relativeClasses: String) {
            val inputs = relativeClasses.map { File(repoDir, it) }
            inputs.forEach { check(it.exists()) { "Missing compiled class ${it.absolutePath}" } }
            val staging = File(outDir, "staging_$outputName").apply {
                deleteRecursively()
                mkdirs()
            }
            val cmd = listOf(
                d8.absolutePath,
                "--min-api", "33",
                "--output", staging.absolutePath,
            ) + inputs.map { it.absolutePath }
            val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val log = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            check(code == 0) { "d8 failed for $outputName ($code):\n$log" }
            val produced = File(staging, "classes.dex")
            check(produced.exists()) { "d8 produced no classes.dex for $outputName" }
            val target = File(outDir, outputName)
            if (target.exists()) target.delete()
            check(produced.renameTo(target)) { "cannot move ${produced.absolutePath} to ${target.absolutePath}" }
            staging.deleteRecursively()
        }
        // FollowGlassRepo.dex also carries BaseBarGlassRepo (the base-bar material uses it via
        // the shared class loader); SelectedGlassRepo lives in its own dex.
        dex(
            "honor_follow_repo.dex",
            "com/themekit/honorglasstest/BaseBarGlassRepo.class",
            "com/themekit/honorglasstest/FollowGlassRepo.class",
        )
        dex(
            "honor_selected_repo.dex",
            "com/themekit/honorglasstest/SelectedGlassRepo.class",
        )
    }
}

afterEvaluate {
    tasks.named("preBuild").configure { dependsOn(buildHonorRepoDex) }
    // Annotation extraction pulls the full lint-gradle artifact; the library has no external
    // annotations to publish and offline/CI builds should not require that download.
    tasks.matching { it.name.startsWith("extract") && it.name.endsWith("Annotations") }
        .configureEach { enabled = false }
    val stubTypedefs = layout.buildDirectory.file(
        "intermediates/annotations_typedef_file/release/extractReleaseAnnotations/typedefs.txt",
    )
    val stubAnnotations = tasks.register("stubHonorReleaseAnnotations") {
        outputs.file(stubTypedefs)
        doLast {
            val f = stubTypedefs.get().asFile
            f.parentFile.mkdirs()
            f.writeText("")
        }
    }
    tasks.matching { it.name == "syncReleaseLibJars" }.configureEach { dependsOn(stubAnnotations) }

    publishing {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])
                artifactId = "honor-glass"
                pom {
                    name.set("Honor Glass")
                    description.set("Honor native transparency glass Compose component library")
                    url.set("https://github.com/LXgssy/honor-glass")
                    licenses {
                        license {
                            name.set("Apache-2.0")
                        }
                    }
                }
            }
        }
        repositories {
            maven {
                name = "localDist"
                url = uri(rootProject.layout.buildDirectory.dir("maven-repo"))
            }
            val gprUser = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
            val gprKey = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            if (!gprUser.isNullOrBlank() && !gprKey.isNullOrBlank()) {
                maven {
                    name = "GitHubPackages"
                    url = uri("https://maven.pkg.github.com/LXgssy/honor-glass")
                    credentials {
                        username = gprUser
                        password = gprKey
                    }
                }
            }
        }
    }
}
