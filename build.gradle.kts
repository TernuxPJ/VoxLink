import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinAndroid) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.jetbrainsCompose) apply false
    alias(libs.plugins.composeCompiler) apply false
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    require(versionPropsFile.exists()) { "Missing required version.properties at ${versionPropsFile.absolutePath}" }
    versionPropsFile.inputStream().use { load(it) }
}

val voxVersionName: String = versionProps.getProperty("VERSION_NAME")?.trim()
    ?: error("VERSION_NAME missing in version.properties")
val voxVersionCode: Int = versionProps.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
    ?: error("VERSION_CODE missing or invalid in version.properties")

extra["voxVersionName"] = voxVersionName
extra["voxVersionCode"] = voxVersionCode

allprojects {
    group = "com.oryvex.voxlink"
    version = voxVersionName
}
