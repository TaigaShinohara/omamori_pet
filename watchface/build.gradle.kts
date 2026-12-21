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
            // 空の R クラスだけの classes.dex を R8 で取り除く（リソース縮小はしない）
            isMinifyEnabled = true
        }
    }
}
