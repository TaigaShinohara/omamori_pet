plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.omamoripet.mobile"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.omamoripet.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    androidResources {
        // 対応言語以外のライブラリ翻訳を除いて resources.arsc を小さくする
        localeFilters += listOf("en", "ja")
    }

    // 1Password から復元した専用鍵を使用する。
    signingConfigs {
        if (rootProject.extra.has("omamoriSigningProperties")) {
            val properties = rootProject.extra["omamoriSigningProperties"] as java.util.Properties
            create("project") {
                storeFile = rootProject.extra["omamoriSigningKey"] as java.io.File
                storePassword = properties.getProperty("storePassword")
                keyAlias = properties.getProperty("keyAlias")
                keyPassword = properties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("project")?.let { signingConfig = it }
        }
        release {
            signingConfigs.findByName("project")?.let { signingConfig = it }
            // 端末AI（ML Kit GenAI Prompt / Gemini Nano）を使うため R8 は明示 OFF。
            // R8 が GenAI のクラスを変換すると AICore 連携が壊れ、実機で生成だけが
            // 静かに失敗する（アイデアホリホリで実踏み済みの罠。デバッグでは再現しない）。
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Robolectric resolves its android-all runtime at test time.
                // In this build VM, plain JVMs cannot reliably reach the HTTP
                // mirror, so the jar is pre-fetched into
                // .local/robolectric-deps/ and resolved offline from there
                // (same pattern as the sibling projects on this VM). When the
                // directory is absent, fall back to the local mirror repo.
                val roboDeps = rootProject.file(".local/robolectric-deps")
                if (roboDeps.isDirectory) {
                    it.systemProperty("robolectric.offline", "true")
                    it.systemProperty("robolectric.dependency.dir", roboDeps.absolutePath)
                } else if (System.getenv("OMAMORI_MIRROR") != null) {
                    it.systemProperty("robolectric.dependency.repo.url", "http://127.0.0.1:18080/central")
                    it.systemProperty("robolectric.dependency.repo.id", "local-mirror")
                }
                // golden の日時表示が実行環境の時刻帯で変わらないようにする
                it.systemProperty("user.timezone", "Asia/Tokyo")
                it.maxHeapSize = "1g"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.named("main") {
        res.directories.add(rootProject.file("shared/src/main/android-res").absolutePath)
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// golden は src/test/screenshots に置く（run-tests.sh と同じ場所）。
// これで `./gradlew :mobile:verifyRoborazziDebug` / `recordRoborazziDebug` がそのまま使える。
roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.profileinstaller)

    // Material 3 Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Health Connect & Wearable Data Layer
    implementation(libs.androidx.health.connect.client)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)

    // On-device AI (Gemini Nano via ML Kit GenAI Prompt API)
    implementation(libs.mlkit.genai.prompt)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}


// Writes the exact debug unit-test runtime classpath so the suite can also
// be run directly with JUnitCore (see run-tests.sh) on machines where the
// Gradle test worker does not finish.
tasks.register("writeTestClasspath") {
    doLast {
        val cp = tasks.named<Test>("testDebugUnitTest").get().classpath
        val out = layout.buildDirectory.file("test-classpath.txt").get().asFile
        out.parentFile.mkdirs()
        out.writeText(cp.asPath)
    }
}
