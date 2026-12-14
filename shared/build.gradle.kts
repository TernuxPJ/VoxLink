import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.composeCompiler)
}

val voxVersionName: String by rootProject.extra
val voxVersionCode: Int by rootProject.extra

val generatedVersionDir = layout.buildDirectory.dir("generated/voxlink/commonMain/kotlin")

val generateBuildVersion by tasks.registering {
    val outputDir = generatedVersionDir
    val vName = voxVersionName
    val vCode = voxVersionCode
    inputs.property("versionName", vName)
    inputs.property("versionCode", vCode)
    outputs.dir(outputDir)

    doLast {
        val targetFile = outputDir.get().file("com/oryvex/voxlink/shared/BuildVersion.kt").asFile
        targetFile.parentFile.mkdirs()
        targetFile.writeText(
            """
            package com.oryvex.voxlink.shared

            /**
             * Auto-generated from root version.properties. Do not edit manually.
             */
            object BuildVersion {
                const val APP_NAME: String = "VoxLink"
                const val APPLICATION_ID: String = "com.oryvex.voxlink"
                const val VERSION_NAME: String = "$vName"
                const val VERSION_CODE: Int = $vCode
            }
            """.trimIndent() + "\n"
        )
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.oryvex.voxlink.shared.resources"
    generateResClass = always
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateBuildVersion.map { it.outputs.files.singleFile })
            dependencies {
                api(libs.kotlinx.coroutines.core)
                api(compose.runtime)
                api(compose.foundation)
                api(compose.material3)
                api(compose.ui)
                api(compose.components.resources)
            }
        }
        androidMain.dependencies {
            api(libs.kotlinx.coroutines.android)
        }
        val desktopMain by getting {
            dependencies {
                api(libs.kotlinx.coroutines.swing)
            }
        }
    }
}

android {
    namespace = "com.oryvex.voxlink.shared"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
