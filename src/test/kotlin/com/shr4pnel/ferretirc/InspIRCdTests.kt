package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.internal.Slf4jLogger
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.output.Slf4jLogConsumer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName
import org.testcontainers.utility.MountableFile
import java.io.File
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * Integration tests against the inspircd IRC server
 */
@Isolated
@Testcontainers
class InspIRCdTests {
    companion object {
        val logger = KotlinLogging.logger {}
        val underlyingLogger = (logger as? Slf4jLogger<*>)?.underlyingLogger

        private val stripANSIPattern = Regex("\u001B\\[[0-?]*[ -/]*[@-~]")
        lateinit var client: IrcClient
        lateinit var guestUser: IrcClient

        private val inspircdImageName = DockerImageName.parse("inspircd/inspircd-docker:4.12.1")
        private val inspircdConfigPath = File("src/test/resources/inspircd.conf").path
        private val inspircdConfig = MountableFile.forHostPath(inspircdConfigPath)
        private const val inspircdConfigGuestPath = "/inspircd/conf/inspircd.conf"
        private val inspircdModulesPath = File("src/test/resources/modules.conf").absolutePath
        private const val inspircdModulesGuestPath = "/inspircd/conf/modules.conf"
        private val inspircdModules = MountableFile.forHostPath(inspircdModulesPath)
        private val inspircdMOTDPath = File("src/test/resources/motd.txt").absolutePath
        private val inspircdMOTD = MountableFile.forHostPath(inspircdMOTDPath)
        private const val inspircdMOTDGuestPath = "/inspircd/conf/docker.motd"

        // These environment variables are consumed by inspircd.conf, look for &.env
        private val inspircdEnvironment = mapOf(
            "FERRETIRC_INSPIRCD_MODULES" to inspircdModulesGuestPath,
            "FERRETIRC_INSPIRCD_MOTD" to inspircdMOTDGuestPath,
            "INSP_ENABLE_DNSBL" to "no",
        )

        @Container
        val inspircdImage = GenericContainer(inspircdImageName)
            .withExposedPorts(6657)
            .withLogConsumer(Slf4jLogConsumer(underlyingLogger))
            .withCopyFileToContainer(inspircdModules, inspircdModulesGuestPath)
            .withCopyFileToContainer(inspircdMOTD, inspircdMOTDGuestPath)
            .withCopyFileToContainer(inspircdConfig, inspircdConfigGuestPath)
            .withEnv(inspircdEnvironment)
            .waitingFor(Wait.forLogMessage(".*is now running as.*\\n", 1)) // todo - more robust health check here
            .withCommand("-c $inspircdConfigGuestPath") // [-d]: debug, [-c]: path to config

        @JvmStatic
        @BeforeAll
        fun setup(): Unit =
            runBlocking {
                logger.info { "InspIRCd container is ready!" }
//                val logFile = File("src/test/resources/logs/inspircd.log")
//                logFile.createNewFile()
                val port = inspircdImage.getMappedPort(6657)
                val host = inspircdImage.host
                client = IrcClient.connect(host, port, true)
                guestUser = IrcClient.connect(host, port)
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
                val log = File("src/test/resources/logs/inspircd.log")
                val cleanedLog = log.readText().replace(stripANSIPattern, "")
                log.writeText(cleanedLog)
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

    @Test
    fun isActuallyInspircd() = runBlocking {
        val host = client.waitForNextMessageAfterAction<ServerMessage.Numeric.RPL_VERSION> {
            client.version()
        }
        assertContains(host.message.lowercase(), "inspircd")
        logger.info { "Running on host: $host" }
    }

    @Test
    fun messageLands() =
        runBlocking {
            val channels = client.server.channels.value
            val message = ClientMessage.PrivMsg(channels.first(), "bring me to life")
            val receivedMessage = client.waitForNextMessageAfterAction<ServerMessage.PrivMsg> {
                guestUser.queueMessage(message)
            }
            logger.debug { "Message: $message, Received: $receivedMessage" }
            assertEquals(message.message, receivedMessage.message)
            assertEquals(message.target.chanName, receivedMessage.targets.first())
        }

    @Test
    fun manyMessagesPreserveOrder() =
        runBlocking {
            val channel = client.server.channels.value.first()
            val max = 100

            val messages = mutableListOf<ClientMessage.PrivMsg>()
            val receivedMessages = mutableListOf<ServerMessage.PrivMsg>()

            for (i in 1..max) messages.add(ClientMessage.PrivMsg(channel, "$i: bring me to life"))

            for (i in 0..<max) {
                val msg = client.waitForNextMessageAfterAction<ServerMessage.PrivMsg> {
                    guestUser.queueMessage(messages[i])
                }
                receivedMessages.add(msg)
            }
            for (i in 0..<max) assertEquals(messages[i].message, receivedMessages[i].message)
        }

    @Test
    fun lUsersParseTest() = runBlocking {
        val res = client.queueMessageAndWaitForNext<ServerMessage.Numeric.RPL_LOCALUSERS>(ClientMessage.LUsers)
        assertEquals(2, res.connClients)
    }
}
