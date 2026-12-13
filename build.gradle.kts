import net.neoforged.nfrtgradle.NeoFormRuntimeTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    // ModDevGradle 2.0.149 is already on the classpath via net.neoforged.moddev.repositories (settings).
    id("net.neoforged.moddev")
}

val modId = providers.gradleProperty("mod_id").get()
val modName = providers.gradleProperty("mod_name").get()
val modLicense = providers.gradleProperty("mod_license").get()
val modVersion = providers.gradleProperty("mod_version").get()
val minecraftVersion = providers.gradleProperty("minecraft_version").get()
val minecraftVersionRange = providers.gradleProperty("minecraft_version_range").get()
val neoVersion = providers.gradleProperty("neo_version").get()

// Texture templates (ADR 0021) and the committed datagen output (ADR 0005).
val templatesFolder = file("src/art/templates")
val generatedResources = file("src/generated/resources")

group = providers.gradleProperty("mod_group_id").get()
version = modVersion

base {
    archivesName = modId
}

// Strict dependency locking: resolved versions are pinned in committed gradle.lockfile.
dependencyLocking {
    lockAllConfigurations()
    lockMode = LockMode.STRICT
    // Netty's native transport resolves per OS (epoll on Linux, kqueue on macOS), so locking
    // either module would make the committed lockfile single-platform and fail CI.
    ignoredDependencies.addAll(
        "io.netty:netty-transport-native-epoll",
        "io.netty:netty-transport-native-kqueue",
    )
}

// No project-level repositories; repositories are declared in settings.gradle.kts.

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
    }
}

sourceSets.named("main") {
    // Datagen output is committed under src/generated/resources; read it as main resources.
    resources.srcDir("src/generated/resources")
    // NeoForm/NeoForge datagen caches are never packaged.
    resources.exclude("**/.cache", "**/.cache/**", "src/generated/**/.cache", "src/generated/**/.cache/**")
}

// NeoFormRuntime launches on the JDK 25 toolchain; no JDK 21 is installed or downloaded.
tasks.withType<NeoFormRuntimeTask>().configureEach {
    javaExecutable.set(
        javaToolchains
            .launcherFor { languageVersion = JavaLanguageVersion.of(25) }
            .map { it.executablePath.asFile.absolutePath }
    )
}

// The source set the development client runs from: RTech plus the optional mods only it loads (JEI, ADR 0029).
val devClient: SourceSet = sourceSets.create("devClient") {
    runtimeClasspath += sourceSets.main.get().output
}

// One resolution for main's libraries and JEI's, so each library appears once on the client run classpath.
configurations.named(devClient.runtimeClasspathConfigurationName) {
    extendsFrom(configurations.runtimeClasspath.get())
}

neoForge {
    version = neoVersion

    mods {
        create(modId) {
            sourceSet(sourceSets.main.get())
        }
    }

    // NeoForge-loaded JUnit layer (ADR 0007): test classes join the `rtech` mod; `rtech` is loaded in tests.
    unitTest {
        enable()
        testedMod.set(mods.named(modId))
        loadedMods.set(mods.named(modId).map { setOf(it) })
    }

    runs {
        create("client") {
            client()
            sourceSet = devClient
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
        }

        // Datagen; named `data`, type `clientData`, yields `runData`. Texture templates stay out of the jar (ADR 0021).
        create("data") {
            clientData()
            systemProperty("rtech.templates", templatesFolder.absolutePath)
            programArguments.addAll(
                "--mod", modId,
                "--all",
                "--output", generatedResources.absolutePath,
                "--existing", file("src/main/resources").absolutePath,
            )
        }

        create("gameTestServer") {
            type.set("gameTestServer")
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
            // MC 26.3 selects tests by `--tests`. Restrict to this mod's namespace, excluding `minecraft:always_pass`.
            programArguments.addAll("--tests", "$modId:*")
        }
    }
}

// Expand mod metadata from a template; the mod version comes from gradle.properties.
val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    val replaceProperties =
        mapOf(
            "minecraft_version" to minecraftVersion,
            "minecraft_version_range" to minecraftVersionRange,
            "neo_version" to neoVersion,
            "mod_id" to modId,
            "mod_name" to modName,
            "mod_license" to modLicense,
            "mod_version" to modVersion,
        )
    inputs.properties(replaceProperties)
    expand(replaceProperties)
    from("src/main/templates")
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
}

sourceSets.named("main") {
    resources.srcDir(generateModMetadata)
}

neoForge.ideSyncTask(generateModMetadata)

tasks.named<Jar>("jar") {
    // Keep NeoForm/NeoForge datagen caches out of the artifact.
    exclude("**/.cache", "**/.cache/**", "src/generated/**/.cache", "src/generated/**/.cache/**")
}

dependencies {
    implementation(libs.kotlinforforge)

    // JEI is optional (ADR 0029): RTech compiles against its API, and development clients load it.
    compileOnly(libs.jei.api)
    // Only the client run loads JEI, through the `devClient` source set; the GameTest server and datagen run without it.
    "devClientRuntimeOnly"(libs.jei.neoforge)

    // JUnit 5 (ADR 0007): Jupiter + kotlin.test on test classpath, platform launcher runtime-only.
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    // TOML reading for the expanded mod metadata asserted by the pure layer; no loader required.
    testImplementation(libs.nightconfig.toml)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // The committed texture test renders the real templates and compares the committed PNGs.
    inputs.dir(templatesFolder).withPropertyName("textureTemplates").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(generatedResources).withPropertyName("generatedResources").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("rtech.templates", templatesFolder.absolutePath)
    systemProperty("rtech.generated", generatedResources.absolutePath)
}

// Placeholder Texture templates (ADR 0021): pure JDK code under src/art/kotlin, never in the jar.
val art = sourceSets.create("art")

dependencies {
    testImplementation(art.output)
}

// The NeoForge-loaded test layer loads test classes inside `rtech`, so art classes join the mod in dev runs only.
neoForge.mods.named(modId) {
    sourceSet(art)
}

tasks.register<JavaExec>("drawPlaceholderTemplates") {
    group = "rtech"
    description = "Draws a placeholder for each Texture template missing from src/art/templates."
    classpath = art.runtimeClasspath
    mainClass = "com.rileysu.rtech.art.DrawPlaceholderTemplatesKt"
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    args(templatesFolder.absolutePath)
}
