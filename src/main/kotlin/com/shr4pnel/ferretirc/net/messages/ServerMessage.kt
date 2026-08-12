package com.shr4pnel.ferretirc.net.messages

sealed class ServerMessage {
    class Cap() : ServerMessage()
    class Pong(val token: String? = null) : ServerMessage()
    class UNIMPLEMENTED(val msg: String) : ServerMessage()
}