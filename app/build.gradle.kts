import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.secrets.gradle.plugin)
}

// 签名信息从项目根目录的 keystore.properties 读取（已加入 .gitignore，不提交至仓库）
// 注意：不要放到 local.properties，secrets-gradle-plugin 会将其中键值注入 BuildConfig
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.wei.goanywhere"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    signingConfigs {
        create("custom") {
            storeFile = rootProject.file(keystoreProps.getProperty("storeFile", "keystore/gogogo.jks"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias", "gogogo")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    defaultConfig {
        applicationId = "com.wei.goanywhere"
        minSdk = 36
        targetSdk = 36
        versionCode = 3440
        versionName = "3.4.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    androidResources {
        localeFilters += listOf("zh", "zh-rCN", "en", "en-rUS")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("custom")
        }
        debug {
            signingConfig = signingConfigs.getByName("custom")
        }
    }

    buildFeatures {
        compose = true
        viewBinding = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            // 排除未使用的 32 位库及非 16KB 页对齐的室内定位库 libindoor.so，确保 100% 满足 Android 16 16KB Page Size 要求
            excludes += setOf("lib/armeabi/**", "**/libindoor.so")
        }
        resources {
            excludes += setOf(
                "lib/armeabi/**",
                "/META-INF/{AL2.0,LGPL2.1}"
            )
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDirs("libs")
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    @Suppress("DEPRECATION")
    applicationVariants.configureEach {
        val isRelease = buildType.name == "release"
        outputs.configureEach {
            val apkOutput = this as? com.android.build.gradle.internal.api.BaseVariantOutputImpl
            if (apkOutput != null) {
                apkOutput.outputFileName = if (isRelease) "goanywhere.apk" else "goanywhere-debug.apk"
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(files("libs/BaiduLBS_Android.jar"))
    // 百度定位 SDK (com.baidu.location) 内部运行时依赖 OkHttp
    implementation(libs.okhttp)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)

    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.xlog)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
