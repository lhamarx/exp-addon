pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        gradlePluginPortal()
        mavenCentral()
    }
    plugins {
        id("org.jetbrains.kotlin.jvm") version providers.gradleProperty("kotlin_version").get()
        id("net.fabricmc.fabric-loom") version providers.gradleProperty("loom_version").get()
    }
}

rootProject.name = providers.gradleProperty("addon_id").get()

// :core holds the whole addon; each version module only ships it with that version's manifest.
include("core")
include("26.3")
include("26.2")
