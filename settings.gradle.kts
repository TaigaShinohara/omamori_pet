// Repository resolution:
// - Normal machines: google() / mavenCentral() / gradlePluginPortal().
// - This build VM: Java TLS is broken, so dependencies go through the local
//   curl-backed mirror when OMAMORI_MIRROR is set (see build.sh).
pluginManagement {
    repositories {
        if (System.getenv("OMAMORI_MIRROR") != null) {
            maven { url = uri("http://127.0.0.1:18080/google"); isAllowInsecureProtocol = true }
            maven { url = uri("http://127.0.0.1:18080/central"); isAllowInsecureProtocol = true }
            maven { url = uri("http://127.0.0.1:18080/plugins"); isAllowInsecureProtocol = true }
        } else {
            google {
                content {
                    includeGroupByRegex("com\\.android.*")
                    includeGroupByRegex("com\\.google.*")
                    includeGroupByRegex("androidx.*")
                }
            }
            mavenCentral()
            gradlePluginPortal()
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (System.getenv("OMAMORI_MIRROR") != null) {
            maven { url = uri("http://127.0.0.1:18080/google"); isAllowInsecureProtocol = true }
            maven { url = uri("http://127.0.0.1:18080/central"); isAllowInsecureProtocol = true }
        } else {
            google()
            mavenCentral()
        }
    }
}

rootProject.name = "omamori_pet"

include(":shared")
include(":mobile")
include(":wear")
include(":watchface")
