package com.runachama.minitask_perf.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

// Rust の Vec<(String, f32)> は JSON で ["名前", 値] の 2 要素配列になる。
// kotlinx-serialization に Pair のシリアライザが無いため、手動で実装する。

object PairStringFloatSerializer : KSerializer<Pair<String, Float>> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Pair<String, Float>") {
        element<String>("first")
        element<Float>("second")
    }

    override fun deserialize(decoder: Decoder): Pair<String, Float> {
        val element = (decoder as JsonDecoder).decodeSerializableValue(JsonElement.serializer())
        val array = element.jsonArray
        require(array.size == 2) { "Pair は 2 要素の配列でなければなりません: $element" }
        return Pair(array[0].jsonPrimitive.content, array[1].jsonPrimitive.float)
    }

    override fun serialize(encoder: Encoder, value: Pair<String, Float>) {
        val json = encoder as JsonEncoder
        json.encodeSerializableValue(
            JsonArray.serializer(),
            buildJsonArray {
                add(JsonPrimitive(value.first))
                add(JsonPrimitive(value.second))
            }
        )
    }
}

object PairStringLongSerializer : KSerializer<Pair<String, Long>> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Pair<String, Long>") {
        element<String>("first")
        element<Long>("second")
    }

    override fun deserialize(decoder: Decoder): Pair<String, Long> {
        val element = (decoder as JsonDecoder).decodeSerializableValue(JsonElement.serializer())
        val array = element.jsonArray
        require(array.size == 2) { "Pair は 2 要素の配列でなければなりません: $element" }
        return Pair(array[0].jsonPrimitive.content, array[1].jsonPrimitive.long)
    }

    override fun serialize(encoder: Encoder, value: Pair<String, Long>) {
        val json = encoder as JsonEncoder
        json.encodeSerializableValue(
            JsonArray.serializer(),
            buildJsonArray {
                add(JsonPrimitive(value.first))
                add(JsonPrimitive(value.second))
            }
        )
    }
}

object PairStringStringSerializer : KSerializer<Pair<String, String>> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Pair<String, String>") {
        element<String>("first")
        element<String>("second")
    }

    override fun deserialize(decoder: Decoder): Pair<String, String> {
        val element = (decoder as JsonDecoder).decodeSerializableValue(JsonElement.serializer())
        val array = element.jsonArray
        require(array.size == 2) { "Pair は 2 要素の配列でなければなりません: $element" }
        return Pair(array[0].jsonPrimitive.content, array[1].jsonPrimitive.content)
    }

    override fun serialize(encoder: Encoder, value: Pair<String, String>) {
        val json = encoder as JsonEncoder
        json.encodeSerializableValue(
            JsonArray.serializer(),
            buildJsonArray {
                add(JsonPrimitive(value.first))
                add(JsonPrimitive(value.second))
            }
        )
    }
}

// Pair の型ごとにシリアライザを選ぶ必要があるため、プロパティ側で明示的に指定する一覧用ラッパー。
// ファイル単位の UseSerializers だけでは第2要素が文字列として復元されてしまう。
object PairStringFloatListSerializer : KSerializer<List<Pair<String, Float>>> by
    ListSerializer(PairStringFloatSerializer)

object PairStringLongListSerializer : KSerializer<List<Pair<String, Long>>> by
    ListSerializer(PairStringLongSerializer)

object PairStringStringListSerializer : KSerializer<List<Pair<String, String>>> by
    ListSerializer(PairStringStringSerializer)

val perfJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
    namingStrategy = kotlinx.serialization.json.JsonNamingStrategy.SnakeCase
}
