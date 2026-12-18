package dev.inmo.plagubot.suggestionsbot.common

import korlibs.time.DateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** Serializes [DateTime] as milliseconds since the Unix epoch in a [Double]. */
object DateTimeSerializer : KSerializer<DateTime> {
    /** Supplies the descriptor for the numeric timestamp. */
    private val baseSerializer = Double.serializer()

    /** Describes the serialized timestamp as a primitive [Double]. */
    override val descriptor: SerialDescriptor
        get() = baseSerializer.descriptor

    /** Creates an instant from the epoch milliseconds read from [decoder]. */
    override fun deserialize(decoder: Decoder): DateTime = DateTime(
        decoder.decodeDouble()
    )

    /** Writes [value]'s epoch milliseconds to [encoder]. */
    override fun serialize(encoder: Encoder, value: DateTime) {
        encoder.encodeDouble(value.unixMillis)
    }

}
