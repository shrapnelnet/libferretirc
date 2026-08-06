package com.shr4pnel.ferretirc.net

import io.ktor.network.selector.SelectorManager
import kotlinx.coroutines.Dispatchers

/**
 * IRC Messages sent by the client
 */
sealed class ClientMessage(val strName: String) {
    abstract fun toWire(): ByteArray

    companion object Util {
        val selectorManager = SelectorManager(Dispatchers.IO)
    }

    class Ping(val token: String?) : ClientMessage("PING") {
        init {
            require(token?.isNotEmpty() ?: true) {
                "Token to PING should be null or a non-empty string"
            }
        }

        override fun toWire() = "$strName $token\r\n".encodeToByteArray()
    }

    sealed class Cap : ClientMessage("CAP") {
        val validSubcommands = listOf("LS", "LIST", "REQ", "END")

        override fun toWire() = when (this) {
            is LS -> "CAP LS $version\r\n".encodeToByteArray()
            is REQ -> TODO()
        }

        class LS(val version: Int = 302) : Cap() {
            val subcommand = "LS"
        }

        class REQ(val version: Int?) : Cap() {
            val subcommand = "REQ"
        }

        class END {
            val subcommand = "END"
        }

//        init {
//            require(validSubcommands.contains(subcommand.toUpperCasePreservingASCIIRules())) {
//                "$subcommand is not a valid subcommand to CAP"
//            }
//        }
    }

    class Nick(val nickname: String) : ClientMessage("NICK") {
        override fun toWire() = "NICK $nickname\r\n".encodeToByteArray()

        init {
            require(nickname.length < 10) { "\"$nickname\" exceeds IRCs maximum nickname length of 9" }
            require(!nickname.startsWith(":") && !nickname.startsWith("#")) { "\"$nickname\" may not begin with : or #" } // TODO THIS SHOULD BLACKLIST ALL PREFIXES NAMED IN CHANTYPES PARAMETER
            require(!nickname.contains(" ")) { "$nickname may not contain a space" }
        }
    }


}