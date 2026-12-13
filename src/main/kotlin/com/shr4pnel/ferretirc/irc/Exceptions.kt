package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import kotlin.reflect.KClass

class ClientMessageResponseException(val expected: KClass<out ServerMessage>, val actual: ServerMessage) : IllegalStateException()
class ClientMessageTimeoutException(e: Throwable) : IllegalStateException(e)
