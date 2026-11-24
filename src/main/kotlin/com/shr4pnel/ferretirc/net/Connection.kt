package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.irc.Server
import com.shr4pnel.ferretirc.net.messages.ClientMessage
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

class Connection(
    val hostname: String,
    val port: Int,
    val scope: CoroutineScope,
    val enableLogging: Boolean = false,
) {
    private val selectorManager = SelectorManager(Dispatchers.IO)
    private val socketBuilder = aSocket(selectorManager).tcp()

    suspend fun connect(): Server {
        val socket = socketBuilder.connect(hostname, port)
        val reader = MessageReader(socket.openReadChannel(), scope, enableLogging)
        val writer = MessageWriter(socket.openWriteChannel(true), scope, enableLogging)
        reader.start()
        writer.start()
        return Server(reader.sharedMessageBuffer, writer.outgoingMessages, scope, enableLogging)
    }
}
