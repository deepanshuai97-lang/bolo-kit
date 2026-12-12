import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.bolokit.demo"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.bolokit.demo"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        // Budget phones are almost all ARM. Leaving out x86 keeps the app small.
        // Build with -PwithX86 to also run on a computer's phone simulator.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            if (project.hasProperty("withX86")) abiFilters += "x86_64"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    // The model is already a zip; storing it uncompressed avoids squeezing it twice.
    androidResources { noCompress += "zip" }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":bolokit"))
}

// Downloads the free Hindi model (42 MB, Apache 2.0) into the app once, at build time.
// The app itself never uses the internet.
val modelName = "vosk-model-small-hi-0.22"
val downloadHindiModel by tasks.registering {
    val out = layout.projectDirectory.file("src/main/assets/$modelName.zip").asFile
    outputs.file(out)
    onlyIf { !out.exists() }
    doLast {
        out.parentFile.mkdirs()
        val tmp = File(out.path + ".part")
        URI("https://alphacephei.com/vosk/models/$modelName.zip").toURL().openStream().use { input ->
            tmp.outputStream().use { input.copyTo(it) }
        }
        tmp.renameTo(out)
        println("Saved ${out.length() / 1_000_000} MB to $out")
    }
}
tasks.named("preBuild") { dependsOn(downloadHindiModel) }
