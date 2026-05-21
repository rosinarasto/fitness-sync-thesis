plugins {
    id("java-library")
}

tasks.test {
    useJUnitPlatform()
}

dependencies {
    testImplementation(project(":sync-core"))
    testImplementation(project(":sync-adapter-strava"))

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
}
