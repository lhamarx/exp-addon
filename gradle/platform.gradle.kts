// What every Minecraft version module does, applied from 26.3/ and 26.2/: compile against that version, bundle
// :core, and write the shared fabric.mod.json. The version comes from the module's name ("26.2" reads the mc262_*
// properties).
//
// These versions ship unobfuscated, so there are no mappings and no remapJar: the plain jar is the artifact. It goes
// into `mods/` next to any BlackAddons edition, which provides the API at runtime.
fun prop(name: String): String = providers.gradleProperty(name).get()

val prefix = "mc" + project.name.replace(".", "")
val minecraftVersion = prop("${prefix}_minecraft_version")
val loaderVersion = prop("${prefix}_loader_version")
val kotlinLoaderVersion = prop("${prefix}_kotlin_loader_version")
val addonId = prop("addon_id")

extensions.configure<BasePluginExtension> {
    archivesName = "$addonId-${project.name}"
}

dependencies {
    "minecraft"("com.mojang:minecraft:$minecraftVersion")
    "implementation"("net.fabricmc:fabric-loader:$loaderVersion")
    "implementation"("net.fabricmc:fabric-language-kotlin:$kotlinLoaderVersion")
    "implementation"(project(":core"))
}

// :core rides inside the jar. Resolved as a jar through a configuration, so nothing is read out of the other
// project at configuration time; not transitive, so its compile-only dependencies stay out.
val bundledCore: Configuration = configurations.create("bundledCore") {
    isCanBeResolved = true
    isCanBeConsumed = false
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}

dependencies {
    bundledCore(project(":core"))
}

tasks.named<Jar>("jar") {
    from(bundledCore.elements.map { jars -> jars.map { zipTree(it.asFile) } }) {
        exclude("META-INF/MANIFEST.MF", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "META-INF/*.kotlin_module")
    }
    from(rootProject.file("LICENSE.md")) {
        rename { "${it}_$addonId" }
    }
}

tasks.named<ProcessResources>("processResources") {
    val values = mapOf(
        "addon_id" to addonId,
        "addon_name" to prop("addon_name"),
        "addon_description" to prop("addon_description"),
        "version" to project.version.toString(),
        "minecraft_version" to minecraftVersion,
        "loader_version" to loaderVersion,
        "kotlin_loader_version" to kotlinLoaderVersion,
        "entrypoint" to prop("addon_entrypoint"),
    )
    inputs.properties(values)
    filteringCharset = "UTF-8"
    from(rootProject.file("fabric.mod.json")) {
        expand(values)
    }
}
