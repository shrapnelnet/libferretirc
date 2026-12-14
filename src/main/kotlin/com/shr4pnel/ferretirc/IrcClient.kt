package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.irc.ClientMessageResponseException
import com.shr4pnel.ferretirc.irc.ClientMessageTimeoutException
import com.shr4pnel.ferretirc.irc.IRCChannel
import com.shr4pnel.ferretirc.irc.Server
import com.shr4pnel.ferretirc.irc.User
import com.shr4pnel.ferretirc.net.Connection
import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toSet
import org.slf4j.helpers.NOPLogger
import javax.net.ssl.X509TrustManager

class IrcClient private constructor(
    val server: Server,
    val scope: CoroutineScope,
    enableLogging: Boolean
) {
    companion object Factory {
        /**
         * Create an IRC client and connect over plaintext
         * @param hostname Server hostname e.g. example.com
         * @param port Server port, e.g. 6697
         * @param enableLogging should logs be created?
         * @return A connected and JOINed insecure IRC client
         */
        suspend fun connect(
            hostname: String,
            port: Int,
            enableLogging: Boolean = false,
            rateLimit: Boolean = true,
        ): IrcClient {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val server = Connection(hostname, port, scope, enableLogging).connect(rateLimit = rateLimit)
            return IrcClient(server, scope, enableLogging)
        }

        /**
         * Create an IRC client and connect over TLS
         * @param hostname Server hostname e.g. example.com
         * @param port Server port, e.g. 6697
         * @param enableLogging should logs be created?
         * @param trustManager An optional trust manager used to inject trusted certificates used for tests
         * @return A connected and JOINed secure IRC client
         */
        suspend fun secureConnect(
            hostname: String,
            port: Int,
            enableLogging: Boolean = false,
            trustManager: X509TrustManager? = null,
            rateLimit: Boolean = true,
        ): IrcClient {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val server =
                Connection(hostname, port, scope, enableLogging, secure = true).connect(trustManager, rateLimit)
            return IrcClient(server, scope, enableLogging)
        }
    }

    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)
    val user = User()

    /**
     * Send a message to the IRC server message writer
     * @param message The client message to send to the server
     */
    suspend fun queueMessage(message: ClientMessage) = server.outgoingMessages.send(message)
    suspend fun join(channel: String) = queueMessage(ClientMessage.Join(channel))
    suspend fun quit(reason: String) = queueMessage(ClientMessage.Quit(reason))
    suspend fun part(channels: List<String>, reason: String = "") = queueMessage(ClientMessage.Part(channels, reason))
    suspend fun part(channel: String, reason: String = "") = queueMessage(ClientMessage.Part(listOf(channel), reason))
    suspend fun topic(channel: String) = queueMessage(ClientMessage.Topic(channel))
    suspend fun topic(channel: IRCChannel) = topic(channel.chanName)
    suspend fun lusers() = queueMessage(ClientMessage.LUsers)
    suspend fun version() = queueMessage(ClientMessage.Version)
    suspend fun fetchChannels() = server.fetchChannels()
    suspend fun time(server: String?) = queueMessage(ClientMessage.Time(server))
    suspend fun help(topic: String?) = queueMessage(ClientMessage.Help(topic))
    suspend fun info() = queueMessage(ClientMessage.Info)

    /**
     * Send a message to the IRC server writer
     * This is asynchronous and ordered
     * @param messages The client messages to send to the server
     */
    suspend fun queueMessages(vararg messages: ClientMessage) {
        messages.forEach {
            server.outgoingMessages.send(it)
        }
    }

    /**
     * Close the coroutine scope controlling listeners, readers, writers etc
     */
    fun close() {
        scope.cancel()
    }

    /**
     * Queue a client message, and wait for the next server message of type T
     * @throws ClientMessageResponseException If a related ERR is received instead of the expected response
     * @throws ClientMessageTimeoutException If no message of type T or a related error appears in the flow past the specified timeoutmillis
     */
    suspend inline fun <reified T : ServerMessage> queueMessageAndWaitForNext(
        message: ClientMessage,
        timeoutMillis: Long = 5000,
    ): T = server.waitForNextOrError(T::class, message, timeoutMillis).getOrThrow()

    /**
     * Create a subscription to the server message buffer, after performing an action.
     *
     * This does not catch error numerics - use queueMessageAndWaitForNext for that
     * @param predicate A function to filter the message buffer flow
     * @param action A function to execute after message buffer flow collection has begun
     * @throws ClientMessageTimeoutException If T didn't appear in the flow during the specified timeout
     */
    suspend inline fun <reified T : ServerMessage> waitForNextMessageAfterAction(
        noinline predicate: (T) -> Boolean = { true },
        timeoutMillis: Long = 5000,
        noinline action: suspend () -> Unit,
    ): T = server.waitForNext(T::class, predicate, timeoutMillis) { action() }.getOrThrow()

    // todo - capability negotiation here

    /**
     * Register to an IRC server, blocking until RPL WELCOME is received
     * @throws TimeoutCancellationException on failing to register
     */
    suspend fun register(
        nick: String,
        realName: String? = null,
        password: String? = null,
    ) {
        val nick2 = "${nick}_"
        val nick3 = "${nick}__"
        val nick4 = "${nick}___"
        if (!password.isNullOrEmpty())
            queueMessage(ClientMessage.Pass(password))

        try {
            // Slow servers can take a long time to respond with their capabilities and need more lenient timeouts.
            queueMessageAndWaitForNext<ServerMessage.Cap.LS>(
                ClientMessage.Cap.LS(),
                timeoutMillis = 15000,
            )
            queueMessage(ClientMessage.Nick(nick))
        } catch (_: ClientMessageTimeoutException) {
            logger.info { "Timed out during registration whilst waiting for server capabilities, assuming no support" }
            queueMessage(ClientMessage.Nick(nick))
            if (!realName.isNullOrEmpty())
                queueMessageAndWaitForNext<ServerMessage.Numeric.RPL_WELCOME>(
                    ClientMessage.User(nick, realName),
                )
            else
                queueMessageAndWaitForNext<ServerMessage.Numeric.RPL_WELCOME>(
                    ClientMessage.User(nick, nick),
                )
            return
        }

        if (!realName.isNullOrEmpty())
            queueMessage(ClientMessage.User(nick, realName))
        else
            queueMessage(ClientMessage.User(nick, nick))
        val capabilities = server.capabilities.toSet()
        val capabilityString = buildString {
            for (cap in capabilities) {
                append("${cap.name} ")
            }
        }
        queueMessageAndWaitForNext<ServerMessage.Cap.ACK>(
            ClientMessage.Cap.REQ(capabilityString),
        )
        queueMessageAndWaitForNext<ServerMessage.Numeric.RPL_WELCOME>(
            ClientMessage.Cap.END(),
        )
    }
}
