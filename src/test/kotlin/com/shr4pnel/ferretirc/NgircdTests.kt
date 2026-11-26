package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.io.File
import java.io.IOException
import java.lang.ProcessBuilder
import java.net.Socket
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import com.shr4pnel.ferretirc.net.messages.ClientMessage as Message

class NgircdTests {
    private val logger = KotlinLogging.logger {}

    companion object {
        lateinit var processes: MutableList<Process>
        private val logger = KotlinLogging.logger {}
        lateinit var client: IrcClient
        lateinit var guestUser: IrcClient

        @JvmStatic
        @BeforeAll
        fun setup(): Unit =
            runBlocking {
                val logFile = File("src/test/resources/logs/ngircd.log")
                val ngircdConfigPath = javaClass.classLoader.getResource("ngircd.conf")!!.path
                logFile.createNewFile()
                processes =
                    ProcessBuilder.startPipeline(
                        listOf<ProcessBuilder>(
                            // Run IRC server in [-d] debug log mode, with [-n] no daemon, using config [-f] file at path
                            ProcessBuilder("ngircd", "-dnf", ngircdConfigPath).redirectErrorStream(true),
                            // Remove unhelpful default ngircd info [PID. relative time, GID?]
                            ProcessBuilder("sed", "-ue", "s/\\[[^][]*\\]//g"),
                            // Add relative timestamp
                            ProcessBuilder("ts", "-s", "%H:%M:%.S").redirectOutput(logFile),
                        ),
                    )
                Runtime.getRuntime().addShutdownHook(Thread {
                    processes.forEach { it.destroy() }
                })
                awaitNgircd(processes.first())
                client = IrcClient.connect("localhost", 6667, enableLogging = true)
                guestUser = IrcClient.connect("localhost", 6667)
                client.register("shr4p", "Tyler Fullname", "password")
                guestUser.register("guest", "guest", "pass")
                val default = client.fetchChannels().first()
                client.join(default.chanName)
                guestUser.join(default.chanName)
            }

        private suspend fun awaitNgircd(process: Process) {
            withTimeout(2.seconds) {
                while (true) {
                    check(process.isAlive) { "Ngircd quit unexpectedly early with exit value ${process.exitValue()}" }
                    try {
                        Socket("localhost", 6667)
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
                logger.info { "Closing server." }
                processes.forEach { it.destroy() }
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
