package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.irc.IRCChannel
import com.shr4pnel.ferretirc.irc.Server
import com.shr4pnel.ferretirc.irc.User
import com.shr4pnel.ferretirc.net.Connection
import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class IrcClient(
    hostname: String,
    port: Int,
    val enableLogging: Boolean = false,
) {
    init {
        KotlinLoggingConfiguration.logStartupMessage = false
    }

//    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var server: Server
        private set

    val user = User()

    @PublishedApi
    internal val connection = Connection(hostname, port, scope, enableLogging)

    /**
     * Connect to the socket
     */
    suspend fun connect() {
        server = connection.connect()
    }

    /**
     * Send a message to the IRC server message writer
     * @param message The client message to send to the server
     */
    suspend fun queueMessage(message: ClientMessage) {
        if (!::server.isInitialized) {
            throw IllegalStateException("Attempt to call queueMessage() without a connection established to an IRC server")
        }
        server.outgoingMessages.send(message)
    }

    suspend fun join(channel: String) = queueMessage(ClientMessage.Join(channel))
    suspend fun quit(reason: String) = queueMessage(ClientMessage.Quit(reason))
    suspend fun part(channels: List<String>) = queueMessage(ClientMessage.Part(channels))
    suspend fun part(channel: String) = queueMessage(ClientMessage.Part(listOf(channel)))
    suspend fun topic(channel: String) = queueMessage(ClientMessage.Topic(channel))
    suspend fun topic(channel: IRCChannel) = topic(channel.chanName)
    suspend fun lusers() = queueMessage(ClientMessage.LUsers)
    suspend fun version() = queueMessage(ClientMessage.Version)

    suspend fun fetchChannels() = server.fetchChannels()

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
     * Return the next Server Message meeting given condition "predicate"
     * @param predicate A function to filter a message based on its parameters
     * @param T A ServerMessage inheritor
     * @return An instance of ServerMessage
     * @see com.shr4pnel.ferretirc.irc.Server.waitForNext
     * @see com.shr4pnel.ferretirc.net.messages.ServerMessage
     */
    suspend inline fun <reified T : ServerMessage> waitForNext(noinline predicate: (T) -> Boolean = { true }): T =
        server.waitForNext(T::class, predicate)

    /**
     * Queue a client message, and wait for the next server message meeting condition (predicate)
     * @param predicate A function to filter a message based on its parameters
     * @see com.shr4pnel.ferretirc.IrcClient.waitForNext
     */
    suspend inline fun <reified T : ServerMessage> queueMessageAndWaitForNext(
        message: ClientMessage,
        noinline predicate: (T) -> Boolean = { true },
    ): T = server.waitForNext(T::class, predicate) { queueMessage(message) }

    /**
     * Create a subscription to the server message buffer, after performing an action
     * @param predicate A function to filter the message buffer flow
     * @param action A function to execute after message buffer flow collection has begun
     * @see com.shr4pnel.ferretirc.IrcClient.waitForNext
     */
    suspend inline fun <reified T : ServerMessage> waitForNextMessageAfterAction(
        noinline predicate: (T) -> Boolean = { true },
        noinline action: suspend () -> Unit,
    ): T = server.waitForNext(T::class, predicate) { action() }

    suspend fun register(
        nick: String,
        realName: String? = null,
        password: String? = null,
    ) {
        val nick2 = "${nick}_"
        val nick3 = "${nick}__"
        val nick4 = "${nick}___"
        val messages =
            buildList {
                if (!password.isNullOrEmpty())
                    add(ClientMessage.Pass(password))

                add(ClientMessage.Cap.LS())
                add(ClientMessage.Nick(nick))

                if (!realName.isNullOrEmpty())
                    add(ClientMessage.User(nick, realName))
                else
                    add(ClientMessage.User(nick, nick))
                add(ClientMessage.Cap.END())
            }.toTypedArray()

        waitForNextMessageAfterAction<ServerMessage.Numeric.RPL_WELCOME> { queueMessages(*messages) }
    }
}
