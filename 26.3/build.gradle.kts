// Minecraft 26.3. Everything it does is in gradle/platform.gradle.kts, shared by every version.
plugins {
    id("net.fabricmc.fabric-loom")
}

apply(from = rootProject.file("gradle/platform.gradle.kts"))
