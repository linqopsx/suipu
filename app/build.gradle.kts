import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 签名信息从 local.properties 或环境变量读取，仓库里不放密钥文件，也不写死口令。
// 什么都没配时：debug 用 Android 默认调试签名，release 产物不签名（自行签名后再分发）。
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun prop(name: String): String? = localProps.getProperty(name) ?: System.getenv(name)

val storePath = prop("SUIPU_STORE_FILE")

android {
    namespace = "cn.suipu.reader"
    compileSdk = 35
    defaultConfig {
        applicationId = "cn.suipu.reader"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "0.4.0"
    }
    signingConfigs {
        if (!storePath.isNullOrBlank()) {
            create("suipu") {
                storeFile = rootProject.file(storePath)
                storePassword = prop("SUIPU_STORE_PASSWORD")
                keyAlias = prop("SUIPU_KEY_ALIAS")
                keyPassword = prop("SUIPU_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("debug") { signingConfigs.findByName("suipu")?.let { signingConfig = it } }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("suipu")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
