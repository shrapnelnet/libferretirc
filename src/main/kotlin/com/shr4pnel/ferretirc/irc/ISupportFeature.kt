package com.shr4pnel.ferretirc.irc

import com.shr4pnel.ferretirc.net.messages.ServerMessage.Numeric.RPL_ISUPPORT

public sealed class ISupportFeature(key: String) {
    // Descriptions sourced from https://defs.ircdocs.horse/defs/isupport.html CC0 1.0

    public companion object {
        private const val HAS_ARG = "="

        private fun stringAsFeature(feature: String): Result<ISupportFeature> {
            return if (feature.contains(HAS_ARG)) {
                [val featureKey, val featureValue] = feature.split("=", limit = 2)
                when (featureKey) {
                    "ACCEPT" -> Result.success(ACCEPT(featureValue.toInt()))
                    "AWAYLEN" -> Result.success(AWAYLEN(featureValue.toInt()))
                    "BOT" -> Result.success(BOT(featureValue.single()))
                    "CALLERID" -> Result.success(CALLERID(featureValue.single()))
                    "CASEMAPPING" -> Result.success(CASEMAPPING(featureValue))
                    "MAXNICKLEN" -> Result.success(MAXNICKLEN(featureValue.toInt()))
                    "CHARSET" -> Result.success(CHARSET(featureValue))
                    "CHANLIMIT" -> Result.success(CHANLIMIT(CHANLIMIT.createMap(featureValue)))
                    else -> Result.failure(IllegalArgumentException("No feature \"$featureKey\" is present"))
                }
            } else {
                // todo - NOARG RPL_ISUPPORT FEATS
                Result.failure(IllegalArgumentException("NOARG RPL_ISUPPORT is in development"))
            }
        }

        public fun iSupportMessageAsFeatureSet(iSupport: RPL_ISUPPORT) : Set<ISupportFeature> {
            val featureSet = mutableSetOf<ISupportFeature>()
            for (token in iSupport.keypairs) {
                val feature = stringAsFeature(token)
                featureSet.add(feature.getOrElse {
                    continue
                })
            }
            return featureSet.toSet()
        }
    }

    /** Indicates the maximum number of online nicknames a user may have in their accept list. First introduced in ircd-ratbox-3.0.9(r28737). */
    public data class ACCEPT(val max: Int) : ISupportFeature("ACCEPT")

    /** Indicates the maximum length of an away message. If "number" is not defined, there is no limit. */
    public data class AWAYLEN(val max: Int) : ISupportFeature("AWAYLEN")

    /** Indicates the character to be used as a user mode to let clients mark themselves as bots by setting it */
    public data class BOT(val letter: Char) : ISupportFeature("BOT")

    /** Indicates that the "caller-id" user mode is supported, which rejects messages from unauthorized users. "letter" defines the mode character, which is used for this feature. If the value is not given, it defaults to the mode "g". */
    public data class CALLERID(val letter: Char) : ISupportFeature("CALLERID")

    /** Indicates the method that’s used to compare equality of case-insensitive strings (such as nick/channel names). Typical values include "ascii" and "rfc1459". "rfc3454" is a proposed value that refers to the stringprep method described in RFC3454 (typically used for UTF-8 casefolding). */
    public data class CASEMAPPING(val method: String) : ISupportFeature("CASEMAPPING")

    /** Indicates the maximum length of a nickname that a client may use. Other clients on the network may have nicknames longer than this. */
    public data class MAXNICKLEN(val max: Int) : ISupportFeature("MAXNICKLEN")

    /** deprecated but still commonly sent by IRCDs */
    public data class CHARSET(val charset: String) : ISupportFeature("CHARSET")

    public data class USERLEN(val max: Int) : ISupportFeature("USERLEN")
    public data class TOPICLEN(val max: Int) : ISupportFeature("TOPICLEN")
    public data class CHANLIMIT(val chanLimitMap: Map<Char, Int>) : ISupportFeature("CHANLIMIT") {
        public companion object {
            public fun createMap(combinedPrefixesAndLimit: String): Map<Char, Int> {
                val chanLimitMap = mutableMapOf<Char, Int>()
                if (combinedPrefixesAndLimit.isEmpty() || !combinedPrefixesAndLimit.contains(":")) {
                    return emptyMap()
                }
                val splitEachKeyValuePair = combinedPrefixesAndLimit.split(",")
                for (keyValuePair in splitEachKeyValuePair) {
                    val splitEachPrefixAndLimit = keyValuePair.split(":")
                    val prefixSet = splitEachPrefixAndLimit.first().toSet()
                    val limit = splitEachPrefixAndLimit.last().toIntOrNull() ?: Int.MAX_VALUE
                    for (prefix in prefixSet) {
                        chanLimitMap[prefix] = limit
                    }
                }
                return chanLimitMap.toMap()
            }
        }
    }
}