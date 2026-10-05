package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.slf4j.helpers.NOPLogger

class MessageWriter(val socket: Socket, val scope: CoroutineScope, enableLogging: Boolean = false) {
    private lateinit var send: ByteWriteChannel
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)
    val outgoingMessages = Channel<ClientMessage>(Channel.BUFFERED)

    fun start() =
        scope.launch {
            send = socket.openWriteChannel()

            for (msg in outgoingMessages) {
                logger.debug { "[C->S]: Sending ${msg.toWireIntermediate()}" }
                send.writeFully(msg.toWire())
                send.flush()
            }
        }
}
