package com.shr4pnel.ferretirc.irc.v3

/**
 * Sealed class hierarchy representing server-offered capabilities
 */
public sealed class Capability(public val name: String) {
    // todo how should i show the implicit (at version 3.2) cap-notify capability?
    public data object AccountNotify : Capability("account-notify")
    public data object AccountTag : Capability("account-tag")
    public data object AwayNotify : Capability("away-notify")
    public data object Batch : Capability("batch")
    public data object CapNotify : Capability("cap-notify")
    public data object ChgHost : Capability("chghost")
    public data object EchoMessage : Capability("echo-message")
    public data object ExtendedJoin : Capability("extended-join")
    public data object InviteNotify : Capability("invite-notify")
    public data object Metadata : Capability("metadata")
    public data object Monitor : Capability("monitor")
    public data object MultiPrefix : Capability("multi-prefix")
    public data object SASL : Capability("sasl")
    public data object ServerTime : Capability("server-time")
    public data object TLS : Capability("tls")
    public data object UserhostInNames : Capability("userhost-in-names")
    public data object SelfMessage : Capability("self-message")
}
