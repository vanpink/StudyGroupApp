package vn.edu.studygroup.common.dto;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Shared form hints; the server always runs these checks independently. */
public final class AccountValidation {
    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9_]{4,20}");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]{1,64}@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+");
    private AccountValidation() { }
    public static String username(String value) {
        return value != null && USERNAME.matcher(value).matches() ? null : "Dùng 4–20 chữ, số hoặc dấu gạch dưới.";
    }
    public static String email(String value) {
        return value != null && value.length() <= 254 && EMAIL.matcher(value).matches()
                && !value.startsWith(".") && !value.contains("..") && !value.contains(".@") ? null : "Nhập địa chỉ email hợp lệ.";
    }
    public static String password(char[] value) {
        if (value == null || value.length < 8 || value.length > 128) return "Mật khẩu cần 8–128 ký tự, có chữ và số.";
        boolean letter = false, digit = false;
        for (char character : value) { letter |= Character.isLetter(character); digit |= Character.isDigit(character); }
        return letter && digit ? null : "Mật khẩu cần có cả chữ và số.";
    }
    public static Map<String, String> registration(RegisterRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        add(errors, "username", username(request.username()));
        add(errors, "email", email(request.email()));
        add(errors, "password", password(request.password()));
        if (request.fullName() == null || request.fullName().isBlank() || request.fullName().length() > 100
                || request.fullName().chars().anyMatch(Character::isISOControl)) errors.put("fullName", "Nhập họ tên, tối đa 100 ký tự.");
        if (request.studentId() == null || request.studentId().length() > 32
                || request.studentId().chars().anyMatch(Character::isISOControl)) errors.put("studentId", "MSSV tối đa 32 ký tự.");
        return errors;
    }
    private static void add(Map<String, String> errors, String field, String message) { if (message != null) errors.put(field, message); }
}
