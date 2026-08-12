package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
import kotlinx.coroutines.CoroutineScope

class Connection(val hostname: String, val port: Int, val scope: CoroutineScope) {
    private val socketBuilder = aSocket(ClientMessage.selectorManager).tcp()
    lateinit var socket: Socket
    lateinit var reader: MessageReader
    lateinit var writer: MessageWriter

    suspend fun connect() {
        socket = socketBuilder.connect(hostname, port)
        reader = MessageReader(socket, scope)
        writer = MessageWriter(socket, scope)
        reader.start()
        writer.start()
    }
}