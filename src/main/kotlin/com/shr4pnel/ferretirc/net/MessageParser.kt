package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.irc.v3.MessageTag
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage.*
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.*
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.Error.*
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import kotlinx.coroutines.channels.Channel
import org.slf4j.helpers.NOPLogger

internal class MessageParser(val incoming: Channel<String>, val enableLogging: Boolean = false) {
    val incomingParsedMessages = Channel<ServerMessage>()
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    class MessageBuilder(enableLogging: Boolean = false) {
        private var tags: String? = null
        private var prefix: String? = null
        private lateinit var command: Command
        private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

        abstract class Command(open val command: String, open val parameters: List<String>, open val tags: Set<MessageTag>?, open val prefix: String?) {
            abstract fun toServerMessage(): ServerMessage

            fun getTrailingParameterIndex(): Int {
                val index = parameters.indexOfFirst { it.startsWith(":") }
                return if (index != -1) index else 0
            }

            fun getTrailingParameterString() =
                parameters
                    .subList(getTrailingParameterIndex(), parameters.size)
                    .joinToString(" ")
                    .removePrefix(":")

            fun getTrailingParameters() = getTrailingParameterString().split(" ")

            fun getNonTrailingParameterString(startIndex: Int = 0) =
                parameters
                    .subList(startIndex, getTrailingParameterIndex())
                    .joinToString(" ")
                    .removePrefix(":")

            fun getNonTrailingParameters() = getNonTrailingParameterString().split(" ")

            fun setTag(message: ServerMessage, tags: Set<MessageTag>) {
                message.tagSet = tags
            }

            fun setPrefix(message: ServerMessage, prefix: String?) {
                if (!prefix.isNullOrEmpty()) {
                    message.prefix = prefix
                }
            }

            class NamedCommand(
                override val command: String,
                override val parameters: List<String>,
                override val tags: Set<MessageTag>?,
                override val prefix: String?,
            ) : Command(command, parameters, tags, prefix) {
                override fun toServerMessage(): ServerMessage {
                    val serverMessage = when (command.uppercase()) {
                        "PONG" -> Pong(getTrailingParameterString())
                        "MODE" -> Mode(
                            getNonTrailingParameters().first(), // TODO MODE, CHANMODE, LOCALMODE
                            getTrailingParameterString(),
                        )

                        "NOTICE" -> Notice(
                            getNonTrailingParameters(),
                            getTrailingParameterString(),
                        )

                        "PRIVMSG" -> PrivMsg(
                            getNonTrailingParameters(),
                            getTrailingParameterString(),
                        )

                        "JOIN" -> Join(getTrailingParameterString())
                        "CAP" -> {
                            when (val subcommand = getNonTrailingParameters().last()) {
                                "*" -> {
                                    if (getNonTrailingParameters()[1] == "LS")
                                        Cap.LS(getTrailingParameters(), multiline = true)
                                    else
                                        Cap.LIST(getTrailingParameters(), multiline = true)
                                }
                                "LS" -> Cap.LS(getTrailingParameters(), multiline = false)
                                "LIST" -> Cap.LIST(getTrailingParameters(), multiline = false)
                                "ACK" -> Cap.ACK(getTrailingParameters())
                                "NEW" -> Cap.NEW(getTrailingParameters())
                                "DEL" -> Cap.DEL(getTrailingParameterString())
                                "NAK" -> Cap.NAK(getTrailingParameters())
                                else -> throw IllegalArgumentException(
                                    "Couldn't parse CAP: Unrecognised subcommand $subcommand",
                                )
                            }
                        }

                        "PING" -> Ping(getTrailingParameterString())
                        "ERROR" -> ServerMessage.Error(getTrailingParameterString())
                        "PART" -> Part(getNonTrailingParameters())
                        else -> UNIMPLEMENTED("$command ${getTrailingParameterString()}")
                    }
                    if (tags != null) {
                        setTag(serverMessage, tags)
                    }
                    setPrefix(serverMessage, prefix)
                    return serverMessage
                }
            }

            class NumericCommand(
                override val command: String,
                override val parameters: List<String>,
                override val tags: Set<MessageTag>?,
                override val prefix: String?,
            ) : Command(command, parameters, tags, prefix) {
                private val rplLocalUserRegex = Regex("\\d+")
                fun getLocalUserCurr(): Int {
                    val trailing = getTrailingParameterString()
                    val curr = rplLocalUserRegex
                        .findAll(trailing)
                        .first()
                        .value
                        .toIntOrNull()

                    if (curr == null)
                        return -1
                    return curr
                }

                fun getLocalUserMax(): Int {
                    val trailing = getTrailingParameterString()
                    val curr = rplLocalUserRegex
                        .findAll(trailing)
                        .last()
                        .value
                        .toIntOrNull()

                    if (curr == null)
                        return -1
                    return curr
                }

                private enum class RPL(val underlying: Int) {
                    WELCOME(1),
                    YOURHOST(2),
                    CREATED(3),
                    MYINFO(4),
                    ISUPPORT(5),
                    STATSLINKINFO(211),
                    STATSCOMMANDS(212),
                    STATSCLINE(213),
                    STATSNLINE(214),
                    STATSILINE(215),
                    STATSKLINE(216),
                    STATSQLINE(217),
                    STATSYLINE(218),
                    ENDOFSTATS(219),
                    UMODEIS(221),
                    STATSUPTIME(242),
                    STATSOLINE(243),
                    STATSHLINE(244),
                    STATSCONN(250),
                    LUSERCLIENT(251),
                    LUSEROP(252),
                    LUSERUNKNOWN(253),
                    LUSERCHANNELS(254),
                    LUSERME(255),
                    ADMINME(256),
                    ADMINLOC1(257),
                    ADMINLOC2(258),
                    ADMINEMAIL(259),
                    TRYAGAIN(263),
                    LOCALUSERS(265),
                    GLOBALUSERS(266),
                    LISTSTART(321),
                    LIST(322),
                    LISTEND(323),
                    NOTOPIC(331),
                    TOPIC(332),
                    TOPICWHOTIME(333),
                    VERSION(351),
                    NAMREPLY(353),
                    ENDOFNAMES(366),
                    INFO(371),
                    MOTD(372),
                    ENDOFINFO(374),
                    MOTDSTART(375),
                    ENDOFMOTD(376),
                    YOUREOPER(381),
                    TIME(391),
                    UNKNOWNERROR(400),
                    NOSUCHNICK(401),
                    NOSUCHSERVER(402),
                    NOSUCHCHANNEL(403),
                    CANNOTSENDTOCHAN(404),
                    TOOMANYCHANNELS(405),
                    WASNOSUCHNICK(406),
                    NOORIGIN(409),
                    NORECIPIENT(411),
                    NOTEXTTOSEND(412),
                    INPUTTOOLONG(417),
                    UNKNOWNCOMMAND(421),
                    NOMOTD(422),
                    NONICKNAMEGIVEN(431),
                    ERRONEUSNICKNAME(432),
                    NICKNAMEINUSE(433),
                    NICKCOLLISION(436),
                    USERNOTINCHANNEL(441),
                    NOTONCHANNEL(442),
                    USERONCHANNEL(443),
                    NOTREGISTERED(451),
                    NEEDMOREPARAMS(461),
                    ALREADYREGISTERED(462),
                    PASSWDMISMATCH(464),
                    YOUREBANNEDCREEP(465),
                    CHANNELISFULL(471),
                    UNKNOWNMODE(472),
                    INVITEONLYCHAN(473),
                    BANNEDFROMCHAN(474),
                    BADCHANNELKEY(475),
                    BADCHANMASK(476),
                    NOPRIVILEGES(481),
                    CHANOPRIVSNEEDED(482),
                    CANTKILLSERVER(483),
                    NOOPERHOST(491),
                    UMODEUNKNOWNFLAG(501),
                    USERSDONTMATCH(502),
                    HELPNOTFOUND(524),
                    INVALIDKEY(525),
                    NOPRIVS(723),
                    NICKLOCKED(902),
                    SASLFAIL(904),
                    SASLTOOLONG(905),
                    SASLABORTED(906),
                    SASLALREADY(907),
                    NONE(0xbeef), ;

                    companion object {
                        val rplMap = RPL.entries.associateBy { it.underlying }
                        infix fun from(value: Int) = rplMap[value] ?: NONE
                        infix fun from(value: String) = from(value.toInt())
                    }
                }

                override fun toServerMessage(): ServerMessage {
                    val numericServerMessage = when (RPL from command) {
                        RPL.WELCOME -> RPL_WELCOME(getTrailingParameterString())
                        RPL.YOURHOST -> RPL_YOURHOST(getTrailingParameterString())
                        RPL.CREATED -> RPL_CREATED(getTrailingParameterString())
                        RPL.MYINFO -> RPL_MYINFO(parameters.toString())
                        RPL.ISUPPORT -> RPL_ISUPPORT(getNonTrailingParameterString(1).split(" "))
                        RPL.LISTSTART -> RPL_LISTSTART
                        RPL.LIST -> RPL_LIST(
                            parameters[1],
                            parameters[2].toInt(),
                            getTrailingParameterString(),
                        )
                        RPL.LISTEND -> RPL_LISTEND
                        RPL.STATSCOMMANDS -> UNIMPLEMENTED(parameters.toString())
                        RPL.STATSLINKINFO -> RPL_STATSLINKINFO(parameters.toString())
                        RPL.STATSCLINE -> RPL_STATSCLINE(parameters.toString())
                        RPL.STATSNLINE -> RPL_STATSNLINE(parameters.toString())
                        RPL.STATSILINE -> RPL_STATSILINE(parameters.toString())
                        RPL.STATSKLINE -> RPL_STATSKLINE(parameters.toString())
                        RPL.STATSQLINE -> RPL_STATSQLINE(parameters.toString())
                        RPL.STATSYLINE -> RPL_STATSYLINE(parameters.toString())
                        RPL.ENDOFSTATS -> RPL_ENDOFSTATS(parameters.toString())
                        RPL.UMODEIS -> RPL_UMODEIS(getNonTrailingParameterString())
                        RPL.STATSUPTIME -> RPL_STATSUPTIME(parameters.toString())
                        RPL.STATSOLINE -> RPL_STATSOLINE(parameters.toString())
                        RPL.STATSHLINE -> RPL_STATSHLINE(parameters.toString())
                        RPL.STATSCONN -> RPL_STATSCONN(parameters.toString())
                        RPL.LUSERCLIENT -> RPL_LUSERCLIENT(parameters.toString())
                        RPL.LUSEROP -> RPL_LUSEROP(parameters.toString())
                        RPL.LUSERUNKNOWN -> RPL_LUSERUNKNOWN(parameters.toString())
                        RPL.LUSERCHANNELS -> RPL_LUSERCHANNELS(parameters.toString())
                        RPL.LUSERME -> RPL_LUSERME(parameters.toString())
                        RPL.ADMINME -> RPL_ADMINME(parameters.toString())
                        RPL.ADMINLOC1 -> RPL_ADMINLOC1(getTrailingParameterString())
                        RPL.ADMINLOC2 -> RPL_ADMINLOC2(getTrailingParameterString())
                        RPL.ADMINEMAIL -> RPL_ADMINEMAIL(getTrailingParameterString())
                        RPL.TRYAGAIN -> RPL_TRYAGAIN(parameters.first(), getTrailingParameterString())
                        RPL.LOCALUSERS -> RPL_LOCALUSERS(getLocalUserCurr(), getLocalUserMax())
                        RPL.GLOBALUSERS -> RPL_GLOBALUSERS(parameters.toString())
                        RPL.NOTOPIC -> RPL_NOTOPIC(parameters.toString())
                        RPL.TOPIC -> RPL_TOPIC(getTrailingParameterString())
                        RPL.TOPICWHOTIME -> RPL_TOPICWHOTIME(parameters.toString())
                        RPL.VERSION -> RPL_VERSION(parameters.toString())
                        RPL.NAMREPLY -> RPL_NAMREPLY(parameters.toString())
                        RPL.ENDOFNAMES -> RPL_ENDOFNAMES
                        RPL.INFO -> RPL_INFO(getTrailingParameterString())
                        RPL.MOTD -> RPL_MOTD(getTrailingParameterString().removePrefix("- "))
                        RPL.ENDOFINFO -> RPL_ENDOFINFO
                        RPL.MOTDSTART -> RPL_MOTDSTART
                        RPL.ENDOFMOTD -> RPL_ENDOFMOTD
                        RPL.YOUREOPER -> RPL_YOUREOPER
                        RPL.TIME -> RPL_TIME(getTrailingParameterString())
                        RPL.UNKNOWNERROR -> ERR_UNKNOWNERROR(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.NOSUCHNICK -> ERR_NOSUCHNICK(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.NOSUCHSERVER -> ERR_NOSUCHSERVER(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.NOSUCHCHANNEL -> ERR_NOSUCHCHANNEL(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.CANNOTSENDTOCHAN -> ERR_CANNOTSENDTOCHAN(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.TOOMANYCHANNELS -> ERR_TOOMANYCHANNELS(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.WASNOSUCHNICK -> ERR_WASNOSUCHNICK(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.NOORIGIN -> ERR_NOORIGIN(getTrailingParameterString())
                        RPL.NORECIPIENT -> ERR_NORECIPIENT
                        RPL.NOTEXTTOSEND -> ERR_NOTEXTTOSEND
                        RPL.INPUTTOOLONG -> ERR_INPUTTOOLONG
                        RPL.UNKNOWNCOMMAND -> ERR_UNKNOWNCOMMAND(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.NOMOTD -> ERR_NOMOTD
                        RPL.NONICKNAMEGIVEN -> ERR_NONICKNAMEGIVEN
                        RPL.ERRONEUSNICKNAME -> ERR_ERRONEUSNICKNAME(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.NICKNAMEINUSE -> ERR_NICKNAMEINUSE(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.NICKCOLLISION -> ERR_NICKCOLLISION(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.USERNOTINCHANNEL -> ERR_USERNOTINCHANNEL(getNonTrailingParameters().first(), getNonTrailingParameters()[1], getTrailingParameterString())
                        RPL.NOTONCHANNEL -> ERR_NOTONCHANNEL(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.USERONCHANNEL -> ERR_USERONCHANNEL(getNonTrailingParameters().first(), getNonTrailingParameters()[1])
                        RPL.NOTREGISTERED -> ERR_NOTREGISTERED
                        RPL.NEEDMOREPARAMS -> ERR_NEEDMOREPARAMS(getNonTrailingParameters().last(), getTrailingParameterString())
                        RPL.ALREADYREGISTERED -> ERR_ALREADYREGISTERED
                        RPL.PASSWDMISMATCH -> ERR_PASSWDMISMATCH
                        RPL.YOUREBANNEDCREEP -> ERR_YOUREBANNEDCREEP
                        RPL.CHANNELISFULL -> ERR_CHANNELISFULL(getNonTrailingParameters().first(), getTrailingParameterString())
                        RPL.UNKNOWNMODE -> ERR_UNKNOWNMODE(getNonTrailingParameters().first())
                        RPL.INVITEONLYCHAN -> ERR_INVITEONLYCHAN(getNonTrailingParameters().first())
                        RPL.BANNEDFROMCHAN -> ERR_BANNEDFROMCHAN(getNonTrailingParameters().first())
                        RPL.BADCHANNELKEY -> ERR_BADCHANNELKEY(getNonTrailingParameters().first())
                        RPL.BADCHANMASK -> ERR_BADCHANMASK(getNonTrailingParameters().first())
                        RPL.NOPRIVILEGES -> ERR_NOPRIVILEGES
                        RPL.CHANOPRIVSNEEDED -> ERR_CHANOPRIVSNEEDED(getNonTrailingParameters().first())
                        RPL.CANTKILLSERVER -> ERR_CANTKILLSERVER
                        RPL.NOOPERHOST -> ERR_NOOPERHOST
                        RPL.UMODEUNKNOWNFLAG -> ERR_UMODEUNKNOWNFLAG
                        RPL.USERSDONTMATCH -> ERR_USERSDONTMATCH
                        RPL.HELPNOTFOUND -> ERR_HELPNOTFOUND(getNonTrailingParameters().first())
                        RPL.INVALIDKEY -> ERR_INVALIDKEY(getNonTrailingParameters().first())
                        RPL.NOPRIVS -> ERR_NOPRIVS(getNonTrailingParameters().first())
                        RPL.NICKLOCKED -> ERR_NICKLOCKED
                        RPL.SASLFAIL -> ERR_SASLFAIL
                        RPL.SASLTOOLONG -> ERR_SASLTOOLONG
                        RPL.SASLABORTED -> ERR_SASLABORTED
                        RPL.SASLALREADY -> ERR_SASLALREADY
                        RPL.NONE -> UNIMPLEMENTED(parameters.toString())
                    }
                    if (tags != null) {
                        setTag(numericServerMessage, tags)
                    }
                    setPrefix(numericServerMessage, prefix)
                    return numericServerMessage
                }
            }
        }

        /**
         * Convert line from server into tokens split on strings and remove elements that belong
         * to different segments of the IRC message e.g. tags, prefixes etc
         */
        fun build(commandList: List<String>): ServerMessage {
            val tokens = commandList.toMutableList()

            // remove tags from strlist if present
            tags = if (tokens.first().startsWith("@")) {
                tokens.removeFirst()
            } else {
                null
            }

            // remove client prefix (nick&opt hostname) if present
            prefix = if (tokens.first().startsWith(":")) {
                tokens.removeFirst().removePrefix(":")
            } else {
                null
            }

            // get command e.g. PING, 005
            val commandStr = tokens.removeFirst()

            val parsedTags = MessageTag.parseMessageTag(tags)
            if (parsedTags.isNotEmpty())
                logger.trace { "Got tags: $parsedTags" }

            // Check if command is a numeric (RPL/ERR) or named
            command = if (commandStr.toIntOrNull() == null) {
                Command.NamedCommand(commandStr, tokens, parsedTags, prefix)
            } else {
                Command.NumericCommand(commandStr, tokens, parsedTags, prefix)
            }

            return command.toServerMessage()
        }

        fun build(command: String) = build(command.split(" "))
    }

    /**
     * Begins parsing and serialization of messages coming from the server
     */
    suspend fun start() {
        val builder = MessageBuilder(enableLogging)
        for (msg in incoming) {
            logger.trace { "Receiving: $msg" }
            val parsed = builder.build(msg)
            if (parsed is UNIMPLEMENTED) {
                logger.warn { "[S->C]: Left unparsed: $msg" }
                continue
            } else {
                if (parsed is Numeric.Error) {
                    logger.warn { "[S->C]: Got error ${"%03d".format(parsed.number)} $parsed ${if (!parsed.prefix.isNullOrEmpty()) "from ${parsed.prefix}" else ""}" }
                } else if (parsed is Numeric) {
                    logger.debug { "[S->C]: Got ${"%03d".format(parsed.number)} $parsed ${if (!parsed.prefix.isNullOrEmpty()) "from ${parsed.prefix}" else ""}" }
                } else {
                    logger.debug { "[S->C]: Got $parsed ${if (!parsed.prefix.isNullOrEmpty()) "from ${parsed.prefix}" else ""}" }
                }
            }
            incomingParsedMessages.send(parsed)
        }
    }
}
