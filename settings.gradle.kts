// Use Aliyun mirrors for faster local builds in China; GitHub Actions / CI uses official repositories directly.
val useChinaMirror = System.getenv("CI") != "true"

pluginManagement {
    repositories {
        if (useChinaMirror) {
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/public")
            maven("https://maven.aliyun.com/repository/gradle-plugin")
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        if (useChinaMirror) {
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/public")
        }
        google()
        mavenCentral()
    }
}
rootProject.name = "SuiPu"
include(":app")
