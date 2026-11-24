package com.shr4pnel.ferretirc.irc.v3

import com.shr4pnel.ferretirc.net.messages.ServerMessage

object CapabilityNegotiator {
    private val supportedCapabilityMap = mapOf(
        "multi-prefix" to Capabilities.MultiPrefix,
    )

    fun getSupportedCapabilities(msg: ServerMessage.Cap.LS): MutableList<Capabilities> {
        val supportedCapabilities = mutableListOf<Capabilities>()
        for (capability in msg.capabilities) {
            val currentCapability = supportedCapabilityMap.get(capability)
            if (currentCapability != null) {
                supportedCapabilities.add(currentCapability)
            }
        }
        return supportedCapabilities
    }
}
