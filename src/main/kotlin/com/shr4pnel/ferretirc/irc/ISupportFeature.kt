package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.RPL_ISUPPORT

sealed class ISupportFeature(key: String) {
    // Descriptions sourced from https://defs.ircdocs.horse/defs/isupport.html CC0 1.0

    /** Indicates the maximum number of online nicknames a user may have in their accept list. First introduced in ircd-ratbox-3.0.9(r28737). */
    data class ACCEPT(val max: Int) : ISupportFeature("ACCEPT")

    /** Indicates the maximum length of an away message. If "number" is not defined, there is no limit. */
    data class AWAYLEN(val max: Int) : ISupportFeature("AWAYLEN")

    /** Indicates the character to be used as a user mode to let clients mark themselves as bots by setting it */
    data class BOT(val letter: Char) : ISupportFeature("BOT")

    /** Indicates that the "caller-id" user mode is supported, which rejects messages from unauthorized users. "letter" defines the mode character, which is used for this feature. If the value is not given, it defaults to the mode "g". */
    data class CALLERID(val letter: Char) : ISupportFeature("CALLERID")

    /** Indicates the method that’s used to compare equality of case-insensitive strings (such as nick/channel names). Typical values include "ascii" and "rfc1459". "rfc3454" is a proposed value that refers to the stringprep method described in RFC3454 (typically used for UTF-8 casefolding). */
    data class CASEMAPPING(val method: String) : ISupportFeature("CASEMAPPING")

    /** Indicates the maximum length of a nickname that a client may use. Other clients on the network may have nicknames longer than this. */
    data class MAXNICKLEN(val max: Int) : ISupportFeature("MAXNICKLEN")

    /** deprecated but still commonly sent by IRCDs */
    data class CHARSET(val charset: String) : ISupportFeature("CHARSET")

    data class USERLEN(val max: Int) : ISupportFeature("USERLEN")
    data class TOPICLEN(val max: Int) : ISupportFeature("")

    companion object {
        private const val HAS_ARG = "="

        private fun stringAsFeature(feature: String): ISupportFeature? {
            return if (feature.contains(HAS_ARG)) {
                [val featureKey, val featureValue] = feature.split("=", limit = 2)
                when (featureKey) {
                    "ACCEPT" -> ACCEPT(featureValue.toInt())
                    "AWAYLEN" -> AWAYLEN(featureValue.toInt())
                    "BOT" -> BOT(featureValue.single())
                    "CALLERID" -> CALLERID(featureValue.single())
                    "CASEMAPPING" -> CASEMAPPING(featureValue)
                    "MAXNICKLEN" -> MAXNICKLEN(featureValue.toInt())
                    "CHARSET" -> CHARSET(featureValue)
                    else -> null
                }
            } else {
                null
            }
        }

        fun iSupportMessageAsFeatureSet(iSupport: RPL_ISUPPORT) : Set<ISupportFeature> {
            val featureSet = mutableSetOf<ISupportFeature>()
            for (token in iSupport.keypairs) {
                val feature = stringAsFeature(token)
                if (feature != null) {
                    featureSet.add(feature)
                }
            }
            return featureSet.toSet()
        }
    }
}