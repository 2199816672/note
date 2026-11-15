import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

// Release signing is opt-in: keep the keystore and its passwords in a local,
// gitignored keystore.properties. Fresh clones / CI without the file simply
// build an unsigned release APK instead of failing configuration.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.isFile) {
    FileInputStream(keystorePropertiesFile).use { keystoreProperties.load(it) }
}
fun signingProperty(name: String): String? =
    keystoreProperties.getProperty(name)?.trim()?.takeIf { it.isNotEmpty() }

val releaseSigningReady = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { signingProperty(it) != null } &&
    rootProject.file(signingProperty("storeFile")!!).isFile

android {
    namespace = "com.shiguang.memo"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.shiguang.memo"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.1.1"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val releaseConfig = if (releaseSigningReady) {
        signingConfigs.create("release") {
            storeFile = rootProject.file(signingProperty("storeFile")!!)
            storePassword = signingProperty("storePassword")
            keyAlias = signingProperty("keyAlias")
            keyPassword = signingProperty("keyPassword")
        }
    } else {
        null
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Without keystore.properties the release APK stays unsigned; the
            // build script warns about it instead of silently shipping it.
            if (releaseConfig != null) signingConfig = releaseConfig
        }
        debug {
            // 有正式密钥时，Android Studio 直接 ▶ Run 装的开发包也用同一把密钥。
            // 这样调试版与发布的正式版可以互相覆盖安装，不会再报「签名冲突」。
            // 没有 keystore.properties 的机器会退回默认的 Android debug 证书。
            if (releaseConfig != null) signingConfig = releaseConfig
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.10"
    }

    testOptions {
        // 本地单元测试里 Android 平台方法返回默认值；org.json 由 testImplementation 提供真实实现
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.02.00")
    implementation(composeBom)

    // Compose 核心
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")

    // 生命周期 / ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")

    // 导航
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // 本地数据库
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // 偏好设置（主题等）
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // 图片加载
    implementation("io.coil-kt:coil-compose:2.6.0")

    // 桌面小组件
    implementation("androidx.glance:glance:1.0.0")
    implementation("androidx.glance:glance-appwidget:1.0.0")

    // Markdown 解析
    implementation("org.commonmark:commonmark:0.21.0")
    implementation("org.commonmark:commonmark-ext-gfm-strikethrough:0.21.0")

    // 启动屏
    implementation("androidx.core:core-splashscreen:1.0.1")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // 本地 JVM 单元测试：备份编解码用平台 org.json，需要一份真实实现
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
