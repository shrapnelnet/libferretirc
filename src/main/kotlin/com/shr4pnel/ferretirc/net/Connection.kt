package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.irc.Server
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.aSocket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.slf4j.helpers.NOPLogger
import java.net.ConnectException

class Connection(
    val hostname: String,
    val port: Int,
    val scope: CoroutineScope,
    val enableLogging: Boolean = false,
) {
    private val selectorManager = SelectorManager(Dispatchers.IO)
    private val socketBuilder = aSocket(selectorManager).tcp()
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    suspend fun connect(): Server {
        logger.info { "Attempting to connect to $hostname:$port" }
        try {
            val socket = socketBuilder.connect(hostname, port)
            return Server(socket, scope, enableLogging)
        } catch (e: ConnectException) {
            logger.error { "Failed to connect to $hostname:$port" }
            throw e
        }
    }
}
