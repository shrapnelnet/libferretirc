package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import java.io.File
import java.io.IOException
import java.net.Socket
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * InspIRCd has better support for IRCv3 than ngIRCd
 */
@Isolated
class InspIRCdTests {
    private val logger = KotlinLogging.logger {}

    companion object {
        private val logger = KotlinLogging.logger {}
        private val stripANSIPattern = Regex("\u001B\\[[0-?]*[ -/]*[@-~]")
        lateinit var inspircd: Process
        lateinit var client: IrcClient
        lateinit var guestUser: IrcClient

        @JvmStatic
        @BeforeAll
        fun setup(): Unit =
            runBlocking {
                val logFile = File("src/test/resources/logs/inspircd.log")
                logFile.createNewFile()
                val inspircdConfigPath = File("src/test/resources/inspircd.conf").path
                val inspircdModulesPath = File("src/test/resources/modules.conf").absolutePath
                val inspircdMOTDPath = File("src/test/resources/motd.txt").absolutePath
                // [-d] debug [-F] no-Fork [-c] config path
                val inspircdSetup = ProcessBuilder("inspircd", "-dFc", inspircdConfigPath)
                inspircdSetup.environment()["FERRETIRC_INSPIRCD_MODULES"] = inspircdModulesPath
                inspircdSetup.environment()["FERRETIRC_INSPIRCD_MOTD"] = inspircdMOTDPath
                inspircd = inspircdSetup
                    .redirectErrorStream(true)
                    .redirectOutput(logFile)
                    .start()

                awaitInspircd(inspircd)
                client = IrcClient.connect("localhost", 6657, true)
                guestUser = IrcClient.connect("localhost", 6657)
                client.register("shr4p", "Tyler Fullname", "password")
                val default = client.fetchChannels().first()
                client.join(default.chanName)
                guestUser.register("guest", "Guest", "password")
                guestUser.join(default.chanName)
            }

        private suspend fun awaitInspircd(process: Process) {
            withTimeout(2.seconds) {
                while (true) {
                    check(process.isAlive) { "Inspircd quit unexpectedly early with exit value ${process.exitValue()}" }
                    try {
                        Socket("localhost", 6657)
                        break
                    } catch (_: IOException) {
                        delay(50.milliseconds)
                    }
                }
            }
        }

        @JvmStatic
        @AfterAll
        fun shutdown() =
            runBlocking {
                logger.info { "Killing inspIRCd server" }
                inspircd.destroy()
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