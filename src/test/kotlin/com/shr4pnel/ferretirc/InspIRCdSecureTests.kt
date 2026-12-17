package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.internal.Slf4jLogger
import kotlinx.coroutines.runBlocking
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.output.Slf4jLogConsumer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName
import org.testcontainers.utility.MountableFile
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals

/**
 * InspIRCd integration tests using GNUTLS
 * This class creates a container running an instance of inspircd, and connects to it over TLS.
 * The certificate is passed to the server and connection as a trust manager
 * @author shr4pnel &lt;<a href=\"https://git.shr4pnel.com\">git.shr4pnel.com</a>&gt;
 */
@Testcontainers
class InspIRCdSecureTests {
    companion object {
        val logger = KotlinLogging.logger {}
        val underlyingLogger = (logger as? Slf4jLogger<*>)?.underlyingLogger

        lateinit var client: IrcClient
        lateinit var guestUser: IrcClient

        // todo - image version in constructor ?!
        private val inspircdImageName = DockerImageName.parse("inspircd/inspircd-docker:4.12.1")
        private val inspircdConfigPath = File("src/test/resources/inspircd-secure.conf").path
        private val inspircdConfig = MountableFile.forHostPath(inspircdConfigPath)
        private const val inspircdConfigGuestPath = "/inspircd/conf/inspircd.conf"
        private val inspircdModulesPath = File("src/test/resources/modules-secure.conf").absolutePath
        private const val inspircdModulesGuestPath = "/inspircd/conf/modules.conf"
        private val inspircdModules = MountableFile.forHostPath(inspircdModulesPath)
        private val inspircdMOTDPath = File("src/test/resources/motd.txt").absolutePath
        private val inspircdMOTD = MountableFile.forHostPath(inspircdMOTDPath)
        private const val inspircdMOTDGuestPath = "/inspircd/conf/docker.motd"
        private val inspircdHelpPath = File("src/test/resources/help.conf").absolutePath
        private val inspircdHelp = MountableFile.forHostPath(inspircdHelpPath)
        private const val inspircdHelpGuestPath = "/inspircd/conf/help.conf"

        // These environment variables are consumed by inspircd.conf, look for &.env
        private val inspircdEnvironment = mapOf(
            "FERRETIRC_INSPIRCD_MODULES" to inspircdModulesGuestPath,
            "FERRETIRC_INSPIRCD_MOTD" to inspircdMOTDGuestPath,
            "FERRETIRC_HELP" to inspircdHelpGuestPath,
            "INSP_ENABLE_DNSBL" to "no",
        )

        private val rootCert = HeldCertificate
            .Builder()
            .certificateAuthority(1)
            .build()

        private val intermediateCert = HeldCertificate
            .Builder()
            .certificateAuthority(0)
            .signedBy(rootCert)
            .build()

        private val serverCert = HeldCertificate
            .Builder()
            .addSubjectAlternativeName("localhost")
            .signedBy(intermediateCert)
            .rsa2048()
            .build()

        private val clientHandshakeCert = HandshakeCertificates
            .Builder()
            .addTrustedCertificate(rootCert.certificate)
            .build()

        private val certLocation =
            Files
                .createTempDirectory("ferretirc-inspircd-tls-test")
                .toFile()
                .also { it.deleteOnExit() }
                .absolutePath

        private val certKey = File("$certLocation/key.pem").also { it.deleteOnExit() }
        private val cert = File("$certLocation/cert.pem").also { it.deleteOnExit() }
        private const val inspircdCertGuestPath = "/inspircd/conf/cert.pem"
        private const val inspircdCertKeyGuestPath = "/inspircd/conf/key.pem"

        init {
            certKey.writeText(
                serverCert.privateKeyPkcs8Pem(),
            )
            cert.writeText(
                serverCert.certificatePem() + intermediateCert.certificatePem(),
            )
        }

        private val inspircdCertMountable = MountableFile.forHostPath(cert.absolutePath)
        private val inspircdCertKeyMountable = MountableFile.forHostPath(certKey.absolutePath)

        @Container
        val inspircdImage = GenericContainer(inspircdImageName)
            .withExposedPorts(6697)
            .withLogConsumer(Slf4jLogConsumer(underlyingLogger))
            .withCopyFileToContainer(inspircdCertMountable, inspircdCertGuestPath)
            .withCopyFileToContainer(inspircdCertKeyMountable, inspircdCertKeyGuestPath)
            .withCopyFileToContainer(inspircdModules, inspircdModulesGuestPath)
            .withCopyFileToContainer(inspircdMOTD, inspircdMOTDGuestPath)
            .withCopyFileToContainer(inspircdConfig, inspircdConfigGuestPath)
            .withCopyFileToContainer(inspircdHelp, inspircdHelpGuestPath)
            .withEnv(inspircdEnvironment)
            .waitingFor(Wait.forLogMessage(".*is now running as.*\\n", 1))
            .withCommand("-c $inspircdConfigGuestPath") // [-d]: debug, [-c]: path to config

        @JvmStatic
        @BeforeAll
        fun setup(): Unit =
            runBlocking {
                logger.info { "InspIRCd secure container is ready!" }
                val port = inspircdImage.getMappedPort(6697)
                val host = inspircdImage.host
                client = IrcClient.secureConnect(host, port, true, clientHandshakeCert.trustManager, false)
                guestUser = IrcClient.secureConnect(host, port, false, clientHandshakeCert.trustManager, false)
                client.register("shr4p", "Tyler Fullname", "password")
                val default = client.fetchChannels().first()
                client.join(default.chanName)
                guestUser.register("guest", "Guest", "password")
                guestUser.join(default.chanName)
            }

        @JvmStatic
        @AfterAll
        fun shutdown() =
            runBlocking {
                logger.info { "Killing inspIRCd server" }
                inspircdImage.close()
            }
    }

    @Test
    fun pingGetsPong() =
        runBlocking {
            val token = "ACK"
            val msg = ClientMessage.Ping(token)
            val pong = client.queueMessageAndWaitForNext<ServerMessage.Pong>(msg)
            assertEquals(token, pong.token, "Token in PING did not match PONG")
        }
}
