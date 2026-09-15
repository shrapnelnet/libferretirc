plugins {
    kotlin("jvm") version "2.4.0"
    id("org.jlleitschuh.gradle.ktlint") version "12.3.0"
    id("dev.detekt") version "2.0.0-alpha.6"
    id("org.jetbrains.dokka") version "2.2.0"
}

group = "com.shr4pnel"
version = "0.1.0"
val ktorVersion = "3.5.2"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    implementation("io.ktor:ktor-client-core:$ktorVersion")
    implementation("io.ktor:ktor-client-cio:$ktorVersion")
    implementation("io.ktor:ktor-network:$ktorVersion")
    implementation("io.ktor:ktor-network-tls:$ktorVersion")
    implementation("io.github.oshai:kotlin-logging-jvm:8.0.4")
    implementation("ch.qos.logback:logback-classic:1.6.3")
    testImplementation("org.jline:jansi-core:4.4.3")
}

kotlin {
    jvmToolchain(23)
}

tasks.test {
    useJUnitPlatform()
    val logDir = layout.projectDirectory.dir("src/test/resources/logs").toString()
    systemProperty("TEST_LOG_DIR", logDir)
}
