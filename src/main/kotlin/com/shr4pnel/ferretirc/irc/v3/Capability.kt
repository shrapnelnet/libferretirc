package com.shr4pnel.ferretirc.irc.v3

/**
 * Sealed class hierarchy representing server-offered capabilities
 */
sealed class Capability(val name: String) {
    // todo how should i show the implicit (at version 3.2) cap-notify capability?
    data object AccountNotify : Capability("account-notify")
    data object AccountTag : Capability("account-tag")
    data object AwayNotify : Capability("away-notify")
    data object Batch : Capability("batch")
    data object CapNotify : Capability("cap-notify")
    data object ChgHost : Capability("chghost")
    data object EchoMessage : Capability("echo-message")
    data object ExtendedJoin : Capability("extended-join")
    data object InviteNotify : Capability("invite-notify")
    data object Metadata : Capability("metadata")
    data object Monitor : Capability("monitor")
    data object MultiPrefix : Capability("multi-prefix")
    data object SASL : Capability("sasl")
    data object ServerTime : Capability("server-time")
    data object TLS : Capability("tls")
    data object UserhostInNames : Capability("userhost-in-names")
    data object SelfMessage : Capability("self-message")
}
