package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.net.messages.MessageIO
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.openReadChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLineStrict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.reflect.KClass
import kotlin.reflect.cast

class MessageReader(socket: Socket, scope: CoroutineScope) : MessageIO(socket, scope) {
    private lateinit var receive: ByteReadChannel
    private val listenedMessages = mutableListOf<ServerMessage>()
    val messageBuffer = MutableSharedFlow<ServerMessage>(16, 64)
    val parser = MessageParser(incomingMessages)

    init {
        scope.launch {
            parser.start()
        }
        scope.launch {
            for (msg in parser.incomingParsedMessages) messageBuffer.emit(msg)
        }
    }

    override fun start() = scope.launch {
        receive = socket.openReadChannel()
        while (true) {
            val line = receive.readLineStrict() ?: break // >:( no LineEnding option for just CRLF? charlatans...
            incomingMessages.send(line)
        }
    }

    suspend fun <T : ServerMessage> waitForNext(kClass: KClass<T>, predicate: (T) -> Boolean = { true }): T {
        return messageBuffer
            .filter {
                kClass.isInstance(it)
            }.map {
                kClass.cast(it)
            }.first(predicate)
    }
}