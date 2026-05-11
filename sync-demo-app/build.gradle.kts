plugins {
    application
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

application {
    mainClass.set("io.github.rosinarasto.sync.demo.DemoApplication")
}

dependencies {
    implementation(project(":sync-core"))
    implementation(project(":sync-adapter-strava"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")

    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
