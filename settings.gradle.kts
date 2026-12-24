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
rootProject.name = "Luxe"
include(":app")
// "Luxe Bilancia": the throwaway app that records a Bluetooth scale (docs/scale-lab.md). Not part of the release.
include(":scalelab")
