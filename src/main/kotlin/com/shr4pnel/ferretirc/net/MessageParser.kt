package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.http.parameters
import io.ktor.network.selector.SelectInterest
import io.ktor.util.toUpperCasePreservingASCIIRules
import kotlinx.coroutines.channels.Channel

class MessageParser(val incoming: Channel<String>) {
    private val logger = KotlinLogging.logger("MessageParser")
    val incomingParsedMessages = Channel<ServerMessage>()

    private companion object MessageBuilder {
        val logger = KotlinLogging.logger("MessageParser.MessageBuilder")
        fun getTrailingParameterIndex(params: List<String>) = params.indexOfLast { it.startsWith(":") }

        sealed interface Command {
            fun toServerMessage(): ServerMessage

            class NamedCommand(val name: String, val parameters: List<String>) : Command {
                override fun toServerMessage(): ServerMessage {
                    logger.debug { "Attempting to parse ${name.toUpperCasePreservingASCIIRules()}, with params $parameters" }

                    return when (name.toUpperCasePreservingASCIIRules()) {
                        // PONG :PREFIX COMMAND HOSTNAME :TOKEN
                        "PONG" -> {
                            val tokenIndex = getTrailingParameterIndex(parameters)
                            if (tokenIndex != -1) ServerMessage.Pong(
                                parameters.subList(tokenIndex, parameters.size).joinToString(" ").removePrefix(":")
                            )
                            else ServerMessage.Pong()
                        }
                        // MODE :PREFIX NICK :MODES
                        "MODE" -> {
                            ServerMessage.Mode(parameters.first(), parameters.last().removePrefix(":")) // TODO MODE, CHANMODE, LOCALMODE
                        }

                        "NOTICE", "PRIVMSG" -> {
                            val cmd = name.toUpperCasePreservingASCIIRules()
                            val trailingIndex = getTrailingParameterIndex(parameters)
                            if (trailingIndex < 1) {
                                logger.warn { "Received malformed $cmd. Returning unimplemented as fallback." }
                                return ServerMessage.UNIMPLEMENTED("$cmd ${parameters.joinToString(" ")}")
                            }
                            val targets = parameters.subList(0, trailingIndex - 1)
                            if (cmd == "NOTICE")
                                ServerMessage.Notice(targets, "")
                            else
                                ServerMessage.PrivMsg(targets, "")

                        }

                        else -> {
                            logger.warn { "$name left unparsed" }
                            ServerMessage.UNIMPLEMENTED("$name ${parameters.joinToString(" ")}")
                        }
                    }
                }
            }

            class NumericCommand(val number: Int, val parameters: List<String>?) : Command {
                override fun toServerMessage(): ServerMessage {
                    return ServerMessage.UNIMPLEMENTED("$number ${parameters?.joinToString(" ")}")
                }
            }
        }

        private var tags: String? = null
        private var prefix: String? = null
        private lateinit var command: Command

        /**
         * Messages have this format, as rough ABNF:
         *
         *   message         ::= ['@' <tags> SPACE] [':' <source> SPACE] <command> <parameters> <crlf>
         *   SPACE           ::=  %x20 *( %x20 )   ; space character(s)
         *   crlf            ::=  %x0D %x0A        ; "carriage return" "linefeed"
         *
         * The specific parts of an IRC message are:
         *
         * tags: Optional metadata on a message, starting with ('@', 0x40).
         *
         * source: Optional note of where the message came from, starting with (':', 0x3A).
         *
         * command: The specific command this message represents.
         *
         * parameters: If it exists, data relevant to this specific command.
         *
         * ignoring tags for now ;-;.. still making space for them
         */
        fun build(commandList: List<String>): ServerMessage {
            val tokens = commandList.toMutableList()
            tags = if (tokens.first().startsWith("@")) tokens.removeFirst() else null
            prefix = if (tokens.first().startsWith(":")) tokens.removeFirst() else null
            val commandStr = tokens.removeFirst()
            command = if (commandStr.toIntOrNull() != null) Command.NumericCommand(commandStr.toInt(), tokens)
            else Command.NamedCommand(commandStr, tokens)

            return command.toServerMessage()
        }

        fun build(command: String) = build(command.split(" "))
    }

    suspend fun start() {
        for (msg in incoming) {
//            logger.debug { msg }
            incomingParsedMessages.send(build(msg))
        }
    }
}