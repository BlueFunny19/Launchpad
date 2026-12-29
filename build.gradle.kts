import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.slf4j.event.Level

plugins {
    `java-library`
    `maven-publish`
    alias(libs.plugins.moddev)
    alias(libs.plugins.shadow) apply false
    alias(libs.plugins.licenser)
    alias(libs.plugins.spotless)
    idea
}

val mod_group_id = project.property("mod_group_id") as String
val mod_id = project.property("mod_id") as String
val mod_name = project.property("mod_name") as String
val mod_license = project.property("mod_license") as String
val mod_license_spdx = project.property("mod_license_spdx") as String
val neo_version = libs.versions.neoforge.get()
val minecraft_version = project.property("minecraft_version") as String
val launchpad_version = project.property("launchpad_version") as String

group = mod_group_id
version = "$launchpad_version+$minecraft_version"

base {
    archivesName = mod_id
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
    withSourcesJar()
}

val shade = configurations.create("shade")
val gameLibrary = sourceSets.create("gameLibrary")
val testmod = sourceSets.create("testmod")

neoForge {
    version = neo_version

    addModdingDependenciesTo(gameLibrary)
    addModdingDependenciesTo(testmod)

    mods {
        create(mod_id) {
            sourceSet(sourceSets.main.get())
        }
        create("${mod_id}_game") {
            sourceSet(gameLibrary)
        }
        create("${mod_id}_test") {
            sourceSet(sourceSets.test.get())
        }
        create("${mod_id}_testmod") {
            sourceSet(testmod)
        }
    }

    runs {
        create("client") {
            client()
        }

        create("server") {
            server()
            programArgument("--nogui")
        }

        configureEach {
            systemProperty("mixin.debug.export", "true")

            logLevel = Level.DEBUG
            loadedMods = loadedMods.get().filter { !it.name.contains("test") }
        }
    }

    unitTest {
        enable()
        // Keep JUnit classes in the game layer, separate from Launchpad's early services.
        testedMod = mods.named("${mod_id}_test")
    }
}

license {
    header = resources.text.fromFile("HEADER")
    skipExistingHeaders = true
}

spotless {
    java {
        target("src/**/*.java")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

repositories {
    mavenCentral()
    maven {
        name = "Sinytra"
        url = uri("https://maven.sinytra.org")
        content { includeGroupAndSubgroups("org.sinytra") }
    }
    maven {
        name = "FabricMC"
        url = uri("https://maven.fabricmc.net")
        content { includeGroupAndSubgroups("net.fabricmc") }
    }
    exclusiveContent {
        forRepository { mavenLocal() }
        filter { includeGroupAndSubgroups("org.sinytra.forgified-fabric-api") }
    }
}

dependencies {
    shade(libs.forgified.fabric.loader)
    shade(libs.clazz.tweaker) { isTransitive = false }

    api(libs.forgified.fabric.loader)
    implementation(libs.clazz.tweaker)

    "gameLibraryImplementation"(libs.forgified.fabric.loader)
    "gameLibraryImplementation"(sourceSets.main.get().output)

    "testmodImplementation"(libs.forgified.fabric.loader)
    "testmodImplementation"(libs.forgified.fabric.api) {
        exclude(group = "org.sinytra", module = "forgified-fabric-loader")
    }

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.testframework)
    testImplementation(testmod.output)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.forgified.fabric.api) {
        exclude(group = "org.sinytra", module = "forgified-fabric-loader")
    }
}

listOf(sourceSets.main.get(), gameLibrary, testmod).forEach { sourceSet ->
    val taskName = sourceSet.getTaskName("generate", "ModMetadata")
    val generateModMetadata = tasks.register<ProcessResources>(taskName) {
        val replaceProperties = mapOf(
            "mod_id" to mod_id,
            "mod_name" to mod_name,
            "mod_license" to mod_license,
            "mod_license_spdx" to mod_license_spdx,
            "mod_version" to project.version,
            "minecraft_version" to minecraft_version,
            "neo_version" to neo_version,
        )
        inputs.properties(replaceProperties)
        expand(replaceProperties)
        from("src/${sourceSet.name}/templates")
        into("build/generated/sources/${sourceSet.name}/modMetadata")
    }
    sourceSet.resources.srcDir(generateModMetadata)
    neoForge.ideSyncTask(generateModMetadata)
}

val depsJar = tasks.register("depsJar", ShadowJar::class) {
    configurations = listOf(shade)
    archiveClassifier.set("deps")
}

val gameLibraryJar = tasks.register("gameLibraryJar", Jar::class) {
    from(gameLibrary.output)
    from("LICENSE", "NOTICE")

    manifest.attributes("Implementation-Version" to project.version)

    archiveClassifier.set("game")
}
localJarJar(
    "gameLibraryLocalJarJar",
    "org.sinytra.launchpad:game-library",
    project.version.toString(),
    gameLibraryJar
)

val dummyLoaderJar = tasks.register("dummyLoaderJar", Jar::class) {
    manifest.attributes(
        "FMLModType" to "LIBRARY",
        "Automatic-Module-Name" to "net.fabricmc.loader",
        "Implementation-Version" to "999.999.999",
    )
    archiveClassifier.set("dummy")
}
localJarJar(
    "dummyFabricLoaderLocalJarJar",
    "org.sinytra:forgified-fabric-loader",
    "999.999.999",
    dummyLoaderJar
)

val fullJar = tasks.register("fullJar", ShadowJar::class) {
    from(
        depsJar.flatMap { it.archiveFile.map(::zipTree) },
        tasks.jar.flatMap { it.archiveFile.map(::zipTree) }
    )

    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()
    filesNotMatching("META-INF/services/**") { duplicatesStrategy = DuplicatesStrategy.FAIL }

    relocate("net.fabricmc.classtweaker", "org.sinytra.launchpad.reloc.net.fabricmc.classtweaker")
    manifest.attributes(tasks.jar.get().manifest.attributes)
    archiveClassifier.set("full")
}

tasks {
    jar {
        from("LICENSE", "NOTICE")
    }
    named<Jar>("sourcesJar") {
        from("LICENSE", "NOTICE")
    }

    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }

    named<Wrapper>("wrapper") {
        distributionType = Wrapper.DistributionType.BIN
    }

    assemble {
        dependsOn(fullJar)
    }

    test {
        useJUnitPlatform()
        // Mixin owns this package; Gradle must not try to load its classes as tests.
        exclude("org/sinytra/launchpad/test/mixin/**")
    }
}

configurations.runtimeElements {
    setExtendsFrom(emptySet())
    outgoing {
        artifacts.clear()
        artifact(fullJar)
    }
}

publishing {
    publications {
        register<MavenPublication>("mavenJava") {
            from(components["java"])
        }
    }
}

idea {
    module {
        isDownloadSources = true
        isDownloadJavadoc = true
    }
}

fun localJarJar(configName: String, mavenCoords: String, version: String, artifact: Any) {
    configurations.create(configName) {
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, project.objects.named(Usage.JAVA_RUNTIME))
        }
        outgoing {
            artifact(artifact)
            capability("$mavenCoords:$version")
        }
    }
    dependencies {
        jarJar(project(":")) { capabilities { requireCapability(mavenCoords) } }
    }
}
