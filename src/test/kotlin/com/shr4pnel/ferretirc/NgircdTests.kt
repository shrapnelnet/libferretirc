package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.internal.Slf4jLogger
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.output.Slf4jLogConsumer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName
import org.testcontainers.utility.MountableFile
import java.io.File
import kotlin.test.assertEquals
import com.shr4pnel.ferretirc.net.messages.ClientMessage as Message

@Testcontainers
class NgircdTests {
    private val logger = KotlinLogging.logger {}

    companion object {
        private val logger = KotlinLogging.logger {}
        private val underlyingLogger = (logger as? Slf4jLogger<*>)?.underlyingLogger
        lateinit var client: IrcClient
        lateinit var guestUser: IrcClient

        private val ngircdImageName = DockerImageName.parse("linuxserver/ngircd:version-27-r1")
        private val ngircdConfigPath = File("src/test/resources/ngircd.conf").absolutePath
        private val ngircdConfig = MountableFile.forHostPath(ngircdConfigPath)
        private const val ngircdConfigGuestPath = "/config/ngircd.conf"

        @Container
        val ngircdImage = GenericContainer(ngircdImageName)
            .withExposedPorts(6667)
            .withLogConsumer(Slf4jLogConsumer(underlyingLogger))
            .withCopyFileToContainer(ngircdConfig, ngircdConfigGuestPath)

        @JvmStatic
        @BeforeAll
        fun setup(): Unit =
            runBlocking {
                val port = ngircdImage.getMappedPort(6667)
                val host = ngircdImage.host
                client = IrcClient.connect(host, port, enableLogging = true)
                guestUser = IrcClient.connect(host, port)
                client.register("shr4p", "Tyler Fullname")
                guestUser.register("guest", "guest")
                val default = client.fetchChannels().first()
                client.join(default.chanName)
                guestUser.join(default.chanName)
            }

        @JvmStatic
        @AfterAll
        fun shutdown() =
            runBlocking {
                logger.info { "Closing server." }
            }
    }

    @Test
    fun pingGetsPong() =
        runBlocking {
            val token = "ACK"
            val msg = Message.Ping(token)
            val pong = client.queueMessageAndWaitForNext<ServerMessage.Pong>(msg)
            assertEquals(token, pong.token, "Token in PING did not match PONG")
        }

    @Test
    fun oper() =
        runBlocking {
            val mode = client.queueMessageAndWaitForNext<ServerMessage.Mode>(Message.Oper("shr4p", "password"))
            assertEquals("shr4p", mode.operatorName, "Received incorrect operator name in MODE")
            assertEquals("+o", mode.pMask, "Received unexpected mask in MODE")
            logger.info { "Received MODE with mask ${mode.pMask}" }
        }

    @Test
    fun listChannels() = runBlocking {
        assert(
            client.server.channels.value.isNotEmpty(),
        )
    }

    @Test
    fun messageLands() =
        runBlocking {
            val channels = client.server.channels.value
            val message = Message.PrivMsg(channels.first(), "bring me to life")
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
            val channel = client.fetchChannels().first()
            val max = 100

            val messages = mutableListOf<Message.PrivMsg>()
            val receivedMessages = mutableListOf<ServerMessage.PrivMsg>()

            for (i in 1..max) messages.add(Message.PrivMsg(channel, "$i: bring me to life"))

            for (i in 0..<max) {
                val msg = client.waitForNextMessageAfterAction<ServerMessage.PrivMsg> {
                    guestUser.queueMessage(messages[i])
                }
                receivedMessages.add(msg)
            }
            for (i in 0..<max) assertEquals(messages[i].message, receivedMessages[i].message)
        }

    @Test
    fun topicIsCorrect() = runBlocking {
        val channel = client.fetchChannels().first()
        val res = client.waitForNextMessageAfterAction<ServerMessage.Numeric.RPL_TOPIC> {
            client.topic(channel)
        }
        assertEquals("Awesome bloody channel topic", res.topic)
    }

    @Test
    fun lUsersParseTest() = runBlocking {
        val res = client.queueMessageAndWaitForNext<ServerMessage.Numeric.RPL_LOCALUSERS>(Message.LUsers)
        assertEquals(2, res.connClients)
    }
}
