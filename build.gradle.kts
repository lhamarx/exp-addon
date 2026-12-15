import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// Root aggregator - no sources of its own. The Kotlin plugin is declared once (`apply false`) so every
// subproject shares one plugin classloader.
plugins {
    kotlin("jvm") apply false
}

fun prop(name: String): String = providers.gradleProperty(name).get()

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")

    group = prop("maven_group")
    version = prop("mod_version")

    // Minecraft 26.3 needs Java 25 and is the newest platform, so one toolchain covers them all.
    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion = JavaLanguageVersion.of(25)
    }

    repositories {
        mavenCentral()
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven(prop("blackaddons_registry")) {
            name = "BlackAddons"
            content { includeGroup("org.blackaddons") }
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release = 25
    }

    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions.jvmTarget = JvmTarget.JVM_25
    }
}

val platforms = listOf("26.3", "26.2")

for (platform in platforms) {
    tasks.register("build-$platform") {
        group = "blackaddons"
        description = "Build the addon jar for Minecraft $platform."
        dependsOn(":$platform:jar")
    }
}

tasks.register("build-all") {
    group = "blackaddons"
    description = "Build every platform's jar."
    dependsOn(platforms.map { "build-$it" })
}
