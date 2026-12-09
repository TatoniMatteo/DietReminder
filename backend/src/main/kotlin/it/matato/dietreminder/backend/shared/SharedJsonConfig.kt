package it.matato.dietreminder.backend.shared

import com.fasterxml.jackson.core.JsonGenerator
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.JsonSerializer
import com.fasterxml.jackson.databind.SerializerProvider
import com.fasterxml.jackson.databind.module.SimpleModule
import kotlinx.serialization.json.*
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Keep the shared JSON field maps identical on Jackson HTTP and kotlinx client/storage boundaries. */
@Configuration
class SharedJsonConfig {
    @Bean
    fun sharedJsonModule(): SimpleModule = SimpleModule("SharedJsonFields").apply {
        val serializer = object : JsonSerializer<JsonElement>() {
            override fun serialize(value: JsonElement, generator: JsonGenerator, provider: SerializerProvider) {
                generator.writeRawValue(value.toString())
            }
        }
        addSerializer(JsonElement::class.java, serializer)
        addSerializer(JsonObject::class.java, serializer)
        addSerializer(JsonArray::class.java, serializer)
        addSerializer(JsonPrimitive::class.java, serializer)
        addDeserializer(JsonObject::class.java, object : JsonDeserializer<JsonObject>() {
            override fun deserialize(parser: JsonParser, context: DeserializationContext): JsonObject {
                val node = parser.codec.readTree<JsonNode>(parser)
                if (!node.isObject) throw com.fasterxml.jackson.databind.JsonMappingException.from(parser, "Expected a JSON object")
                return Json.parseToJsonElement(node.toString()).jsonObject
            }
        })
    }
}
