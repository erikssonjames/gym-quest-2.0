import org.apache.tools.ant.filters.ReplaceTokens

plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.heroweight"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

val springModulithVersion = "2.2.0"
val shedlockVersion = "7.12.0"
val springdocVersion = "3.2.1"
val awsSdkVersion = "2.59.11"
val s3MockVersion = "5.2.3"
val sentryVersion = "8.66.0"
val anthropicVersion = "3.25.0"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Metrics in the format Prometheus reads, at /actuator/prometheus.
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springframework.modulith:spring-modulith-starter-core")
    // The outbox: events between modules are stored with the transaction that publishes them.
    implementation("org.springframework.modulith:spring-modulith-starter-jdbc")
    implementation("net.javacrumbs.shedlock:shedlock-spring:$shedlockVersion")
    implementation("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:$shedlockVersion")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-api:$springdocVersion")
    // The object store for videos: Cloudflare R2, which speaks the S3 API.
    implementation(platform("software.amazon.awssdk:bom:$awsSdkVersion"))
    implementation("software.amazon.awssdk:s3") {
        // The service uses the blocking client only.
        exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
    }
    // Error reports to GlitchTip, which speaks Sentry's protocol. Every line logged at ERROR becomes
    // one, with the log keys as tags. Nothing is sent while SENTRY_DSN is empty.
    implementation(platform("io.sentry:sentry-bom:$sentryVersion"))
    implementation("io.sentry:sentry-spring-boot-4")
    implementation("io.sentry:sentry-logback")
    // Claude, which builds workouts (the coach module). Nothing is sent while ANTHROPIC_API_KEY is empty.
    implementation("com.anthropic:anthropic-java:$anthropicVersion")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    // Stands in for R2 in tests, as it does in docker compose.
    testImplementation("com.adobe.testing:s3mock-testcontainers:$s3MockVersion")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.modulith:spring-modulith-bom:$springModulithVersion")
    }
}

// The commit a build was made from: CI passes GIT_COMMIT, local builds ask git.
fun gitCommit(): String {
    System.getenv("GIT_COMMIT")?.takeIf { it.isNotBlank() }?.let { return it.take(7) }
    return try {
        val out = providers.exec {
            commandLine("git", "rev-parse", "--short=7", "HEAD")
            isIgnoreExitValue = true
        }.standardOutput.asText.get().trim()
        if (out.matches(Regex("[0-9a-f]{7,}"))) out else "unknown"
    } catch (e: Exception) {
        "unknown"
    }
}

// application.yaml carries @version@ and @commit@, so the running service always knows its own build.
tasks.processResources {
    val tokens = mapOf("version" to project.version.toString(), "commit" to gitCommit())
    inputs.properties(tokens)
    filesMatching("application.yaml") {
        filter<ReplaceTokens>("tokens" to tokens)
    }
}

tasks.bootRun {
    systemProperty("spring.profiles.active", "local")
}

tasks.test {
    useJUnitPlatform()

    // The API contract is committed at api/openapi.json and the mobile client is generated from it.
    // The build fails when the code and that file disagree; -PupdateOpenApi rewrites the file.
    val snapshot = rootProject.file("../api/openapi.json")
    val update = providers.gradleProperty("updateOpenApi").isPresent
    systemProperty("openapi.snapshot", snapshot.absolutePath)
    systemProperty("openapi.update", update)
    inputs.files(snapshot).optional()
    if (update) outputs.upToDateWhen { false }
}

// Plays made-up players through the XP rules and the level curve and prints where they end up.
// Without arguments it plays the rules the game ships with; -Prules=a.json,b.json compares others.
tasks.register<JavaExec>("simulateProgression") {
    group = "verification"
    description = "Plays made-up players through the progression rules."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "com.heroweight.progression.simulator.BalanceSimulator"
    args(
        providers.gradleProperty("rules").map { it.split(",") }
            .getOrElse(listOf("src/test/resources/progression/rules.json"))
    )
}

// Sends the written requests of src/test/resources/coach/trial-requests.json to Claude, once for each
// model, and writes a report to build/coach-trial. It costs money: ANTHROPIC_API_KEY, with a spend limit.
// -Pmodels=a,b and -Peffort=low|medium|high choose what is compared.
tasks.register<JavaExec>("coachTrial") {
    group = "verification"
    description = "Compares models on the written requests for workouts built with AI."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "com.heroweight.coach.draft.CoachTrial"
    args(
        "src/test/resources/coach/trial-requests.json",
        providers.gradleProperty("models").getOrElse("claude-opus-5-5,claude-sonnet-5-5"),
        providers.gradleProperty("effort").getOrElse("low"),
        layout.buildDirectory.dir("coach-trial").get().asFile.path
    )
}

// Puts the prepared players of the user test (docs/user-test.md) into a database of their own on
// this computer. Run it before every sitting: what the players are short of is different every day.
tasks.register<JavaExec>("preparePlayers") {
    group = "application"
    description = "Prepares the players of the user test in the local database heroweight_user_test."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "com.heroweight.usertest.PreparePlayers"
}
