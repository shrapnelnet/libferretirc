package com.shr4pnel.ferretirc.irc.v3

import kotlin.time.Instant

public sealed class MessageTag {
    private data class MessageTagBase(val key: String, val value: Any?, val clientOnly: Boolean)
    private data class Time(val time: Instant) : MessageTag()
    private data class CustomTag(val key: String, val value: Any?, val clientOnly: Boolean) : MessageTag()

    public companion object {
        private val messageTagPattern = Regex("^@?(\\+?)([A-Za-z0-9-./]+)=?([^; \n\r]*)") // im cracked as hell

        public fun parseMessageTag(tag: String?): Set<MessageTag> {
            // IRCv3: tags may not be over 8192 bits in length
            if (tag == null || tag.length > 512) {
                return emptySet()
            }
            val tagBaseSet = mutableSetOf<MessageTagBase>()
            val tagSet = mutableSetOf<MessageTag>()
            val tags = tag.split(";")
            tags.forEach {
                val tagBase = messageTagPattern
                    .matchEntire(it)
                    ?.destructured
                    ?.let { [clientPrefix, key, value] -> MessageTagBase(key, value, clientPrefix.isNotEmpty()) }
                if (tagBase == null) {
                    return@forEach
                }
                tagBaseSet.add(tagBase)
            }
            tagBaseSet.forEach {
                when (it.key) {
                    "time" -> tagSet.add(Time(Instant.parse(it.value as String)))
                    else -> tagSet.add(CustomTag(it.key, it.value, it.clientOnly))
                }
            }
            return tagSet.toSet()
        }
    }
}
