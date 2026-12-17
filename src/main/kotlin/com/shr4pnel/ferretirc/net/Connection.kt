package com.shr4pnel.ferretirc.net

import com.shr4pnel.ferretirc.irc.Server
import io.github.oshai.kotlinlogging.KotlinLogging
import io.github.oshai.kotlinlogging.slf4j.logger
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.aSocket
import io.ktor.network.tls.tls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.slf4j.helpers.NOPLogger
import java.io.EOFException
import java.net.ConnectException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.X509TrustManager

internal class Connection(
    val hostname: String,
    val port: Int,
    val scope: CoroutineScope,
    val enableLogging: Boolean = false,
    private var secure: Boolean = false
) {
    private val selectorManager = SelectorManager(Dispatchers.IO)
    private val socketBuilder = aSocket(selectorManager).tcp()
    private val logger = if (enableLogging) KotlinLogging.logger {} else KotlinLogging.logger(NOPLogger.NOP_LOGGER)

    /**
     * @param trustMan Optional trust manager needed for handshakes to pass during tests. null means platform default
     */
    suspend fun connect(trustMan: X509TrustManager? = null, rateLimit: Boolean): Server {
        logger.info { "Attempting to connect to $hostname:$port" }
        try {
            if (secure) {
                logger.info { "Using TLS" }
                if (trustMan != null)
                    logger.debug { "Trust infomation: ${trustMan.acceptedIssuers.contentToString()}" }
                // tls
                return Server(
                    socketBuilder.connect(hostname, port).tls(scope.coroutineContext) { trustManager = trustMan },
                    scope,
                    enableLogging,
                    rateLimit,
                )
            }
            // plaintext
            return Server(
                socketBuilder.connect(hostname, port),
                scope,
                enableLogging,
                rateLimit,
            )
        } catch (e: ConnectException) {
            logger.error { "Failed to connect to $hostname:$port" }
            throw e
        } catch (e: SSLException) {
            logger.error { "Failed to negotiate TLS for $hostname:$port" }
            throw e
        } catch (e: CertificateException) {
            logger.error { "Validating TLS certificate for $hostname:$port failed" }
            throw e
        } catch (e: IllegalArgumentException) {
            logger.error { "Failed to negotiate TLS for $hostname:$port" }
            throw e
        } catch (e: EOFException) {
            logger.error { "Failed to negotiate TLS for $hostname:$port: Unexpectedly reached EOF" }
            throw e
        }
    }
}
