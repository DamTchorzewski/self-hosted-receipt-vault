import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    jacoco
    `jvm-test-suite`
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spotless)
    alias(libs.plugins.errorprone)
}

java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }

// Every configuration is locked (gradle.lockfile); refresh with `pnpm deps:lock`.
dependencyLocking { lockAllConfigurations() }

testing {
    suites {
        named<JvmTestSuite>("test") { useJUnitJupiter() }

        // Tests that start the application against real services (Testcontainers). `pnpm test:it`.
        register<JvmTestSuite>("integrationTest") {
            useJUnitJupiter()
            dependencies { implementation(project()) }
            targets {
                all {
                    testTask.configure {
                        shouldRunAfter(tasks.named("test"))
                        // Files of the tests stay in the build directory; the job queue looks for work every second.
                        systemProperty(
                            "ownledger.storage.path",
                            layout.buildDirectory.dir("it-blobs").get().asFile.absolutePath,
                        )
                        systemProperty("db-scheduler.polling-interval", "1s")
                    }
                }
            }
        }
    }
}

configurations.named("integrationTestImplementation") { extendsFrom(configurations.testImplementation.get()) }
configurations.named("integrationTestRuntimeOnly") { extendsFrom(configurations.testRuntimeOnly.get()) }
configurations.named("integrationTestAnnotationProcessor") {
    extendsFrom(configurations.testAnnotationProcessor.get())
}

dependencies {
    val boms = listOf(
        platform(SpringBootPlugin.BOM_COORDINATES),
        platform(libs.spring.ai.bom),
        platform(libs.spring.modulith.bom),
        platform(libs.aws.sdk.bom),
    )
    boms.forEach {
        implementation(it)
        annotationProcessor(it)
        testImplementation(it)
        testAnnotationProcessor(it)
        developmentOnly(it)
    }

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springframework.modulith:spring-modulith-starter-core")
    implementation("org.springframework.modulith:spring-modulith-starter-jdbc")
    implementation(libs.springdoc.webmvc)
    implementation(libs.jspecify)
    // Argon2id password hashes (Spring Security's Argon2PasswordEncoder needs Bouncy Castle).
    implementation(libs.bouncycastle.bcprov)
    // Documents (ADR 0007): file type detection, PDF text and rendering, JPEG decoding and photo
    // orientation (OCR runs the tesseract binary), the S3-compatible blob store, the job queue (ADR 0002).
    implementation(libs.tika.core)
    implementation(libs.pdfbox)
    implementation(libs.twelvemonkeys.jpeg)
    implementation(libs.twelvemonkeys.webp)
    implementation(libs.metadata.extractor)
    implementation("software.amazon.awssdk:s3") { exclude(group = "software.amazon.awssdk", module = "netty-nio-client") }
    implementation(libs.db.scheduler)
    // Claim and sale summaries (exports); Liberation Sans carries the Polish letters.
    implementation(libs.openpdf)
    implementation(libs.openpdf.fonts)
    implementation(libs.morfologik.polish)
    // Extraction (ADR 0008): the optional local LLM through Spring AI, built only when OLLAMA_URL is set.
    implementation("org.springframework.ai:spring-ai-client-chat")
    implementation("org.springframework.ai:spring-ai-ollama")
    runtimeOnly("org.postgresql:postgresql")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    // `pnpm dev:api` starts compose.dev.yaml (PostgreSQL, Apprise) by itself.
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
    testImplementation(libs.archunit.junit5)
    testImplementation("org.springframework.security:spring-security-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    "integrationTestImplementation"("org.springframework.boot:spring-boot-testcontainers")
    "integrationTestImplementation"("org.testcontainers:testcontainers-junit-jupiter")
    "integrationTestImplementation"("org.testcontainers:testcontainers-postgresql")

    errorprone(libs.errorprone.core)
    errorprone(libs.nullaway)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all,-processing,-serial", "-Werror"))
    options.errorprone {
        disableWarningsInGeneratedCode = true
        excludedPaths = ".*/build/generated/.*"
        check("NullAway", CheckSeverity.ERROR)
        // Packages are @NullMarked (package-info.java); NullAway checks exactly those.
        option("NullAway:OnlyNullMarked", "true")
        option("NullAway:CustomInitializerAnnotations", "org.junit.jupiter.api.BeforeEach")
        option(
            "NullAway:ExcludedFieldAnnotations",
            "org.springframework.beans.factory.annotation.Autowired,org.mockito.Mock,org.mockito.Captor",
        )
    }
}

tasks.named<JavaCompile>("compileTestJava") { options.errorprone.check("NullAway", CheckSeverity.OFF) }
tasks.named<JavaCompile>("compileIntegrationTestJava") {
    options.errorprone.check("NullAway", CheckSeverity.OFF)
}

// The web app (web/dist) is copied into the jar when the build passes -PwebDist=<path> (pnpm build, Dockerfile).
providers.gradleProperty("webDist").orNull?.let { dist ->
    tasks.processResources { from(dist) { into("static") } }
}

springBoot { buildInfo { excludes = setOf("time") } }

tasks.bootJar { archiveFileName = "ownledger.jar" }

tasks.withType<Test>().configureEach {
    jvmArgs("-XX:+EnableDynamicAgentLoading")
    // `pnpm api:contract` passes -PupdateContract to rewrite web/src/api/openapi.json (OpenApiContractIT).
    systemProperty("ownledger.updateContract", providers.gradleProperty("updateContract").isPresent)
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.jacocoTestReport {
    executionData.from(layout.buildDirectory.files("jacoco/test.exec", "jacoco/integrationTest.exec"))
    reports {
        xml.required = true
        html.required = true
    }
}

spotless {
    java {
        target("src/*/java/**/*.java")
        palantirJavaFormat(libs.versions.palantir.java.format.get()).formatJavadoc(true)
        removeUnusedImports()
        formatAnnotations()
        endWithNewline()
    }
}

// `pnpm deps:lock`: resolves every configuration and writes gradle.lockfile.
tasks.register("resolveAndLockAll") {
    notCompatibleWithConfigurationCache("resolves configurations at execution time")
    doFirst { require(gradle.startParameter.isWriteDependencyLocks) { "run with --write-locks" } }
    doLast { configurations.filter { it.isCanBeResolved }.forEach { it.resolve() } }
}
