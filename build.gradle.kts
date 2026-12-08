import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.0"
//    id("org.jlleitschuh.gradle.ktlint") version "12.3.0"
//    id("dev.detekt") version "2.0.0-alpha.6"
    id("org.jetbrains.dokka") version "2.2.0"
    id("com.vanniktech.maven.publish") version "0.37.0"
    signing
}

group = "com.shr4pnel"
version = "0.1.5-timeouts"
val artifactid = "libferretirc"

val ktorVersion = "3.6.1"
val logbackVersion = "1.6.8"
val kotlinLoggingVersion = "8.0.7"
val testContainersVersion = "2.0.5"
val okhttpVersion = "5.5.1"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(kotlin("test"))
    testImplementation("org.testcontainers:testcontainers-junit-jupiter:$testContainersVersion")
    testImplementation("org.testcontainers:testcontainers:$testContainersVersion")
    testImplementation("com.squareup.okhttp3:okhttp-tls:$okhttpVersion")
    implementation("io.ktor:ktor-client-core:$ktorVersion")
    implementation("io.ktor:ktor-client-cio:$ktorVersion")
    implementation("io.ktor:ktor-network:$ktorVersion")
    implementation("io.ktor:ktor-network-tls:$ktorVersion")
    implementation("io.ktor:ktor-client-logging-jvm:$ktorVersion")
    implementation("io.github.oshai:kotlin-logging-jvm:$kotlinLoggingVersion")
    implementation("ch.qos.logback:logback-classic:$logbackVersion")
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        freeCompilerArgs.add("-Xjdk-release=17")
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging.showStandardStreams = true
    val logDir = layout.projectDirectory.dir("src/test/resources/logs").toString()
    systemProperty("TEST_LOG_DIR", logDir)
    systemProperty("javax.net.debug", "ssl")
    environment(
        "FERRETIRC_INSPIRCD_MODULES",
        layout.projectDirectory
            .dir("src/test/resources/")
            .asFile.absolutePath,
    )
    environment(
        "TESTCONTAINERS_RYUK_DISABLED",
        "true",
    )
}

val authHeaderValue = providers.gradleProperty("giteaAuthHeaderValue").getOrElse("")

if (authHeaderValue.isNotEmpty()) {
    publishing {
        repositories {
            maven {
                name = "gitea"
                url = uri("https://git.shr4pnel.com/api/packages/observer/maven")
                credentials(HttpHeaderCredentials::class) {
                    name = "Authorization"
                    value = "token $authHeaderValue"
                }
                authentication {
                    create<HttpHeaderAuthentication>("httpheaderauth")
                }
            }
        }
    }

    mavenPublishing {
        coordinates(group as String, artifactid, version as String)
        pom {
            name = "libferretirc"
            description = "An asynchronous IRC client library implementation written in Kotlin"
            inceptionYear = "2026"
            url = "https://git.shr4pnel.com/observer/ferretirc-client"
            licenses {
                license {
                    name = "GNU General Public License (GPL) version 3.0"
                    url = "https://www.gnu.org/licenses/gpl-3.0.txt"
                    distribution = "https://www.gnu.org/licenses/gpl-3.0.txt"
                }
            }
            developers {
                developer {
                    id = "shr4pnel"
                    name = "shr4pnel"
                    url = "https://git.shr4pnel.com/observer/"
                    email = "admin@shr4pnel.com"
                }
            }
            scm {
                url = "https://git.shr4pnel.com/observer/ferretirc-client"
                connection = "scm:git:git://git.shr4pnel.com/observer/ferretirc-client"
                developerConnection = "scm:git:ssh://tyler@git.shr4pnel.com/observer/ferretirc-client.git"
            }
        }
    }
}

signing {
    useGpgCmd()
}
