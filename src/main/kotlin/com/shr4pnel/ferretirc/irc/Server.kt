package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.irc.v3.Capabilities
import com.shr4pnel.ferretirc.irc.v3.CapabilityNegotiator
import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.helpers.NOPLogger
import kotlin.reflect.KClass
import kotlin.reflect.cast

class Server(
    @PublishedApi internal val msgBuffer: SharedFlow<ServerMessage>,
    @PublishedApi internal val outgoingMessages: Channel<ClientMessage>,
    private val scope: CoroutineScope,
    enableLogging: Boolean = false,
) {
    @PublishedApi
    internal val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    private val _features = MutableStateFlow<List<ISupportFeature>>(emptyList())
    val features: StateFlow<List<ISupportFeature>> = _features.asStateFlow()

    val capabilities = mutableListOf<Capabilities>()

    /** Backing field for channels storing the current state of visible channels */
    private val _channels = MutableStateFlow<List<IRCChannel>>(emptyList())
    val channels: StateFlow<List<IRCChannel>> = _channels.asStateFlow()

    private val _users = MutableStateFlow<List<User>>(emptyList())
    val users: StateFlow<List<User>> = _users.asStateFlow()

    init {
        listen()
    }

    private companion object {
        fun parseISupportFeature(msg: Numeric.RPL_ISUPPORT): List<ISupportFeature> {
            val mutableFeatures = mutableListOf<ISupportFeature>()
            msg.keypairs.forEach {
                if (it.contains("=")) {
                    val split = it.split("=")
                    val key = split.first().uppercase()
                    val value = split.last()

                    val feature = when (key) {
                        "ACCEPT" -> ISupportFeature.ACCEPT(value.toInt())
                        "AWAYLEN" -> ISupportFeature.AWAYLEN(value.toInt())
                        "BOT" -> ISupportFeature.BOT(value.single())
                        "CALLERID" -> ISupportFeature.CALLERID(value.single())
                        "CASEMAPPING" -> ISupportFeature.CASEMAPPING(value)
                        "MAXNICKLEN" -> ISupportFeature.MAXNICKLEN(value.toInt())
                        "CHARSET" -> ISupportFeature.CHARSET(value)
                        else -> null
                    }

                    if (feature != null)
                        mutableFeatures.add(feature)
                }
            }
            return mutableFeatures.toList()
        }
    }

    suspend fun fetchChannels(timeoutMillis: Long = 5000): List<IRCChannel> {
        logger.debug { "Fetching IRC channels" }
        val buffer = mutableListOf<IRCChannel>()
        msgBuffer
            .onSubscription { outgoingMessages.send(ClientMessage.List) }
            .filterIsInstance<Numeric>()
            .takeWhile { it !is Numeric.RPL_LISTEND }
            .filterIsInstance<Numeric.RPL_LIST>()
            .collect { buffer.add(IRCChannel(it.chanName, it.clientCount, it.topic)) }
        val sortedChannels = buffer.sortedBy { it.chanName }
        _channels.value = sortedChannels
        return sortedChannels
    }

    /**
     * Listen for essential server messages that require a response
     */
    private fun listen() = scope.launch {
        msgBuffer.collect { msg ->
            when (msg) {
                is Numeric.RPL_ISUPPORT -> {
                    val feats = parseISupportFeature(msg)
                    _features.value += feats
                    feats.forEach { logger.debug { "Parsed ISUPPORT: $it" } }
                }
                is ServerMessage.Ping -> {
                    val pong = ClientMessage.Pong(msg.token)
                    logger.debug { "[C->S]: Responding to server $msg with $pong" }
                    scope.launch { outgoingMessages.send(pong) }
                }
                is ServerMessage.Cap.LS -> {
                    logger.info { "[C] Received capabilities: ${msg.capabilities}" }
                    val serializedCapabilities = CapabilityNegotiator.getSupportedCapabilities(msg)
                    capabilities.addAll(serializedCapabilities)
                }
                else -> {}
            }
        }
    }

    /**
     * Fetch messages of type T until untilMessage appears in buffer
     * @param subscriptionMessage A lambda to execute before waiting for U
     * @param U The server message to wait for before returning the Set of messages
     * @param T The type of ServerMessage to fetch
     * @return A set of messages of type T in the buffer that arrive before untilMessage appears
     */
//    suspend inline fun <reified T : ServerMessage, reified U : ServerMessage> fetchMessagesOfType(
//        timeoutMillis: Long = 5000,
//        noinline subscriptionMessage: suspend () -> Unit = {},
//    ): List<T> {
//        val buffer = mutableListOf<T>()
//        withTimeoutOrNull(timeoutMillis) {
//            msgBuffer
//                .onSubscription { subscriptionMessage() }
//                .takeWhile { it !is U }
//                .filterIsInstance<T>()
//                .collect { buffer.add(it) }
//        } ?: logger.error { "Timed out while waiting to receive ${U::class}" }
//        return buffer.toList()
//    }

    fun fetchFeatures() {
    }

    suspend fun <T : ServerMessage> waitForNext(
        kClass: KClass<T>,
        predicate: (T) -> Boolean = { true },
        timeoutMillis: Long = 5000,
        onSubscribedLambda: suspend () -> Unit = {},
    ): T {
        try {
            return withTimeout(timeoutMillis) {
                msgBuffer
                    .onSubscription { onSubscribedLambda() }
                    .filter { kClass.isInstance(it) }
                    .map { kClass.cast(it) }
                    .first(predicate)
            }
        } catch (e: TimeoutCancellationException) {
            logger.error { "Timed out while waiting to receive ${kClass.simpleName} message" }
            throw e
        }
    }
}
