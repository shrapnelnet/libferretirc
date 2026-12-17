package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.irc.v3.Capability
import com.shr4pnel.ferretirc.irc.v3.CapabilityNegotiator
import com.shr4pnel.ferretirc.net.MessageReader
import com.shr4pnel.ferretirc.net.MessageWriter
import com.shr4pnel.ferretirc.net.messages.ClientMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric
import io.github.oshai.kotlinlogging.KLogger
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.network.sockets.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import org.slf4j.helpers.NOPLogger
import kotlin.reflect.KClass
import kotlin.reflect.cast

public class Server(
    socket: Socket,
    private val scope: CoroutineScope,
    enableLogging: Boolean = false,
    rateLimit: Boolean,
) {
    @PublishedApi
    internal val logger: KLogger = if (enableLogging)
        KotlinLogging.logger {}
    else
        KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    private val _features = MutableStateFlow<List<ISupportFeature>>(emptyList())
    public val features: StateFlow<List<ISupportFeature>> = _features.asStateFlow()

    private val _capabilities = Channel<Capability>()
    public val capabilities: Flow<Capability> = _capabilities.receiveAsFlow()

    /** Backing field for channels storing the current state of visible channels */
    private val _channels = MutableStateFlow<List<IRCChannel>>(emptyList())
    public val channels: StateFlow<List<IRCChannel>> = _channels.asStateFlow()

    // todo - implement properly!
//    private val _users = MutableStateFlow<List<User>>(emptyList())
//    val users: StateFlow<List<User>> = _users.asStateFlow()

    private val reader = MessageReader(socket.openReadChannel(), scope, enableLogging)
    private val writer = MessageWriter(socket.openWriteChannel(true), scope, enableLogging, rateLimit)

    init {
        reader.start()
        writer.start()
    }

    internal val msgBuffer: SharedFlow<ServerMessage> = reader.sharedMessageBuffer
    internal val outgoingMessages: Channel<ClientMessage> = writer.outgoingMessages

    init {
        listen()
    }

    internal suspend fun fetchChannels(timeoutMillis: Long = 5000): List<IRCChannel> {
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
                    val feats = ISupportFeature.iSupportMessageAsFeatureSet(msg)
                    _features.value += feats
                    feats.forEach { logger.debug { "Parsed ISUPPORT: $it" } }
                }
                is ServerMessage.Ping -> {
                    val pong = ClientMessage.Pong(msg.token)
                    logger.debug { "[C->S]: Responding to server $msg with $pong" }
                    scope.launch { outgoingMessages.send(pong) }
                }
                is ServerMessage.Cap.LS -> {
                    logger.info { "[S->C] Capability advertised: ${msg.capabilities}" }
                    CapabilityNegotiator.getSupportedCapabilities(msg).forEach {
                        _capabilities.send(it)
                    }
                    if (!msg.multiline)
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

    /**
     * todo - i dont want this to be public so a better solution is needed for tests waiting for PRIVMSG
     * todo - from other users
     * @throws ClientMessageTimeoutException If no matching server message is found in the flow before timeout
     */
    public suspend fun <T : ServerMessage> waitForNext(
        incomingMessageClass: KClass<T>,
        predicate: (T) -> Boolean = { true },
        timeoutMillis: Long = 5000,
        onSubscribedLambda: suspend () -> Unit = {},
    ): Result<T> {
        try {
            return withTimeout(timeoutMillis) {
                Result.success(
                    msgBuffer
                        .onSubscription { onSubscribedLambda() } // this is usually a call to queueMessage
                        .filter { incomingMessageClass.isInstance(it) }
                        .map { incomingMessageClass.cast(it) }
                        .first(predicate),
                )
            }
        } catch (e: TimeoutCancellationException) {
            logger.error { "Timed out while waiting to receive ${incomingMessageClass.simpleName} message after $timeoutMillis ms" }
            return Result.failure(ClientMessageTimeoutException(e))
        }
    }

    /**
     * Return the next server message matching T after dispatching outgoingMessage
     * @param T The type of message to wait for
     * @param incomingMessageClass The class of the message to wait for
     * @param outgoingMessage The message to dispatch before waiting for incomingMessageClass/T
     */
    public suspend fun <T : ServerMessage> waitForNextOrError(
        incomingMessageClass: KClass<T>,
        outgoingMessage: ClientMessage,
        timeoutMillis: Long = 5000,
    ): Result<T> {
        try {
            val setOfPotentialErrors = outgoingMessage.errorBundle
            // for timeoutMillis ms:
            return withTimeout(timeoutMillis) {
                msgBuffer
                    // Dispatch outgoing message before beginning to map message buffer
                    .onSubscription { outgoingMessages.send(outgoingMessage) } // this is usually a call to queueMessage
                    .mapNotNull { message ->
                        return@mapNotNull if (incomingMessageClass.isInstance(message)) {
                            // if the message being parsed is an instance of T, it has been found successfully:
                            Result.success(incomingMessageClass.cast(message))
                        } else if (message::class in setOfPotentialErrors) {
                            // if the message being parsed is referenced by outgoingMessage.errorBundle, the outgoingMessage has failed
                            Result.failure(ClientMessageResponseException(incomingMessageClass, message))
                        } else {
                            null
                        }
                    }.first()
            }
        } catch (e: TimeoutCancellationException) {
            logger.warn { "Didn't receive expected ${incomingMessageClass.simpleName} message in $timeoutMillis ms" }
            return Result.failure(ClientMessageTimeoutException(e))
        }
    }
}
