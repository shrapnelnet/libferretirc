package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.net.messages.ServerMessage
import kotlin.reflect.KClass

public class ClientMessageResponseException(
    public val expected: KClass<out ServerMessage>,
    public val actual: ServerMessage,
) : IllegalStateException()

public class ClientMessageTimeoutException(e: Throwable) : IllegalStateException(e)
