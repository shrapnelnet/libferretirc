package com.shr4pnel.ferretirc.net.messages

import com.shr4pnel.ferretirc.irc.IRCChannel
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.Error
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.Error.*
import kotlin.reflect.KClass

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
    abstract val errorBundle: Set<KClass<out Error>>

    open val priority = false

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

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_NOORIGIN::class)
    }

    sealed class Cap : ClientMessage("CAP") {
        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_INVALIDCAPCMD::class)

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

            override val priority: Boolean
                get() = true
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

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(
                ERR_NONICKNAMEGIVEN::class,
                ERR_ERRONEUSNICKNAME::class,
                ERR_NICKNAMEINUSE::class,
                ERR_NICKCOLLISION::class,
            )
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

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_ALREADYREGISTERED::class)
    }

    class Pass(val password: String) : ClientMessage("PASS") {
        override val params: kotlin.collections.List<String>
            get() = listOf(password)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_ALREADYREGISTERED::class, ERR_PASSWDMISMATCH::class)
    }

    class Oper(val name: String, val password: String) : ClientMessage("OPER") {
        override val params: kotlin.collections.List<String>
            get() = listOf(name, password)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_PASSWDMISMATCH::class, ERR_NOOPERHOST::class)
    }

    class Join(val channel: String) : ClientMessage("JOIN") {
        override val params: kotlin.collections.List<String>
            get() = listOf(channel)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(
                ERR_NEEDMOREPARAMS::class,
                ERR_NOSUCHCHANNEL::class,
                ERR_TOOMANYCHANNELS::class,
                ERR_BADCHANNELKEY::class,
                ERR_BANNEDFROMCHAN::class,
                ERR_CHANNELISFULL::class,
                ERR_INVITEONLYCHAN::class,
                ERR_BADCHANMASK::class,
            )
    }

    // TODO RPL_ISUPPORT REQUIREMENTS IN FUN EG LINELEN STATUSMSG - ALSO ADD FUCKING STUPID STATUSMSG & SUPPORT FOR MASKS. FUCK ME
    class PrivMsg(val target: String, val message: String) : ClientMessage("PRIVMSG") {
        constructor(target: IRCChannel, message: String) : this(target.chanName, message)

        override val params: kotlin.collections.List<String>
            get() = listOf(target)

        override val trailing: String
            get() = message

        // TODO: 407 ERR_TOOMANYTARGETS 413 ERR_NOTOPLEVEL 414 ERR_WILDTOPLEVEL
        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(
                ERR_NOSUCHNICK::class,
                ERR_NOSUCHSERVER::class,
                ERR_CANNOTSENDTOCHAN::class,
                ERR_NORECIPIENT::class,
                ERR_NOTEXTTOSEND::class,
            )
    }

    class Pong(val token: String) : ClientMessage("PONG") {
        override val trailing: String
            get() = token

        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()

        override val priority: Boolean
            get() = true
    }

    class Quit(val reason: String) : ClientMessage("QUIT") {
        override val trailing: String
            get() = reason

        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }

    class Part(channels: kotlin.collections.List<String>, val reason: String) : ClientMessage("PART") {
        val strChannels = listOf(channels.joinToString(","))

        override val params: kotlin.collections.List<String>
            get() = strChannels

        override val trailing: String
            get() = reason

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_NOSUCHCHANNEL::class, ERR_NOTONCHANNEL::class)
    }

    class Stats(val query: Char = ' ') : ClientMessage("STATS") {
        override val params: kotlin.collections.List<String>
            get() = listOf(query.toString())

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOSUCHSERVER::class, ERR_NEEDMOREPARAMS::class, ERR_NOPRIVILEGES::class, ERR_NOPRIVS::class)
    }

    class Topic(val channel: String, val topic: String? = null) : ClientMessage("TOPIC") {
        override val params: kotlin.collections.List<String>
            get() = listOf(channel)

        override val trailing: String?
            get() = topic

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(
                ERR_NEEDMOREPARAMS::class,
                ERR_NOSUCHCHANNEL::class,
                ERR_NOTONCHANNEL::class,
                ERR_CHANOPRIVSNEEDED::class
            )
    }

    class Time(val server: String?) : ClientMessage("TIME") {
        override val params: kotlin.collections.List<String>
            get() = if (server.isNullOrEmpty()) super.params else listOf(server)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOSUCHSERVER::class)
    }

    class Help(val topic: String?) : ClientMessage("HELP") {
        override val params: kotlin.collections.List<String>
            get() = if (topic.isNullOrEmpty()) super.params else listOf(topic)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_HELPNOTFOUND::class)
    }

    object LUsers : ClientMessage("LUSERS") {
        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }

    object Version : ClientMessage("VERSION") {
        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOSUCHSERVER::class)
    }

    object Info : ClientMessage("HELP") {
        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }

    object Die : ClientMessage("DIE") {
        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOPRIVILEGES::class)
    }

    object List : ClientMessage("LIST") {
        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }
}
