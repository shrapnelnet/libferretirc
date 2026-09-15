package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.takeWhile
import org.slf4j.helpers.NOPLogger
import kotlin.reflect.KClass
import kotlin.reflect.cast

class Server(
    private val msgBuffer: SharedFlow<ServerMessage>,
    private val outgoingMessages: Channel<ClientMessage>,
    enableLogging: Boolean = false,
) {
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    lateinit var features: ISupportFeatures
        private set

    var channels: Set<IRCChannel> = setOf()
        private set

    val users = mutableListOf<User>()

    suspend fun fetchChannels(): Set<IRCChannel> {
        logger.debug { "Fetching IRC channels" }
        val buffer = mutableSetOf<IRCChannel>()
        msgBuffer
            .onSubscription { outgoingMessages.send(ClientMessage.List()) }
            .filterIsInstance<ServerMessage.Numeric>()
            .takeWhile { it !is ServerMessage.Numeric.RPL_LISTEND }
            .filterIsInstance<ServerMessage.Numeric.RPL_LIST>()
            .collect { buffer.add(IRCChannel(it.chanName, it.clientCount, it.topic)) }
        channels = buffer.toSortedSet(compareBy { it.chanName })
        return channels
    }

    fun fetchFeatures() {
    }

    suspend fun <T : ServerMessage> waitForNext(
        kClass: KClass<T>,
        predicate: (T) -> Boolean = { true },
        onSuscribedLambda: suspend () -> Unit = {},
    ): T =
        msgBuffer
            .onSubscription { onSuscribedLambda() }
            .filter { kClass.isInstance(it) }
            .map { kClass.cast(it) }
            .first(predicate)
}
