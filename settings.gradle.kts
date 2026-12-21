pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.9.8"
}

stonecutter {
    create(rootProject) {
        // Obfuscated era, Yarn names: the default build.gradle.kts. versions(...) lists nodes, not a range.
        versions("1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4",
                "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11")

        // Unobfuscated era, Mojang names and no remapping: its own build script.
        versions("26.1", "26.1.1", "26.1.2", "26.2", "26.3")
            .buildscript("build-26x.gradle.kts")

        // 26.4 needs a newer Loom (1.17 cannot read its Java runtime string; 1.19 in turn breaks 26.1 and 26.1.1).
        versions("26.4", "26.4.1")
            .buildscript("build-264.gradle.kts")

        // The version the working tree is written for: 26.3 is where the whole mod lives.
        vcsVersion = "26.3"
    }
}

rootProject.name = "kfc-ultimate-entity-renderer"
