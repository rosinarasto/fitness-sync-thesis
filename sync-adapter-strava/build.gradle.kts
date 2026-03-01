import org.gradle.api.tasks.testing.logging.TestExceptionFormat

val springVersion = "3.0.4"

plugins {
    id("java-library")
}

repositories {
    mavenLocal()
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        exceptionFormat = TestExceptionFormat.FULL
    }
}

dependencies {
    implementation(project(":sync-core"))

    // Spring Boot autoconfiguration support (for @AutoConfiguration)
    compileOnly("org.springframework.boot:spring-boot-autoconfigure:3.2.5")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor:3.2.5")

    // Keep strava-sync-adapter “portable”: depend on Spring APIs but not on Boot plugin.
    api("org.springframework:spring-context:6.0.6")
    api("org.springframework:spring-tx:6.0.6")
    api("org.springframework.data:spring-data-jpa:3.0.4")

    api("jakarta.persistence:jakarta.persistence-api:3.1.0")
    api("jakarta.validation:jakarta.validation-api:3.0.2")

    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.18.3")
    implementation("org.springframework.boot:spring-boot-starter-web:${springVersion}")

    // MapStruct (compile-time mapper generation)
    implementation("org.mapstruct:mapstruct:1.6.3")
    annotationProcessor("org.mapstruct:mapstruct-processor:1.6.3")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testImplementation("org.mockito:mockito-core:5.11.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.11.0")
}

