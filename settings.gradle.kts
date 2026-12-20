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
        // Hanya untuk encoder MP3 (LAME) dari JitPack.
        maven("https://jitpack.io") { content { includeGroup("com.github.naman14") } }
    }
}

rootProject.name = "LitePlayer"
include(":app")
