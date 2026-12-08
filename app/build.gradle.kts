import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// 签名密码从 local.properties 读取（该文件不入库，见 .gitignore）：
// qcloud.keystore.storePassword=xxx
// qcloud.keystore.keyAlias=xxx
// qcloud.keystore.keyPassword=xxx
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.qcloudtts.engine"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.qcloudtts.engine"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        create("release") {
            // 本地测试签名：release.keystore 不入库（见 .gitignore）。
            // 机器上存在该文件时自动启用；其他环境请放置同名文件或替换为自己的签名。
            val ksFile = rootProject.file("release.keystore")
            if (ksFile.exists()) {
                storeFile = ksFile
                storePassword = localProps.getProperty("qcloud.keystore.storePassword")
                keyAlias = localProps.getProperty("qcloud.keystore.keyAlias")
                keyPassword = localProps.getProperty("qcloud.keystore.keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            if (rootProject.file("release.keystore").exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}

dependencies {
    // 腾讯云流式 TTS SDK（流式文本语音合成，WebSocket 协议）
    implementation(files("libs/stream_tts-release-v2.0.16-20260128-d80cafe.aar"))
    // 流式 TTS SDK 内部依赖的库（必选）
    implementation("com.squareup.okhttp3:okhttp:4.9.3")
    implementation("com.google.code.gson:gson:2.8.9")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
}
