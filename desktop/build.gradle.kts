plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// The rules, art, sounds and scenes are the same files the phone app uses.
sourceSets["main"].apply {
    kotlin.srcDir("../shared/src")
    resources.srcDir("../shared/res")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("net.java.dev.jna:jna-platform:5.15.0")
    testImplementation("junit:junit:4.13.2")
}

compose.desktop {
    application {
        mainClass = "com.screenless.desktop.MainKt"
        nativeDistributions {
            packageName = "Screenless"
            // macOS refuses version numbers that start with 0.
            packageVersion = "1.0.0"
            description = "Focus blocks that fight for Moss"
            includeAllModules = true
        }
    }
}

tasks.test {
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

/** Draws the big scenes to PNG files, so they can be checked without a phone or a screen. */
tasks.register<JavaExec>("previews") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.screenless.desktop.PreviewsKt")
    args(layout.buildDirectory.dir("previews").get().asFile.path)
}
