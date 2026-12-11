package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.irc.v3.Capabilities
import com.shr4pnel.ferretirc.irc.v3.CapabilityNegotiator
import com.shr4pnel.ferretirc.net.MessageReader
import com.shr4pnel.ferretirc.net.MessageWriter
import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.network.sockets.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import org.slf4j.helpers.NOPLogger
import kotlin.reflect.KClass
import kotlin.reflect.cast

class Server(
    socket: Socket,
    private val scope: CoroutineScope,
    enableLogging: Boolean = false,
) {
    @PublishedApi
    internal val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    private val _features = MutableStateFlow<List<ISupportFeature>>(emptyList())
    val features: StateFlow<List<ISupportFeature>> = _features.asStateFlow()

    private val _capabilities = Channel<Capabilities>()
    val capabilities = _capabilities.receiveAsFlow()

    /** Backing field for channels storing the current state of visible channels */
    private val _channels = MutableStateFlow<List<IRCChannel>>(emptyList())
    val channels: StateFlow<List<IRCChannel>> = _channels.asStateFlow()

    private val _users = MutableStateFlow<List<User>>(emptyList())
    val users: StateFlow<List<User>> = _users.asStateFlow()

    private val reader = MessageReader(socket.openReadChannel(), scope, enableLogging)
    private val writer = MessageWriter(socket.openWriteChannel(true), scope, enableLogging)

    init {
        reader.start()
        writer.start()
    }

    val msgBuffer: SharedFlow<ServerMessage> = reader.sharedMessageBuffer
    val outgoingMessages: Channel<ClientMessage> = writer.outgoingMessages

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
    private fun listen() = scope.launch(start = CoroutineStart.UNDISPATCHED) {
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
                    logger.info { "[C] Capabilities advertised: ${msg.capabilities}" }
                    CapabilityNegotiator.getSupportedCapabilities(msg).forEach {
                        _capabilities.send(it)
                    }
                    if (!msg.moreCapabilitiesToParse)
                        _capabilities.close()
                }
                is ServerMessage.Cap.NEW -> {
                    logger.info { "[S->C] New capabilities advertised: ${msg.capabilities}" }
                    val newCaps = buildString { CapabilityNegotiator.getNewCapabilities(msg).forEach { append("$it ") } }
                    if (newCaps.isEmpty())
                        return@collect
                    outgoingMessages.send(ClientMessage.Cap.REQ(newCaps))
                }
                is ServerMessage.Cap.DEL -> {
                    logger.warn { "NOOP: Server requested deletion of capabilities: ${msg.deletedCap}" }
                }
                else -> {}
            }
        }
    }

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
                    .onSubscription { onSubscribedLambda() } // this is usually a call to queueMessage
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
