plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.omamoripet.watchface"
    compileSdk = 37

    // リソースのみのAPK（hasCode="false"）。built-in Kotlin が kotlin-stdlib を
    // 自動追加して classes.dex が入らないよう、このモジュールだけ Kotlin を無効化する。
    enableKotlin = false

    defaultConfig {
        applicationId = "com.omamoripet.app.watchface"
        minSdk = 34
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
    }

    // 専用鍵は .local/ に置く（リポジトリには入れない）。鍵がある環境では
    // その鍵で署名し、無い環境では既定の署名に任せる。
    signingConfigs {
        if (rootProject.file(".local/omamori.keystore").exists()) {
            create("project") {
                storeFile = rootProject.file(".local/omamori.keystore")
                storePassword = "android"
                keyAlias = "omamori"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("project")?.let { signingConfig = it }
        }
        release {
            signingConfigs.findByName("project")?.let { signingConfig = it }
            // 空の R クラスだけの classes.dex を R8 で取り除く（リソース縮小はしない）
            isMinifyEnabled = true
        }
    }
}
