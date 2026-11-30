package com.shr4pnel.ferretirc.irc.v3

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging

/**
 * Singleton for extracting capabilities from CAP LS messages
 */
object CapabilityNegotiator {
    private val logger = KotlinLogging.logger {}
    val supportedCapabilityMap = mapOf(
        "multi-prefix" to Capabilities.MultiPrefix,
        "server-time" to Capabilities.ServerTime,
    )

    /**
     * Create a set of server capabilities from a CAP LS message
     * @param msg CAP LS Message
     * @return A set of capabilities that FerretIRC supports
     * @see com.shr4pnel.ferretirc.irc.Server.listen
     */
    fun getSupportedCapabilities(msg: ServerMessage.Cap.LS): Set<Capabilities> {
        val supportedCapabilities = mutableSetOf<Capabilities>()
        for (capability in msg.capabilities) {
            val currentCapability = supportedCapabilityMap[capability]
            if (currentCapability != null) {
                supportedCapabilities.add(currentCapability)
            }
        }
        logger.info { "Parsed server capability list as: $supportedCapabilities. Passing it on..." }
        return supportedCapabilities.toSet()
    }
}
