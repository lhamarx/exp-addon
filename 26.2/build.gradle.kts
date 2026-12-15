// Minecraft 26.2. Everything it does is in gradle/platform.gradle.kts, shared by every version.
plugins {
    id("net.fabricmc.fabric-loom")
}

apply(from = rootProject.file("gradle/platform.gradle.kts"))
