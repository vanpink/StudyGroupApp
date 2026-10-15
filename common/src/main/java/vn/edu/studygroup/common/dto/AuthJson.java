package vn.edu.studygroup.common.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Set;

/** Strict auth payload mapping. Password strings exist only at the JSON boundary. */
public final class AuthJson {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private AuthJson() { }
    public static ObjectNode write(Object dto) { return MAPPER.valueToTree(dto); }
    public static RegisterRequest register(JsonNode payload) {
        fields(payload, Set.of("username", "email", "fullName", "studentId", "password"));
        return new RegisterRequest(text(payload, "username"), text(payload, "email"), text(payload, "fullName"),
                text(payload, "studentId"), text(payload, "password").toCharArray());
    }
    public static LoginRequest login(JsonNode payload) {
        fields(payload, Set.of("username", "password"));
        return new LoginRequest(text(payload, "username"), text(payload, "password").toCharArray());
    }
    public static String token(JsonNode payload) {
        fields(payload, Set.of("token")); return text(payload, "token");
    }
    public static AuthResult result(JsonNode payload) { return MAPPER.convertValue(payload, AuthResult.class); }
    public static void empty(JsonNode payload) { fields(payload, Set.of()); }
    private static void fields(JsonNode payload, Set<String> fields) {
        if (!payload.isObject() || payload.size() != fields.size()) throw new IllegalArgumentException("Invalid auth payload");
        for (String field : fields) text(payload, field);
    }
    private static String text(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        if (value == null || !value.isTextual()) throw new IllegalArgumentException("Expected text field " + field);
        return value.textValue();
    }
}
