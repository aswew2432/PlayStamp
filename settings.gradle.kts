pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // libsu is published under com.github.topjohnwu.libsu via JitPack.
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "RootInstaller"
include(":app")
