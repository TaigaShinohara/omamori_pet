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
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            // 空の R クラスだけの classes.dex を R8 で取り除く（リソース縮小はしない）
            isMinifyEnabled = true
        }
    }
}
