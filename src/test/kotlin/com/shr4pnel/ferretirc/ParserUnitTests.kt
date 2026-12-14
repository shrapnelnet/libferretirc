package com.shr4pnel.ferretirc

import com.shr4pnel.ferretirc.irc.ISupportFeature
import com.shr4pnel.ferretirc.net.MessageParser
import com.shr4pnel.ferretirc.net.messages.ServerMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

/**
 * Unit tests for testing the message parser without
 */
@Execution(ExecutionMode.CONCURRENT)
class ParserUnitTests {
    private val logger = KotlinLogging.logger {}
    private var inChannel = Channel<String>()
    private var parser = MessageParser(inChannel, true)
    private var outChannel = parser.incomingParsedMessages

    @AfterEach
    fun refreshParser() {
        inChannel = Channel()
        parser = MessageParser(inChannel, true)
        outChannel = parser.incomingParsedMessages
    }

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

    @Test
    fun iSupportParsesCorrectly() = runBlocking {
        val parserJob = launch { parser.start() }
        inChannel.send("005 shr4p AWAYLEN=200 CASEMAPPING=ascii CHANLIMIT=#:20 CHANMODES=b,k,l,Pimnpst CHANNELLEN=60 CHANTYPES=# CHARSET=utf8 ELIST=CMNTU EXTBAN=, HOSTLEN=64 KEYLEN=30 KICKLEN=300 :are supported by this server")
        val hopefullyISupport = outChannel.receive() as ServerMessage.Numeric.RPL_ISUPPORT
        parserJob.cancelAndJoin()
        val featureSet = ISupportFeature.iSupportMessageAsFeatureSet(hopefullyISupport)
        featureSet.forEach {
            when (it) {
                is ISupportFeature.AWAYLEN -> assert(it.max == 200)
                is ISupportFeature.CASEMAPPING -> assert(it.method == "ascii")
                is ISupportFeature.CHANLIMIT -> assert(it.chanLimitMap['#'] == 20)
                is ISupportFeature.CHARSET -> assert(it.charset == "utf8")
                else -> logger.info { "Skipping $it" }
            }
        }
    }
}
