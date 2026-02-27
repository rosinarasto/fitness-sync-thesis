plugins {
    // Allows Gradle to automatically provision missing JDK toolchains (e.g. Java 17)
    // so IDE import (IntelliJ “Project source sets cannot be resolved”) and CI builds
    // work even when the matching JDK isn't installed locally.
    // This plugin is what configures repositories for Java toolchain auto-provisioning.
    // (Without it, Gradle will refuse to auto-download JDK 17.)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "fitness-sync"

include(":sync-adapter-strava")
include(":sync-core")
