package com.shr4pnel.ferretirc.irc.v3

/**
 * Sealed class hierarchy representing server-offered capabilities
 */
sealed class Capabilities(val name: String) {
    data object AccountNotify : Capabilities("account-notify")
    data object AccountTag : Capabilities("account-tag")
    data object AwayNotify : Capabilities("away-notify")
    data object Batch : Capabilities("batch")
    data object CapNotify : Capabilities("cap-notify")
    data object ChgHost : Capabilities("chghost")
    data object EchoMessage : Capabilities("echo-message")
    data object ExtendedJoin : Capabilities("extended-join")
    data object InviteNotify : Capabilities("invite-notify")
    data object Metadata : Capabilities("metadata")
    data object Monitor : Capabilities("monitor")
    data object MultiPrefix : Capabilities("multi-prefix")
    data object SASL : Capabilities("sasl")
    data object ServerTime : Capabilities("server-time")
    data object TLS : Capabilities("tls")
    data object UserhostInNames : Capabilities("userhost-in-names")
    data object SelfMessage : Capabilities("self-message")
}
