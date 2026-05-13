plugins {
    application
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

application {
    mainClass.set("io.github.rosinarasto.sync.demo.DemoApplication")
}

val demoPort = providers.gradleProperty("demoPort").orElse("8080")

tasks.named<JavaExec>("run") {
    args(
        "--server.port=${demoPort.get()}",
        "--spring.application.name=fitness-sync-demo",
        "--spring.datasource.url=jdbc:h2:mem:fitness_sync_demo;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "--spring.datasource.username=sa",
        "--spring.datasource.password=",
        "--spring.datasource.driver-class-name=org.h2.Driver",
        "--spring.h2.console.enabled=false",
        "--spring.jpa.hibernate.ddl-auto=none",
        "--spring.jpa.open-in-view=false",
        "--spring.jpa.properties.hibernate.format_sql=true",
        "--spring.sql.init.mode=always",
        "--strava.clientId=demo-client",
        "--strava.clientSecret=demo-secret",
        "--sync.adapter.strava.enabled=true",
        "--sync.rate-limit.safety-buffer=1",
        "--sync.scoring.base-score=100",
        "--sync.scoring.failure-penalty=5",
        "--sync.scoring.priority-boost-multiplier=10",
        "--sync.scoring.stale-success-step=8h",
        "--sync.scoring.stale-success-cap=72h",
        "--sync.scoring.stale-success-reward-per-step=2",
        "--sync.scoring.recent-attempt-threshold=1h",
        "--sync.scoring.recent-attempt-penalty=5"
    )
}

dependencies {
    implementation(project(":sync-core"))
    implementation(project(":sync-adapter-strava"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")

    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
