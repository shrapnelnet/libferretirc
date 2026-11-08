package com.shr4pnel.ferretirc.net.messages

/**
 * Representation of responses from the IRC server
 */
sealed class ServerMessage {
    data class Cap(val capabilities: String) : ServerMessage()
    data class Pong(val token: String? = null) : ServerMessage()
    data class Mode(val operatorName: String, val pMask: String) : ServerMessage()
    data class PrivMsg(val targets: List<String>, val message: String) : ServerMessage()
    data class Notice(val targets: List<String>, val message: String) : ServerMessage()
    data class UNIMPLEMENTED(val msg: String) : ServerMessage()
    data class Join(val target: String) : ServerMessage()
    data class Ping(val token: String) : ServerMessage()
    data class Error(val message: String) : ServerMessage()
    data class Part(val channels: List<String>) : ServerMessage()

    sealed class Numeric(val number: Short) : ServerMessage() {
        data class RPL_WELCOME(val message: String) : Numeric(1)
        data class RPL_YOURHOST(val message: String) : Numeric(2)
        data class RPL_CREATED(val message: String) : Numeric(3)
        data class RPL_MYINFO(val message: String) : Numeric(4)
        data class RPL_ISUPPORT(val keypairs: List<String>) : Numeric(5)
        data class RPL_LUSER(val message: String) : Numeric(251)
        data object RPL_LISTSTART : Numeric(321)
        data class RPL_LIST(val chanName: String, val clientCount: Int, val topic: String) : Numeric(322)
        data object RPL_LISTEND : Numeric(323)
        data class RPL_TOPIC(val topic: String) : Numeric(332)
        data class RPL_NAMREPLY(val message: String) : Numeric(353)
        data object RPL_ENDOFNAMES : Numeric(366)
        data object RPL_YOUREOPER : Numeric(381)
    }
}
