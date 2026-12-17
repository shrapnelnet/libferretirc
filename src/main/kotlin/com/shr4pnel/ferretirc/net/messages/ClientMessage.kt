package com.shr4pnel.ferretirc.net.messages

import com.shr4pnel.ferretirc.irc.IRCChannel
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.Error
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.Error.*
import kotlin.reflect.KClass

/**
 * Sealed class hierarchy representing messages the client can send to the server
 */
public sealed class ClientMessage(public val strName: String) {
    public fun toWire(): ByteArray = "${toWireIntermediate()}\r\n".encodeToByteArray()

    // Parameters following the command string (subcommand)
    protected open val params: kotlin.collections.List<String> = emptyList()

    // Parameters following the end of the subcommand (trailing parameters)
    protected open val trailing: String? = null

    // Possible errors to expect when dispatching a message
    public abstract val errorBundle: Set<KClass<out Error>>

    public open val priority: Boolean = false

    /**
     * Return the string representation of the IRC client message, before CRLF and ByteArray transformation
     */
    public fun toWireIntermediate(): String = buildString {
        append(strName)
        params.forEach { append(" $it") }
        if (!trailing.isNullOrEmpty())
            append(" :$trailing")
    }

    override fun toString(): String = "$strName[params=$params trailing=:$trailing]"

    public class Ping(public val token: String? = null) : ClientMessage("PING") {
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

    public sealed class Cap : ClientMessage("CAP") {
        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_INVALIDCAPCMD::class)

        public class LS(public val version: Int = 302) : Cap() {
            override val params: kotlin.collections.List<String>
                get() = listOf("LS", version.toString())
        }

        public class LIST : Cap() {
            override val params: kotlin.collections.List<String>
                get() = TODO("IMPLEMENT CAP LIST")
        }

        public class REQ(public val capabilities: String) : Cap() {
            override val params: kotlin.collections.List<String>
                get() = listOf("REQ")

            override val trailing: String
                get() = capabilities
        }

        public class END : Cap() {
            override val params: kotlin.collections.List<String>
                get() = listOf("END")

            override val priority: Boolean
                get() = true
        }
    }

    public class Nick(public val nickname: String) : ClientMessage("NICK") {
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

    public class User(public val username: String, public val realName: String) : ClientMessage("USER") {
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

    public class Pass(public val password: String) : ClientMessage("PASS") {
        override val params: kotlin.collections.List<String>
            get() = listOf(password)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_ALREADYREGISTERED::class, ERR_PASSWDMISMATCH::class)
    }

    public class Oper(public val name: String, public val password: String) : ClientMessage("OPER") {
        override val params: kotlin.collections.List<String>
            get() = listOf(name, password)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_PASSWDMISMATCH::class, ERR_NOOPERHOST::class)
    }

    public class Join(public val channel: String) : ClientMessage("JOIN") {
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
    public class PrivMsg(public val target: String, public val message: String) : ClientMessage("PRIVMSG") {
        public constructor(target: IRCChannel, message: String) : this(target.chanName, message)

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

    public class Pong(public val token: String) : ClientMessage("PONG") {
        override val trailing: String
            get() = token

        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()

        override val priority: Boolean
            get() = true
    }

    public class Quit(public val reason: String) : ClientMessage("QUIT") {
        override val trailing: String
            get() = reason

        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }

    public class Part(public val channels: kotlin.collections.List<String>, public val reason: String) : ClientMessage("PART") {
        override val params: kotlin.collections.List<String>
            get() = listOf(channels.joinToString(","))

        override val trailing: String
            get() = reason

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NEEDMOREPARAMS::class, ERR_NOSUCHCHANNEL::class, ERR_NOTONCHANNEL::class)
    }

    public class Stats(public val query: Char = ' ') : ClientMessage("STATS") {
        override val params: kotlin.collections.List<String>
            get() = listOf(query.toString())

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOSUCHSERVER::class, ERR_NEEDMOREPARAMS::class, ERR_NOPRIVILEGES::class, ERR_NOPRIVS::class)
    }

    public class Topic(public val channel: String, public val topic: String? = null) : ClientMessage("TOPIC") {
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

    public class Time(public val server: String?) : ClientMessage("TIME") {
        override val params: kotlin.collections.List<String>
            get() = if (server.isNullOrEmpty()) super.params else listOf(server)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOSUCHSERVER::class)
    }

    public class Help(public val topic: String?) : ClientMessage("HELP") {
        override val params: kotlin.collections.List<String>
            get() = if (topic.isNullOrEmpty()) super.params else listOf(topic)

        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_HELPNOTFOUND::class)
    }

    public object LUsers : ClientMessage("LUSERS") {
        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }

    public object Version : ClientMessage("VERSION") {
        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOSUCHSERVER::class)
    }

    public object Info : ClientMessage("HELP") {
        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }

    public object Die : ClientMessage("DIE") {
        override val errorBundle: Set<KClass<out Error>>
            get() = setOf(ERR_NOPRIVILEGES::class)
    }

    public object List : ClientMessage("LIST") {
        override val errorBundle: Set<KClass<out Error>>
            get() = emptySet()
    }
}
