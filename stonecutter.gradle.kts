import org.gradle.api.tasks.bundling.AbstractArchiveTask

plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.3"

/**
 * Collects the jar each subproject built into build/per-version/, the input of the merge. It reads
 * each final task output rather than globbing build/libs, where jars from earlier names and versions
 * pile up. 1.21.x ends in remapJar; 26.x has no remapping, so its jar is final.
 */
val collectAllVersionJars by tasks.registering {
    val collectDir = rootProject.layout.buildDirectory.dir("per-version")
    val jarTasks = stonecutter.versions.map { v ->
        val taskName = if (v.project.startsWith("26.")) "jar" else "remapJar"
        project(":${v.project}").tasks.named(taskName)
    }
    stonecutter.versions.forEach { v -> dependsOn("${v.project}:build") }

    doLast {
        val out = collectDir.get().asFile
        out.deleteRecursively() // no leftovers from an earlier mod version
        out.mkdirs()
        jarTasks.forEach { taskProvider ->
            val archiveFile = (taskProvider.get() as AbstractArchiveTask).archiveFile.get().asFile
            if (archiveFile.exists()) archiveFile.copyTo(out.resolve(archiveFile.name), overwrite = true)
        }
        println("per-version jars: ${out.absolutePath}")
    }
}

/**
 * The single jar: every version merged into one (see tools/MergeJars.java).
 * Result: versions/all/kfc-ultimate-entity-renderer-<mod version>.jar
 * The merger needs ASM, fetched on its own and run as a source file so it never meets the ASM Loom uses.
 */
repositories { mavenCentral() }
val mergeTool by configurations.creating
dependencies { mergeTool("org.ow2.asm:asm-commons:9.8") }

val mergeJars by tasks.registering {
    group = "build"
    dependsOn(collectAllVersionJars)
    val toolCp = mergeTool
    val root = rootProject.layout.projectDirectory.asFile
    val perVersion = rootProject.layout.buildDirectory.dir("per-version")
    // 1.21.x first: shared code is taken from the first jar and must be Java 21 bytecode to load everywhere.
    val versions = stonecutter.versions.map { it.project }.sortedBy { it.startsWith("26.") }
    doLast {
        val modVersion = Regex("""mod\.version\s*=\s*"([^"]+)"""")
            .find(root.resolve("stonecutter.properties.toml").readText())!!.groupValues[1]
        val java = File(System.getProperty("java.home"), "bin/java").absolutePath
        val out = root.resolve("versions/all/kfc-ultimate-entity-renderer-$modVersion.jar")
        val inputs = versions.map { v ->
            "$v=" + perVersion.get().asFile.resolve("kfc-ultimate-entity-renderer-$v-$modVersion.jar").absolutePath
        }
        val p = ProcessBuilder(listOf(java, "-cp", toolCp.resolve().joinToString(File.pathSeparator),
                root.resolve("tools/MergeJars.java").absolutePath, out.absolutePath) + inputs)
            .inheritIO().start()
        check(p.waitFor() == 0) { "merging the single jar failed" }
        println("single jar: ${out.absolutePath}")
    }
}

tasks.register("buildAllVersions") {
    group = "build"
    description = "Builds every version and merges them into one jar under versions/all/."
    dependsOn(collectAllVersionJars, mergeJars)
}

// A bare "build" at the root matches the build of every subproject; give the root one too so the merge follows.
tasks.register("build") {
    group = "build"
    stonecutter.versions.forEach { v -> dependsOn("${v.project}:build") }
    finalizedBy(collectAllVersionJars, mergeJars)
}
