plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "fitness-sync"

include(":sync-adapter-strava")
include(":sync-core")
