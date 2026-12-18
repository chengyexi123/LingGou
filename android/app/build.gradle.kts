import java.util.jar.JarOutputStream
import java.util.jar.Manifest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("com.google.devtools.ksp") version "2.1.20-2.0.1"
}

android {
    namespace = "com.linggou.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.linggou.app"
        minSdk = 26
        targetSdk = 35
        testInstrumentationRunner = "com.linggou.app.PhoneSmokeTest"
        versionCode = 4
        versionName = "1.3.0"
    }

    buildTypes {
        release {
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

    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.haze)
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")
}

// Windows 的 Java 启动器按系统代码页读取 Gradle 的 UTF-8 参数文件。
// 仅对含非 ASCII 路径的测试项用 JAR 的 URL 编码 Class-Path 转接。
if (System.getProperty("os.name").startsWith("Windows") && rootDir.path.any { it.code > 127 }) {
    tasks.withType<Test>().configureEach {
        doFirst {
            val (unicode, plain) = classpath.files.partition { file -> file.path.any { it.code > 127 } }
            if (unicode.isNotEmpty()) {
                val manifest = Manifest().apply {
                    mainAttributes.putValue("Manifest-Version", "1.0")
                    mainAttributes.putValue("Class-Path", unicode.joinToString(" ") { it.toURI().toASCIIString() })
                }
                val bridge = File.createTempFile("linggou-test-", ".jar").apply { deleteOnExit() }
                JarOutputStream(bridge.outputStream(), manifest).close()
                classpath = project.files(bridge, plain)
            }
        }
    }
}
