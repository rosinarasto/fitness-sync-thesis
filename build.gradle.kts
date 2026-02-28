plugins {
    `java-library` // optional, for root project, mainly needed in subprojects
    `maven-publish` // for publishing artifacts
}

allprojects {
    group = "io.github.rosinarasto" // your GitHub username / Maven group
    version = "0.1.0-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "java-library")
    apply(plugin = "maven-publish")

    java {
        // Target Java 17 or your desired version
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(17))
        }
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }

    dependencies {
        // Gradle 9+ requires the JUnit Platform Launcher to be present on the *test runtime* classpath
        // when using `useJUnitPlatform()`.
        // Version is aligned transitively via the `org.junit:junit-bom` brought by junit-jupiter.
        testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    }

    publishing {
        publications {
            create<MavenPublication>("mavenJava") {
                from(components["java"])
                groupId = project.group.toString()
                artifactId = project.name // artifactId defaults to module folder name
                version = project.version.toString()
            }
        }
        repositories {
            maven {
                // For local testing
                url = uri("${buildDir}/repo")
            }
        }
    }
}
