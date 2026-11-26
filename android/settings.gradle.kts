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
    }
}

rootProject.name = "VoiceMagicAI"
include(":app")
include(":core")
include(":audio-engine")
include(":feature-home")
include(":feature-studio")
include(":feature-live")
include(":feature-ai")
include(":feature-editor")
include(":feature-library")
include(":feature-settings")
