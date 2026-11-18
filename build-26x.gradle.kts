import java.util.Properties

// 26.x: unobfuscated Minecraft, Mojang names, no remapping, Java 25.
plugins {
    id("net.fabricmc.fabric-loom") version "1.17-SNAPSHOT"
}

version = property("mod.version") as String
group = property("mod.group") as String
base.archivesName = "kfc-ultimate-entity-renderer-${stonecutter.current.version}"

// 26.3 is the only version with the whole mod; the others have culling and the light memo.
val full = true

repositories {
    maven("https://maven.terraformersmc.com/releases/")
}

loom {
    splitEnvironmentSourceSets()

    mods {
        create("kfc-ultimate-entity-renderer") {
            sourceSet(sourceSets["main"])
            sourceSet(sourceSets["client"])
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${stonecutter.current.version}")
    implementation("net.fabricmc:fabric-loader:${project.property("loader_version_26x")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"] as String}")

    // Compile-only: the settings screen is reached through Mod Menu, which is optional at runtime.
    if (full) "clientCompileOnly"("com.terraformersmc:modmenu:${project.property("modmenu_version")}")
}

if (full) {
    // Not shipped: a check that the allocation-free rewrites match the algorithms they replaced.
    // Run with ./gradlew :26.3:integrityCheck. It needs Minecraft classes but no running game.
    val check = sourceSets.create("check") {
        java.srcDir(rootProject.file("src/check/java"))
        compileClasspath += sourceSets["client"].compileClasspath + sourceSets["client"].output + sourceSets["main"].output
        runtimeClasspath += compileClasspath
    }

    tasks.register<JavaExec>("integrityCheck") {
        group = "verification"
        description = "Compares the rewritten draw ordering, model walk and held-item keys against the 1.4.6 algorithms."
        classpath = check.runtimeClasspath
        mainClass = "kite.ultimateentityrenderer.check.IntegrityCheck"
        jvmArgs("-ea")
    }
}

// The mixin list differs by version; see gradle/mixins.properties.
val mixinLists = Properties().apply {
    rootProject.file("gradle/mixins.properties").inputStream().use { load(it) }
}

tasks.withType<ProcessResources>().configureEach {
    val modVersion = project.version
    val loaderDepends = ">=${project.property("loader_version_26x")}"
    // Each jar installs on its own version only: a jar for another version would apply the wrong mixins.
    val minecraftDepends = stonecutter.current.version
    val mixins = mixinLists.getProperty(when { stonecutter.current.version == "26.1" || stonecutter.current.version == "26.1.1" || stonecutter.current.version == "26.1.2" -> "full261"; full -> "full"; else -> "lite26" }).split(",").joinToString(", ") { "\"${it.trim()}\"" }
    inputs.property("version", modVersion)
    inputs.property("loaderDepends", loaderDepends)
    inputs.property("mixins", mixins)
    filesMatching("fabric.mod.json") {
        expand(
            "version" to modVersion,
            "loaderDepends" to loaderDepends,
            "minecraftDepends" to minecraftDepends,
            "javaDepends" to ">=25",
        )
    }
    filesMatching("kfc-ultimate-entity-renderer.client.mixins.json") {
        expand("mixins" to mixins, "mixinJava" to "JAVA_21")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 25
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "2000"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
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
