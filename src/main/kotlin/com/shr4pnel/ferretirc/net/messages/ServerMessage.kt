package com.shr4pnel.ferretirc.net.messages

import com.shr4pnel.ferretirc.irc.v3.MessageTag

/**
 * Sealed class hierarchy representing messages the server may send to the client
 */
public sealed class ServerMessage {
    public var prefix: String? = null
        internal set

    public var tagSet: Set<MessageTag> = emptySet()
        internal set

    public sealed class Cap : ServerMessage() {
        public data class LS(val capabilities: List<String>, val multiline: Boolean) : Cap()
        public data class ACK(val capabilities: List<String>) : Cap()
        public data class NEW(val capabilities: List<String>) : Cap()
        public data class DEL(val deletedCap: String) : Cap()
        public data class LIST(val capabilities: List<String>, val multiline: Boolean) : Cap()
        public data class NAK(val capabilities: List<String>) : Cap()
    }

    public data class Pong(val token: String? = null) : ServerMessage()
    public data class Mode(val operatorName: String, val pMask: String) : ServerMessage()
    public data class PrivMsg(val targets: List<String>, val message: String) : ServerMessage()
    public data class Notice(val targets: List<String>, val message: String) : ServerMessage()
    public data class UNIMPLEMENTED(val msg: String) : ServerMessage()
    public data class Join(val target: String) : ServerMessage()
    public data class Ping(val token: String) : ServerMessage()
    public data class Error(val message: String) : ServerMessage()
    public data class Part(val channels: List<String>) : ServerMessage()

    public sealed class Numeric(public val number: Short) : ServerMessage() {
        public data class RPL_WELCOME(val message: String) : Numeric(1)
        public data class RPL_YOURHOST(val message: String) : Numeric(2)
        public data class RPL_CREATED(val message: String) : Numeric(3)
        public data class RPL_MYINFO(val message: String) : Numeric(4)
        public data class RPL_ISUPPORT(val keypairs: List<String>) : Numeric(5)
        public data class RPL_STATSLINKINFO(val message: String) : Numeric(211)
        public data class RPL_STATSCOMMANDS(val message: String) : Numeric(212)
        public data class RPL_STATSCLINE(val cLine: String) : Numeric(213)
        public data class RPL_STATSNLINE(val nLine: String) : Numeric(214)
        public data class RPL_STATSILINE(val iLine: String) : Numeric(215)
        public data class RPL_STATSKLINE(val kLine: String) : Numeric(216)
        public data class RPL_STATSQLINE(val qLine: String) : Numeric(217) // Conflicts with RPL_STATSPLINE from ircu https://defs.ircdocs.horse/defs/numerics#rpl-statsqline-217
        public data class RPL_STATSYLINE(val yLine: String) : Numeric(218)
        public data class RPL_ENDOFSTATS(val message: String) : Numeric(219)
        public data class RPL_UMODEIS(val mode: String) : Numeric(221)
        public data class RPL_STATSUPTIME(val message: String) : Numeric(242)
        public data class RPL_STATSOLINE(val oLine: String) : Numeric(243)
        public data class RPL_STATSHLINE(val hLine: String) : Numeric(244)
        public data class RPL_STATSCONN(val message: String) : Numeric(250) // CONFLICTS WITH RPL_STATSDLINE FROM RFC 2812 https://defs.ircdocs.horse/defs/numerics#rpl-statsconn-250
        public data class RPL_LUSERCLIENT(val message: String) : Numeric(251)
        public data class RPL_LUSEROP(val message: String) : Numeric(252)
        public data class RPL_LUSERUNKNOWN(val message: String) : Numeric(253)
        public data class RPL_LUSERCHANNELS(val message: String) : Numeric(254)
        public data class RPL_LUSERME(val message: String) : Numeric(255)
        public data class RPL_ADMINME(val message: String) : Numeric(256)
        public data class RPL_ADMINLOC1(val location: String) : Numeric(257)
        public data class RPL_ADMINLOC2(val location: String) : Numeric(258)
        public data class RPL_ADMINEMAIL(val emailInfo: String) : Numeric(258)
        public data class RPL_TRYAGAIN(val command: String, val reason: String) : Numeric(263)
        public data class RPL_LOCALUSERS(val connClients: Int, val maxConnClients: Int) : Numeric(265)
        public data class RPL_GLOBALUSERS(val message: String) : Numeric(266)
        public data object RPL_LISTSTART : Numeric(321)
        public data class RPL_LIST(val chanName: String, val clientCount: Int, val topic: String) : Numeric(322)
        public data object RPL_LISTEND : Numeric(323)
        public data class RPL_NOTOPIC(val message: String) : Numeric(331)
        public data class RPL_TOPIC(val topic: String) : Numeric(332)
        public data class RPL_TOPICWHOTIME(val message: String) : Numeric(333)
        public data class RPL_VERSION(val message: String) : Numeric(351)
        public data class RPL_NAMREPLY(val message: String) : Numeric(353)
        public data object RPL_ENDOFNAMES : Numeric(366)
        public data class RPL_INFO(val info: String) : Numeric(371)
        public data class RPL_MOTD(val motdLine: String) : Numeric(372)
        public data object RPL_ENDOFINFO : Numeric(374)
        public data object RPL_MOTDSTART : Numeric(375)
        public data object RPL_ENDOFMOTD : Numeric(376)
        public data object RPL_YOUREOPER : Numeric(381)
        public data class RPL_TIME(val time: String) : Numeric(391)

