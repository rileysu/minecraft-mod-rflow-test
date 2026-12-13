pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.neoforged.net/releases")
    }
}

plugins {
    // Gradle toolchain provisioning for the JDK 25 toolchain; not a second package manager.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    // NeoForged/Mojang repositories at settings level; project repositories are forbidden.
    id("net.neoforged.moddev.repositories") version "2.0.149"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        // KotlinForForge publishes its own Gradle module repository.
        maven("https://thedarkcolour.github.io/KotlinForForge/")
        // JEI's API and runtime (ADR 0029).
        maven("https://maven.blamejared.com/")
    }
}

rootProject.name = "rtech"
