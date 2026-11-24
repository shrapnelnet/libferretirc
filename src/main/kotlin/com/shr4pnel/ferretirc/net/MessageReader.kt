package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLineStrict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import org.slf4j.helpers.NOPLogger

class MessageReader(val receiveChannel: ByteReadChannel, val scope: CoroutineScope, enableLogging: Boolean = false) {
    val incomingMessages = Channel<String>(Channel.BUFFERED)
    private val messageBuffer = MutableSharedFlow<ServerMessage>(0, 64)
    val sharedMessageBuffer = messageBuffer.asSharedFlow()
    val parser = MessageParser(incomingMessages, enableLogging)
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    init {
        scope.launch {
            parser.start()
        }
        scope.launch {
            for (msg in parser.incomingParsedMessages) // receive parsed messages
                messageBuffer.emit(msg) // send messages down shared flow
        }
    }

    fun start() {
        scope.launch {
            while (true) {
                val line = receiveChannel.readLineStrict() ?: break // >:( no LineEnding option for just CRLF? charlatans...
                incomingMessages.send(line) // send raw messages to parser
            }
        }
    }
}
