pluginManagement {
    repositories {
        maven("https://maven.aliyun.com/repository/google") {
            content {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven(providers.gradleProperty("jdcrRepo").getOrElse("../sdk-repo")) }
            filter {
                includeGroupAndSubgroups("com.github.ljwx")
                includeGroupAndSubgroups("com.github.jdcr")
            }
        }
        maven("https://maven.aliyun.com/repository/google") {
            content {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("jdcr") { from(files("gradle/jdcr.versions.toml")) }
    }
}

rootProject.name = "JdcrSdkConsumer"
