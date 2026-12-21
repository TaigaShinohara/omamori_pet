plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.omamoripet.wear"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.omamoripet.app"
        minSdk = 34
        targetSdk = 35
        versionCode = 3
        versionName = "1.1.0"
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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // See mobile/build.gradle.kts for why Robolectric resolves
                // android-all offline from .local/robolectric-deps here.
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
                // WatchFaceColorTest は隣のモジュールの色を読むので、変わったら実行し直す
                it.inputs.dir(rootProject.file("watchface/src/main/res"))
                    .withPathSensitivity(PathSensitivity.RELATIVE)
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

    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "DebugProbesKt.bin"
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// golden は src/test/screenshots に置く（run-tests.sh と同じ場所）。
roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.profileinstaller)

    // Wear Compose Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.navigation)
    debugImplementation(libs.androidx.wear.compose.ui.tooling)

    // Wear Tiles & Complications
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.protolayout)
    implementation(libs.androidx.wear.protolayout.material)
    implementation(libs.androidx.wear.complications.data.source)

    // Health Services & Data Layer
    implementation(libs.androidx.health.services.client)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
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
