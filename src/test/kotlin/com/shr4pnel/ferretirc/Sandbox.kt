package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import org.junit.jupiter.api.Test

class Sandbox {
    @Test
    fun doesPartUnderstandMultiChannel() {
        val part = ClientMessage.Part(listOf("#Default", "#Secondary"))
    }
}