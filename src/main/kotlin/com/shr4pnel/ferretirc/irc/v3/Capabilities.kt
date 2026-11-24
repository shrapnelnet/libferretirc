package com.shr4pnel.ferretirc.irc.v3

sealed class Capabilities {
    data object AccountNotify : Capabilities()
    data object AccountTag : Capabilities()
    data object AwayNotify : Capabilities()
    data object Batch : Capabilities()
    data object CapNotify : Capabilities()
    data object ChgHost : Capabilities()
    data object EchoMessage : Capabilities()
    data object ExtendedJoin : Capabilities()
    data object InviteNotify : Capabilities()
    data object Metadata : Capabilities()
    data object Monitor : Capabilities()
    data object MultiPrefix : Capabilities()
    data object SASL : Capabilities()
    data object ServerTime : Capabilities()
    data object TLS : Capabilities()
    data object UserhostInNames : Capabilities()
    data object SelfMessage : Capabilities()
}
