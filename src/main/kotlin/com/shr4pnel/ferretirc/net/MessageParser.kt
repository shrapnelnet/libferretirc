package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import com.shr4pnel.ferretirc.net.messages.ServerMessage.*
import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.*
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import kotlinx.coroutines.channels.Channel
import org.slf4j.helpers.NOPLogger

class MessageParser(val incoming: Channel<String>, enableLogging: Boolean = false) {
    val incomingParsedMessages = Channel<ServerMessage>()
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    class MessageBuilder {
        private var tags: String? = null
        private var prefix: String? = null
        private lateinit var command: Command

        abstract class Command(open val command: String, open val parameters: List<String>) {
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

            fun getNonTrailingParameterString(startIndex: Int = 0) =
                parameters
                    .subList(startIndex, getTrailingParameterIndex())
                    .joinToString(" ")
                    .removePrefix(":")

            fun getNonTrailingParameters() =
                getNonTrailingParameterString()
                    .split(" ")

            class NamedCommand(override val command: String, override val parameters: List<String>) : Command(command, parameters) {
                override fun toServerMessage() =
                    when (command.uppercase()) {
                        "PONG" -> Pong(getTrailingParameterString().removePrefix(":"))
                        "MODE" -> Mode(
                            parameters.first(), // TODO MODE, CHANMODE, LOCALMODE
                            parameters.last().removePrefix(":"),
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
                        "CAP" -> Cap(getTrailingParameterString())
                        "PING" -> Ping(getTrailingParameterString())
                        "ERROR" -> Error(getTrailingParameterString())
                        "PART" -> Part(getNonTrailingParameters())
                        else -> UNIMPLEMENTED("$command ${getTrailingParameterString()}")
                    }
            }

            class NumericCommand(override val command: String, override val parameters: List<String>) : Command(command, parameters) {
                private enum class RPL(val underlying: Int) {
                    WELCOME(1),
                    YOURHOST(2),
                    CREATED(3),
                    MYINFO(4),
                    ISUPPORT(5),
                    BOUNCE(10),
                    STATSCOMMANDS(212),
                    ENDOFSTATS(219),
                    LISTSTART(321),
                    LIST(322),
                    LISTEND(323),
                    TOPIC(332),
                    TOPICWHOTIME(333),
                    NAMREPLY(353),
                    ENDOFNAMES(366),
                    YOUREOPER(381),
                    NONE(0xbeef), ;

                    companion object {
                        val rplMap = RPL.entries.associateBy { it.underlying }
                        infix fun from(value: Int) = rplMap[value] ?: NONE
                        infix fun from(value: String) = from(value.toInt())
                    }
                }

                override fun toServerMessage() =
                    when (RPL from command) {
                        RPL.WELCOME -> RPL_WELCOME(getTrailingParameterString())
                        RPL.YOURHOST -> RPL_YOURHOST(getTrailingParameterString())
                        RPL.CREATED -> RPL_CREATED(getTrailingParameterString())
                        RPL.MYINFO -> RPL_MYINFO(getTrailingParameterString())
                        RPL.BOUNCE -> UNIMPLEMENTED(parameters.toString())
                        RPL.ISUPPORT -> RPL_ISUPPORT(getNonTrailingParameterString(1).split(" "))
                        RPL.LISTSTART -> RPL_LISTSTART
                        RPL.LIST -> RPL_LIST(
                            parameters[1],
                            parameters[2].toInt(),
                            getTrailingParameterString(),
                        )
                        RPL.LISTEND -> RPL_LISTEND
                        RPL.STATSCOMMANDS -> UNIMPLEMENTED(parameters.toString())
                        RPL.ENDOFSTATS -> UNIMPLEMENTED(parameters.toString())
                        RPL.TOPIC -> RPL_TOPIC(getTrailingParameterString())
                        RPL.TOPICWHOTIME -> UNIMPLEMENTED(parameters.toString())
                        RPL.NAMREPLY -> UNIMPLEMENTED(parameters.toString())
                        RPL.ENDOFNAMES -> RPL_ENDOFNAMES
                        RPL.YOUREOPER -> RPL_YOUREOPER
                        RPL.NONE -> UNIMPLEMENTED(parameters.toString())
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
                tokens.removeFirst()
            } else {
                null
            }

            // get command e.g. PING, 005
            val commandStr = tokens.removeFirst()

            // Check if command is a numeric (RPL/ERR) or named
            command = if (commandStr.toIntOrNull() == null) {
                Command.NamedCommand(commandStr, tokens)
            } else {
                Command.NumericCommand(commandStr, tokens)
            }

            return command.toServerMessage()
        }

        fun build(command: String) = build(command.split(" "))
    }

    suspend fun start() {
        val builder = MessageBuilder()
        for (msg in incoming) {
            logger.trace { "Receiving: $msg" }
            val parsed = builder.build(msg)
            if (parsed is UNIMPLEMENTED) {
                logger.warn { "[S->C]: Left unparsed: $msg" }
            } else {
                logger.debug { "[S->C]: Got $parsed" }
            }
            incomingParsedMessages.send(parsed)
        }
    }
}