        public sealed class Error(errNum: Short) : Numeric(errNum) {
            public data class ERR_UNKNOWNERROR(val command: String, val message: String) : Error(400)
            public data class ERR_NOSUCHNICK(val nick: String, val message: String) : Error(401)
            public data class ERR_NOSUCHSERVER(val serverName: String, val message: String) : Error(402)
            public data class ERR_NOSUCHCHANNEL(val chanName: String, val message: String) : Error(403)
            public data class ERR_CANNOTSENDTOCHAN(val chanName: String, val message: String) : Error(404)
            public data class ERR_TOOMANYCHANNELS(val chanName: String, val message: String) : Error(405)
            public data class ERR_WASNOSUCHNICK(val nick: String, val message: String) : Error(406)
            public data class ERR_NOORIGIN(val message: String) : Error(409)
            public data object ERR_INVALIDCAPCMD : Error(410)
            public data object ERR_NORECIPIENT : Error(411)
            public data object ERR_NOTEXTTOSEND : Error(412)
            public data object ERR_INPUTTOOLONG : Error(417)
            public data class ERR_UNKNOWNCOMMAND(val command: String, val message: String) : Error(421)
            public data object ERR_NOMOTD : Error(422)
            public data object ERR_NONICKNAMEGIVEN : Error(431)
            public data class ERR_ERRONEUSNICKNAME(val nick: String, val message: String) : Error(432)
            public data class ERR_NICKNAMEINUSE(val nick: String, val message: String) : Error(433)
            public data class ERR_NICKCOLLISION(val nick: String, val message: String) : Error(436)
            public data class ERR_USERNOTINCHANNEL(val nick: String, val channel: String, val message: String) : Error(441)
            public data class ERR_NOTONCHANNEL(val chanName: String, val message: String) : Error(442)
            public data class ERR_USERONCHANNEL(val nick: String, val chanName: String) : Error(443)
            public data object ERR_NOTREGISTERED : Error(451)
            public data class ERR_NEEDMOREPARAMS(val command: String, val message: String) : Error(461)
            public data object ERR_ALREADYREGISTERED : Error(462)
            public data object ERR_PASSWDMISMATCH : Error(464)
            public data object ERR_YOUREBANNEDCREEP : Error(465) // yes, this is the official name for the error when you're banned
            public data class ERR_CHANNELISFULL(val chanName: String, val message: String) : Error(471)
            public data class ERR_UNKNOWNMODE(val mode: String) : Error(472)
            public data class ERR_INVITEONLYCHAN(val chanName: String) : Error(473)
            public data class ERR_BANNEDFROMCHAN(val chanName: String) : Error(474)
            public data class ERR_BADCHANNELKEY(val chanName: String) : Error(475)
            public data class ERR_BADCHANMASK(val chanName: String) : Error(476)
            public data object ERR_NOPRIVILEGES : Error(481)
            public data class ERR_CHANOPRIVSNEEDED(val chanName: String) : Error(482)
            public data object ERR_CANTKILLSERVER : Error(483)
            public data object ERR_NOOPERHOST : Error(491)
            public data object ERR_UMODEUNKNOWNFLAG : Error(501)
            public data object ERR_USERSDONTMATCH : Error(502)
            public data class ERR_HELPNOTFOUND(val subject: String) : Error(524)
            public data class ERR_INVALIDKEY(val chanName: String) : Error(525) // note: differs from 475: this is when an oper sends an improperly formatted key
            public data class ERR_NOPRIVS(val privelege: String) : Error(723)
            // ===== SASL =====
            public data object ERR_NICKLOCKED : Error(902)
            public data object ERR_SASLFAIL : Error(904)
            public data object ERR_SASLTOOLONG : Error(905)
            public data object ERR_SASLABORTED : Error(906)
            public data object ERR_SASLALREADY : Error(907)
            public data class ERR_NONE(val message: String) : Error(0x53A1)
        }
    }
}
