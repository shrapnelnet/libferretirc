package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.irc.util.Helpers
import com.shr4pnel.ferretirc.net.messages.MessageIO
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.openReadChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLineStrict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.slf4j.helpers.NOPLogger
import kotlin.reflect.KClass
import kotlin.reflect.cast

class MessageReader(socket: Socket, scope: CoroutineScope) : MessageIO(socket, scope) {
    private lateinit var receive: ByteReadChannel
    private val messageBuffer = MutableSharedFlow<ServerMessage>(16, 64)
    val sharedMessageBuffer = messageBuffer.asSharedFlow()
    val parser = MessageParser(incomingMessages)
    private val logger = if (Helpers.enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    init {
        scope.launch {
            parser.start()
        }
        scope.launch {
            for (msg in parser.incomingParsedMessages)
                messageBuffer.emit(msg)
        }
    }

    override fun start() {
        scope.launch {
            receive = socket.openReadChannel()
            while (true) {
                val line = receive.readLineStrict() ?: break // >:( no LineEnding option for just CRLF? charlatans...
                logger.debug { "Receive: $line" }
                incomingMessages.send(line)
            }
        }
    }

    suspend fun <T : ServerMessage> waitForNext(
        kClass: KClass<T>,
        predicate: (T) -> Boolean = { true },
    ): T {
        return messageBuffer
            .filter {
                kClass.isInstance(it)
            }.map {
                kClass.cast(it)
            }.first(predicate)
    }
}
