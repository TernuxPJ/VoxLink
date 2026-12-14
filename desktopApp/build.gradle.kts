import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.composeCompiler)
}

val voxVersionName: String by rootProject.extra

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
}

compose.desktop {
    application {
        mainClass = "com.oryvex.voxlink.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "VoxLink"
            packageVersion = voxVersionName
            description = "Phone-to-PC Ultra-Low-Latency Virtual Microphone"
            vendor = "Oryvex"
            copyright = "Copyright (c) 2026 Oryvex"

            // Bundle minimal JRE modules for zero external Java requirement
            modules("java.desktop", "java.logging", "jdk.unsupported")

            windows {
                iconFile.set(project.file("src/main/resources/icon.ico"))
                menuGroup = "VoxLink"
                shortcut = true
                perUserInstall = false
                upgradeUuid = "9D3A4F12-6C58-4E21-9A77-2E1B8C4F0D61"
            }
        }
    }
}
