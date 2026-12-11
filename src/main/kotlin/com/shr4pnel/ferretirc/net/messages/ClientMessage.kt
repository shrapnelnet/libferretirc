package com.shr4pnel.ferretirc.net.messages

import com.shr4pnel.ferretirc.irc.IRCChannel

/**
 * Sealed class hierarchy representing messages the client can send to the server
 */
sealed class ClientMessage(val strName: String) {
    fun toWire() = "${toWireIntermediate()}\r\n".encodeToByteArray()

    // Parameters following the command string (subcommand)
    protected open val params = emptyList<String>()

    // Parameters following the end of the subcommand (trailing parameters)
    protected open val trailing: String? = null

    // Possible errors to expect when dispatching a message
    protected open val errorBundle: Set<ServerMessage.Numeric.Error>? = null

    fun toWireIntermediate(): String = buildString {
        append(strName)
        params.forEach { append(" $it") }
        if (!trailing.isNullOrEmpty())
            append(" :$trailing")
    }

    override fun toString() = "$strName[params=$params trailing=:$trailing]"

    class Ping(val token: String? = null) : ClientMessage("PING") {
        init {
            require(token?.isNotEmpty() ?: true) {
                "Token to PING should be null or a non-empty string"
            }
        }

        override val params: kotlin.collections.List<String>
            get() = listOfNotNull(token)
    }

    sealed class Cap : ClientMessage("CAP") {
        class LS(val version: Int = 302) : Cap() {
            override val params: kotlin.collections.List<String>
                get() = listOf("LS", version.toString())
        }

        class LIST : Cap() {
            override val params: kotlin.collections.List<String>
                get() = TODO("IMPLEMENT CAP LIST")
        }

        class REQ(val capabilities: String) : Cap() {
            override val params: kotlin.collections.List<String>
                get() = listOf("REQ")

            override val trailing: String
                get() = capabilities
        }

        class END : Cap() {
            override val params: kotlin.collections.List<String>
                get() = listOf("END")
        }
    }

    class Nick(val nickname: String) : ClientMessage("NICK") {
        init {
            require(nickname.length < 10) { "\"$nickname\" exceeds IRCs maximum nickname length of 9" }
            require(!nickname.startsWith(":") && !nickname.startsWith("#")) {
                "\"$nickname\" may not begin with : or #"
            } // TODO THIS SHOULD BLACKLIST ALL PREFIXES NAMED IN CHANTYPES PARAMETER
            require(!nickname.contains(" ")) { "$nickname may not contain a space" }
        }

        override val params: kotlin.collections.List<String>
            get() = listOf(nickname)
    }

    class User(val username: String, val realName: String) : ClientMessage("USER") {
        // TODO GET USERNAME INITIALISATION CHECK PARAMETERS FROM USERLEN RPL_ISUPPORT
        init {
            require(username.isNotEmpty()) { "Username may not be blank" }
        }

        override val params: kotlin.collections.List<String>
            get() = listOf(username, "0", "*")

        override val trailing: String
            get() = realName
    }

    class Pass(val password: String) : ClientMessage("PASS") {
        override val params: kotlin.collections.List<String>
            get() = listOf(password)
    }

    class Oper(val name: String, val password: String) : ClientMessage("OPER") {
        override val params: kotlin.collections.List<String>
            get() = listOf(name, password)
    }



    class Join(val channel: String) : ClientMessage("JOIN") {
        override val params: kotlin.collections.List<String>
            get() = listOf(channel)
    }

    // TODO RPL_ISUPPORT REQUIREMENTS IN FUN EG LINELEN STATUSMSG - ALSO ADD FUCKING STUPID STATUSMSG & SUPPORT FOR MASKS. FUCK ME
    class PrivMsg(val target: IRCChannel, val message: String) : ClientMessage("PRIVMSG") {
        override val params: kotlin.collections.List<String>
            get() =
                listOf(
                    target.chanName,
                )

        override val trailing: String
            get() = message
    }

    class Pong(val token: String) : ClientMessage("PONG") {
        override val trailing: String
            get() = token
    }

    class Quit(val reason: String) : ClientMessage("QUIT") {
        override val trailing: String
            get() = reason
    }

    class Part(channels: kotlin.collections.List<String>, val reason: String) : ClientMessage("PART") {
        val strChannels = listOf(channels.joinToString(","))

        override val params: kotlin.collections.List<String>
            get() = strChannels

        override val trailing: String
            get() = reason
    }

    class Stats(val query: Char = ' ') : ClientMessage("STATS") {
        override val params: kotlin.collections.List<String>
            get() = listOf(query.toString())
    }

    class Topic(val channel: String, val topic: String? = null) : ClientMessage("TOPIC") {
        override val params: kotlin.collections.List<String>
            get() = listOf(channel)

        override val trailing: String?
            get() = topic
    }

    class Time(val server: String?) : ClientMessage("TIME") {
        override val params: kotlin.collections.List<String>
            get() = if (server.isNullOrEmpty()) super.params else listOf(server)
    }

    class Help(val topic: String?) : ClientMessage("HELP") {
        override val params: kotlin.collections.List<String>
            get() = if (topic.isNullOrEmpty()) super.params else listOf(topic)
    }

    object LUsers : ClientMessage("LUSERS")
    object Version : ClientMessage("VERSION")
    object Info : ClientMessage("HELP")
    object Die : ClientMessage("DIE")
    object List : ClientMessage("LIST")
}
