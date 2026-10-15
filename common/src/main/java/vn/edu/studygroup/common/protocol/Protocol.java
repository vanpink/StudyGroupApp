package vn.edu.studygroup.common.protocol;

import java.io.BufferedReader;
import java.io.IOException;

/** Quy ước chung: văn bản UTF-8, mỗi dòng là một thông điệp. */
public class Protocol {
    public static final String DEFAULT_CHANNEL = "Chung";
    public static final int MAX_LINE = 4096;
    public static final int MAX_MESSAGE = 2000;

    // Giống readLine(), nhưng không cho một dòng dài vô hạn chiếm hết bộ nhớ.
    // Chỉ xử lý khi nhận đủ dấu xuống dòng; dữ liệu dở dang sẽ bị bỏ khi ngắt.
    public static String readLine(BufferedReader reader) throws IOException {
        StringBuilder line = new StringBuilder();
        int character;
        while ((character = reader.read()) != -1) {
            if (character == '\n') {
                if (line.length() > 0 && line.charAt(line.length() - 1) == '\r') {
                    line.deleteCharAt(line.length() - 1);
                }
                return line.toString();
            }
            if (line.length() >= MAX_LINE) {
                throw new IOException("Thông điệp quá dài.");
            }
            line.append((char) character);
        }
        return null;
    }

    public static boolean validName(String name) {
        return !name.isBlank() && name.length() <= 30 && !name.contains("|") && noControlCharacters(name);
    }

    public static boolean validMessage(String message) {
        return !message.isBlank() && message.length() <= MAX_MESSAGE && noControlCharacters(message);
    }

    private static boolean noControlCharacters(String text) {
        for (int index = 0; index < text.length(); index++) {
            if (Character.isISOControl(text.charAt(index))) return false;
        }
        return true;
    }
}
