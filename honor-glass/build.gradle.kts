import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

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