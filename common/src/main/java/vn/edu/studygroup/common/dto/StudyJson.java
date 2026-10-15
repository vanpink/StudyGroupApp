package vn.edu.studygroup.common.dto;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Strict typed mapping for collaboration payloads. */
public final class StudyJson {
    private static final ObjectMapper MAPPER = com.fasterxml.jackson.databind.json.JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS).build();
    private StudyJson() { }
    public static ObjectNode write(Object value) { return MAPPER.valueToTree(value); }
    public static <T> T read(JsonNode node, Class<T> type) {
        if (node == null || !node.isObject()) throw new IllegalArgumentException("Payload must be an object");
        return MAPPER.convertValue(node, type);
    }
    public static void empty(JsonNode node) {
        if (node == null || !node.isObject() || !node.isEmpty()) throw new IllegalArgumentException("Expected empty payload");
    }
}
