package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.irc.Server
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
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
    lateinit var socket: Socket private set
    lateinit var reader: MessageReader private set
    lateinit var writer: MessageWriter private set

    suspend fun connect(): Server {
        socket = socketBuilder.connect(hostname, port)
        reader = MessageReader(socket, scope, enableLogging)
        writer = MessageWriter(socket, scope, enableLogging)
        reader.start()
        writer.start()
        return Server(reader.sharedMessageBuffer, writer.outgoingMessages, scope, enableLogging)
    }
}
