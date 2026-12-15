// :core - the whole addon. It touches nothing but the BlackAddons API, so it has no Loom and no Minecraft on its
// classpath: version-bound code cannot drift in here. Each platform jar bundles these classes and resources.
fun prop(name: String): String = providers.gradleProperty(name).get()

dependencies {
    // compileOnly: the BlackAddons mod has these classes loaded already, and a second copy inside our jar
    // would shadow its.
    compileOnly("org.blackaddons:blackaddons-api:${prop("blackaddons_api_version")}")

    compileOnly("com.google.code.gson:gson:${prop("gson_version")}")
    compileOnly("org.slf4j:slf4j-api:${prop("slf4j_version")}")
}
