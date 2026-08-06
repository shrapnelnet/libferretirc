import org.gradle.kotlin.dsl.provideDelegate

plugins {
    kotlin("jvm") version "2.4.0"
}

group = "com.shr4pnel"
version = "1.0-SNAPSHOT"
val ktor_version = "3.5.2"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(kotlin("test"))
    implementation ("io.ktor:ktor-client-core:${ktor_version}")
    implementation("io.ktor:ktor-client-cio:${ktor_version}")
    implementation("io.ktor:ktor-network:${ktor_version}")
    implementation("io.ktor:ktor-network-tls:${ktor_version}")
}



kotlin {
    jvmToolchain(23)
}

tasks.test {
    useJUnitPlatform()
}