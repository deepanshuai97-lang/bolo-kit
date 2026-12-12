// Checks Bolo Kit on an ordinary computer, without the Android SDK:
//  1. compiles the library against Android's public classes (Robolectric's copy on Maven Central),
//  2. runs the unit tests,
//  3. if -PmodelDir=... points at an unpacked Vosk model, loads it and measures time and memory.
plugins {
    kotlin("jvm") version "2.2.21"
}

val androidAll = "org.robolectric:android-all:16-robolectric-13921718-2"

sourceSets {
    main { kotlin.srcDir("../../bolokit/src/main/java") }
    test { kotlin.srcDir("../../bolokit/src/test/java") }
}

dependencies {
    compileOnly(androidAll)
    testRuntimeOnly(androidAll)
    // Same Java API as vosk-android, plus the native library for Linux, Mac and Windows.
    implementation("com.alphacephei:vosk:0.3.45")
    implementation("net.java.dev.jna:jna:5.13.0")
    testImplementation("junit:junit:4.13.2")
}

// Uses whichever Java 17+ runs Gradle.

tasks.test {
    (project.findProperty("modelDir") as String?)?.let { systemProperty("bolokit.modelDir", it) }
    testLogging { events("passed", "skipped", "failed"); showStandardStreams = true }
    maxHeapSize = "512m"
}
