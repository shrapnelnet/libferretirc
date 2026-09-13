package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.irc.Server
import com.shr4pnel.ferretirc.irc.util.Helpers
import com.shr4pnel.ferretirc.net.Connection
import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class IrcClient(hostname: String, port: Int, enableLogging: Boolean = true) {
    init {
        KotlinLoggingConfiguration.logStartupMessage = false
        Helpers.enableLogging = enableLogging
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var server: Server

    @PublishedApi
    internal val connection = Connection(hostname, port, scope)

    /**
     * Connect to the socket
     */
    suspend fun connect() {
        server = connection.connect()
    }

    /**
     * Send a message to the IRC server writer
     * This is asynchronous and ordered
     * @param message The client message to send to the server
     */
    suspend fun queueMessage(message: ClientMessage) {
        connection.writer.outgoingMessages.send(message)
    }

    /**
     * Send a message to the IRC server writer
     * This is asynchronous and ordered
     * @param messages The client messages to send to the server
     */
    suspend fun queueMessages(vararg messages: ClientMessage) {
        messages.forEach {
            connection.writer.outgoingMessages.send(it)
        }
    }

    /**
     * Close the coroutine scope controlling listeners, readers, writers etc
     */
    fun close() {
        scope.cancel()
    }

    /**
     * Return the next Server Message meeting condition
     * @param predicate A function to filter a message based on its parameters
     */
    suspend inline fun <reified T : ServerMessage> waitForNext(noinline predicate: (T) -> Boolean = { true }): T =
        connection.reader.waitForNext(T::class, predicate)

    suspend fun register(
        nick: String,
        realName: String? = null,
        password: String? = null,
    ) {
        val messages =
            buildList {
                if (!password.isNullOrEmpty()) add(ClientMessage.Pass(password))
                add(ClientMessage.Cap.LS())
                add(ClientMessage.Nick(nick))
                if (!realName.isNullOrEmpty()) {
                    add(ClientMessage.User(nick, realName))
                } else {
                    add(ClientMessage.User(nick, nick))
                }
                add(ClientMessage.Cap.END())
            }
        queueMessages(*messages.toTypedArray())
    }
}
