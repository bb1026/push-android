plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "xyz.push0515364.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "xyz.push0515364.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 9
        versionName = "1.0.8"
    }

    // 正式签名有两套来源，优先级从高到低：
    // 1) 环境变量（GitHub Actions 从 Secrets 注入，keystore 由 workflow 解码到临时目录）；
    // 2) 本地工程外层的 keystore/push.jks（口令可用 gradle.properties 或 -P 覆盖）。
    // 都没有时不启用签名，debug 构建不受影响。
    signingConfigs {
        create("release") {
            val envPath = System.getenv("ANDROID_KEYSTORE_PATH")
            val localKeystore = rootProject.file("../keystore/push.jks")
            when {
                envPath != null -> {
                    storeFile = file(envPath)
                    storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                    keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                    keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
                }
                localKeystore.exists() -> {
                    storeFile = localKeystore
                    storePassword = (project.findProperty("PUSH_STORE_PASS") as String?) ?: "barkpush123"
                    keyAlias = (project.findProperty("PUSH_KEY_ALIAS") as String?) ?: "barkpush"
                    keyPassword = (project.findProperty("PUSH_KEY_PASS") as String?) ?: "barkpush123"
                }
            }
        }
    }

    buildTypes {
        release {
            val hasSigning = System.getenv("ANDROID_KEYSTORE_PATH") != null ||
                rootProject.file("../keystore/push.jks").exists()
            if (hasSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    composeOptions {
        kotlinCompilerExtensionVersion = libs.versions.composeCompiler.get()
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    ksp(libs.androidx.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
}