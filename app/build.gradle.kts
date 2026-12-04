import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
}

val signingProps: Properties? = run {
    val envStoreFile = System.getenv("RULER_STORE_FILE")
    val envStorePassword = System.getenv("RULER_STORE_PASSWORD")
    val envKeyAlias = System.getenv("RULER_KEY_ALIAS")
    val envKeyPassword = System.getenv("RULER_KEY_PASSWORD")

    if (!envStoreFile.isNullOrBlank() &&
        !envStorePassword.isNullOrBlank() &&
        !envKeyAlias.isNullOrBlank() &&
        !envKeyPassword.isNullOrBlank()
    ) {
        Properties().apply {
            setProperty("storeFile", envStoreFile)
            setProperty("storePassword", envStorePassword)
            setProperty("keyAlias", envKeyAlias)
            setProperty("keyPassword", envKeyPassword)
        }
    } else {
        val candidates = listOf(
            File(System.getProperty("user.home"), ".config/ruler-signing/keystore.properties"),
            rootProject.file("keystore.properties")
        )
        val found = candidates.firstOrNull { it.exists() }
        found?.let { file ->
            Properties().apply {
                FileInputStream(file).use { load(it) }
            }
        }
    }
}

android {
    namespace = "io.github.marcosbravin7.justaruler"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.marcosbravin7.justaruler"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (signingProps != null) {
            create("release") {
                val rawStorePath = signingProps.getProperty("storeFile")
                val resolvedStoreFile = File(rawStorePath).let {
                    if (it.isAbsolute) it else rootProject.file(rawStorePath)
                }
                storeFile = resolvedStoreFile
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingProps != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        aidl = false
        buildConfig = false
        shaders = false
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
