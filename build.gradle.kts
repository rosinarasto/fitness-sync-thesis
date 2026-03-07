plugins {
    `java-library`
    `maven-publish`
}

val springBootVersion = "3.2.5"

allprojects {
    group = "io.github.rosinarasto"
    version = "0.1.0-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "java-library")
    apply(plugin = "maven-publish")

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(17))
        }
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }

    dependencies {
        val bootBom = platform("org.springframework.boot:spring-boot-dependencies:$springBootVersion")
        add("api", bootBom)
        add("implementation", bootBom)
        add("compileOnly", bootBom)
        add("annotationProcessor", bootBom)
        add("testImplementation", bootBom)
        add("testCompileOnly", bootBom)
        add("testAnnotationProcessor", bootBom)

        // Logging API (binding provided by the consuming app, e.g. Spring Boot).
        implementation("org.slf4j:slf4j-api")

        testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    }

    publishing {
        publications {
            create<MavenPublication>("mavenJava") {
                from(components["java"])
                groupId = project.group.toString()
                artifactId = project.name
                version = project.version.toString()
            }
        }
        repositories {
            maven {
                // For local testing
                url = uri(layout.buildDirectory.dir("repo"))
            }
        }
    }
}
