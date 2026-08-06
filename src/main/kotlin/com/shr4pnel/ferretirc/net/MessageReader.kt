package com.shr4pnel.ferretirc.net

import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.openReadChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLineStrict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class MessageReader(socket: Socket, scope: CoroutineScope): MessageIO(socket, scope) {
    private lateinit var receive: ByteReadChannel

    override suspend fun start() {
        receive = socket.openReadChannel()
        scope.launch {
            while (true) {
                val line = receive.readLineStrict() ?: break // >:( no LineEnding option for just CRLF? charlatans...
                incomingMessages.send(line)
            }
        }
    }
}