package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.net.MessageParser
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class ParserUnitTests {
    val inChannel = Channel<String>()
    val parser = MessageParser(inChannel, true)
    val outChannel = parser.incomingParsedMessages

    /**
     * Cap version 3.2 compliance test : are multiline LS handled as expected?
     */
    @Test
    fun v3MultilineLSSupport() = runBlocking {
        val parserJob = launch { parser.start() }
        inChannel.send("CAP * LS * :multi-prefix extended-join account-notify batch invite-notify tls")
        val hopefullyMultiLineLS = outChannel.receive() as ServerMessage.Cap.LS
        inChannel.send("CAP * LS :userhost-in-names sasl=EXTERNAL,DH-AES,DH-BLOWFISH,ECDSA-NIST256P-CHALLENGE,PLAIN")
        val hopefullyNotMultiLineLS = outChannel.receive() as ServerMessage.Cap.LS
        parserJob.cancelAndJoin()
        assert(hopefullyMultiLineLS.multiline)
        assert(!hopefullyNotMultiLineLS.multiline)
    }

    /**
     * Cap version 3.2 compliance test : are multiline LIST handled as expected?
     */
    @Test
    fun v3MultilineLISTSupport() = runBlocking {
        val parserJob = launch { parser.start() }
        inChannel.send("CAP ferretirc LIST * :example.org/example-cap example.org/second-example-cap account-notify")
        val hopefullyMultiLineLIST = outChannel.receive() as ServerMessage.Cap.LIST
        inChannel.send("CAP ferretirc LIST :invite-notify batch example.org/third-example-cap")
        val hopefullyNotMultiLineLIST = outChannel.receive() as ServerMessage.Cap.LIST
        parserJob.cancelAndJoin()
        assert(hopefullyMultiLineLIST.multiline)
        assert(!hopefullyNotMultiLineLIST.multiline)
    }
}
