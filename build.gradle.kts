import java.util.Properties

// 1.21.x: obfuscated Minecraft, Yarn names, remapped jar, Java 21.
plugins {
    id("net.fabricmc.fabric-loom-remap") version "1.16-SNAPSHOT"
}

version = property("mod.version") as String
group = property("mod.group") as String
base.archivesName = "kfc-ultimate-entity-renderer-${stonecutter.current.version}"

loom {
    splitEnvironmentSourceSets()

    // Full-descriptor @Inject targets need the annotation-processor refmap; the in-place remapper
    // does not handle them and leaves the jar with no refmap at all.
    mixin {
        useLegacyMixinAp = true
    }

    mods {
        create("kfc-ultimate-entity-renderer") {
            sourceSet(sourceSets["main"])
            sourceSet(sourceSets["client"])
        }
    }
}

repositories {
    maven("https://maven.terraformersmc.com/releases/")
}

dependencies {
    minecraft("com.mojang:minecraft:${stonecutter.current.version}")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"] as String}")
    // Compile-only: the settings screen (1.21.11) is reached through Mod Menu, optional at runtime.
    when (stonecutter.current.version) { "1.21.11" -> modCompileOnly("com.terraformersmc:modmenu:17.0.0"); "1.21.9", "1.21.10" -> modCompileOnly("com.terraformersmc:modmenu:16.0.0"); "1.21.6", "1.21.7", "1.21.8" -> modCompileOnly("com.terraformersmc:modmenu:15.0.0"); "1.21.5" -> modCompileOnly("com.terraformersmc:modmenu:14.0.0"); "1.21.4" -> modCompileOnly("com.terraformersmc:modmenu:13.0.0"); "1.21.2", "1.21.3" -> modCompileOnly("com.terraformersmc:modmenu:12.0.0"); "1.21", "1.21.1" -> modCompileOnly("com.terraformersmc:modmenu:11.0.3") }
}

// The mixin list differs by version; see gradle/mixins.properties.
val mixinLists = Properties().apply {
    rootProject.file("gradle/mixins.properties").inputStream().use { load(it) }
}
val mixinKind = when (stonecutter.current.version) {
    "1.21", "1.21.1" -> "full121"
    "1.21.2", "1.21.3" -> "full1202"
    "1.21.4" -> "full1204"
    "1.21.5", "1.21.6", "1.21.7", "1.21.8" -> "full1206"
    "1.21.9", "1.21.10" -> "full1210"
    "1.21.11" -> "full1211"
    else -> "lite121"
}

tasks.withType<ProcessResources>().configureEach {
    val modVersion = project.version
    val loaderDepends = ">=${project.property("loader_version")}"
    // Each jar installs on its own version only: a jar for another version would apply the wrong mixins.
    val minecraftDepends = stonecutter.current.version
    val mixins = mixinLists.getProperty(mixinKind).split(",").joinToString(", ") { "\"${it.trim()}\"" }
    inputs.property("version", modVersion)
    inputs.property("loaderDepends", loaderDepends)
    inputs.property("mixins", mixins)
    filesMatching("fabric.mod.json") {
        expand(
            "version" to modVersion,
            "loaderDepends" to loaderDepends,
            "minecraftDepends" to minecraftDepends,
            "javaDepends" to ">=21",
        )
    }
    filesMatching("kfc-ultimate-entity-renderer.client.mixins.json") {
        expand("mixins" to mixins, "mixinJava" to "JAVA_21")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 21
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.jar {
    val projectName = project.name
    inputs.property("projectName", projectName)
    from(rootProject.file("LICENSE")) {
        rename { "${it}_$projectName" }
    }
}

// Used by tools/check_mixins.py: the Minecraft jars this node compiles against (remapped to the names used here).
tasks.register("printMinecraftClasspath") {
    val files = configurations.named("clientCompileClasspath")
    doLast {
        println("MCCP=" + files.get().files.filter { it.name.startsWith("minecraft-") }.joinToString(File.pathSeparator))
    }
}
