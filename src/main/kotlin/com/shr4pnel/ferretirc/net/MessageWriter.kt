package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.net.messages.ClientMessage
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.slf4j.helpers.NOPLogger
import kotlin.math.max
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal class MessageWriter(val send: ByteWriteChannel, val scope: CoroutineScope, enableLogging: Boolean = false, val shouldRateLimit: Boolean) {
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)
    val outgoingMessages = Channel<ClientMessage>(Channel.BUFFERED)

    private val epoch = Instant.fromEpochSeconds(0)
    var threshold = 10
    var penaltyIncrement = 2

    private var penaltyAtTime: Pair<Int, Instant> = Pair(0, epoch)

    fun initialisePenalty() {
        penaltyAtTime = Pair(0, Clock.System.now())
    }

    fun incrementPenalty() {
        [val prevPenalty, val prevTime] = penaltyAtTime
        val now = Clock.System.now()
        val elapsedSeconds = (now - prevTime).inWholeSeconds.toInt()
        val maxPenalty = prevPenalty - elapsedSeconds
        val penaltyAfterDecay = max(0, maxPenalty)
        penaltyAtTime = Pair(penaltyAfterDecay + penaltyIncrement, now)
    }

    suspend fun rateLimit() {
        if (!shouldRateLimit)
            return
        if (penaltyAtTime.second == epoch)
            initialisePenalty()
        incrementPenalty()
        // if exceeded server bucket/5 message burst:
        if (penaltyAtTime.first > threshold) {
            val waitFor = penaltyAtTime.first - threshold
            logger.debug { "Reached rate limiting threshold, pausing for $waitFor seconds" }
            // wait until server timer is at +10s
            delay(waitFor.seconds)
            penaltyAtTime = Pair(threshold, Clock.System.now())
        }
    }

    fun start() =
        scope.launch {
            for (msg in outgoingMessages) {
                logger.debug { "[C->S]: Sending ${msg.toWireIntermediate()}" }
                if (shouldRateLimit && !msg.priority)
                    rateLimit()
                send.writeFully(msg.toWire())
            }
        }
}
