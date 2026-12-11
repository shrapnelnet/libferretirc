package com.shr4pnel.ferretirc.net.messages

import com.shr4pnel.ferretirc.irc.v3.MessageTag

/**
 * Sealed class hierarchy representing messages the server may send to the client
 */
sealed class ServerMessage {
    var tagSet: Set<MessageTag> = emptySet()

    sealed class Cap : ServerMessage() {
        data class LS(val capabilities: List<String>, val multiline: Boolean) : Cap()
        data class ACK(val capabilities: List<String>) : Cap()
        data class NEW(val capabilities: List<String>) : Cap()
        data class DEL(val deletedCap: String) : Cap()
        data class LIST(val capabilities: List<String>, val multiline: Boolean) : Cap()
        data class NAK(val capabilities: List<String>) : Cap()
    }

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
        data class RPL_STATSLINKINFO(val message: String) : Numeric(211)
        data class RPL_STATSCOMMANDS(val message: String) : Numeric(212)
        data class RPL_STATSCLINE(val cLine: String) : Numeric(213)
        data class RPL_STATSNLINE(val nLine: String) : Numeric(214)
        data class RPL_STATSILINE(val iLine: String) : Numeric(215)
        data class RPL_STATSKLINE(val kLine: String) : Numeric(216)
        data class RPL_STATSQLINE(val qLine: String) : Numeric(217) // Conflicts with RPL_STATSPLINE from ircu https://defs.ircdocs.horse/defs/numerics#rpl-statsqline-217
        data class RPL_STATSYLINE(val yLine: String) : Numeric(218)
        data class RPL_ENDOFSTATS(val message: String) : Numeric(219)
        data class RPL_UMODEIS(val mode: String) : Numeric(221)
        data class RPL_STATSUPTIME(val message: String) : Numeric(242)
        data class RPL_STATSOLINE(val oLine: String) : Numeric(243)
        data class RPL_STATSHLINE(val hLine: String) : Numeric(244)
        data class RPL_STATSCONN(val message: String) : Numeric(250) // CONFLICTS WITH RPL_STATSDLINE FROM RFC 2812 https://defs.ircdocs.horse/defs/numerics#rpl-statsconn-250
        data class RPL_LUSERCLIENT(val message: String) : Numeric(251)
        data class RPL_LUSEROP(val message: String) : Numeric(252)
        data class RPL_LUSERUNKNOWN(val message: String) : Numeric(253)
        data class RPL_LUSERCHANNELS(val message: String) : Numeric(254)
        data class RPL_LUSERME(val message: String) : Numeric(255)
        data class RPL_ADMINME(val message: String) : Numeric(256)
        data class RPL_ADMINLOC1(val location: String) : Numeric(257)
        data class RPL_ADMINLOC2(val location: String) : Numeric(258)
        data class RPL_ADMINEMAIL(val emailInfo: String) : Numeric(258)
        data class RPL_TRYAGAIN(val command: String, val reason: String) : Numeric(263)
        data class RPL_LOCALUSERS(val connClients: Int, val maxConnClients: Int) : Numeric(265)
        data class RPL_GLOBALUSERS(val message: String) : Numeric(266)
        data object RPL_LISTSTART : Numeric(321)
        data class RPL_LIST(val chanName: String, val clientCount: Int, val topic: String) : Numeric(322)
        data object RPL_LISTEND : Numeric(323)
        data class RPL_NOTOPIC(val message: String) : Numeric(331)
        data class RPL_TOPIC(val topic: String) : Numeric(332)
        data class RPL_TOPICWHOTIME(val message: String) : Numeric(333)
        data class RPL_VERSION(val message: String) : Numeric(351)
        data class RPL_NAMREPLY(val message: String) : Numeric(353)
        data object RPL_ENDOFNAMES : Numeric(366)
        data class RPL_INFO(val info: String) : Numeric(371)
        data class RPL_MOTD(val motdLine: String) : Numeric(372)
        data object RPL_ENDOFINFO : Numeric(374)
        data object RPL_MOTDSTART : Numeric(375)
        data object RPL_ENDOFMOTD : Numeric(376)
        data object RPL_YOUREOPER : Numeric(381)
        data class RPL_TIME(val time: String) : Numeric(391)

        sealed class Error(errNum: Short) : Numeric(errNum) {
            data class ERR_NEEDMOREPARAMS(val command: String, val message: String) : Error(461)
            data class ERR_NONE(val message: String) : Error(0x53A1)
        }
    }
}
