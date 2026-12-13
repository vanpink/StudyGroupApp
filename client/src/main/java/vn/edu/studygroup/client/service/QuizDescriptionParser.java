package vn.edu.studygroup.client.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts old or user-supplied HTML-like quiz descriptions into safe plain text for Swing views. */
public final class QuizDescriptionParser {
    private static final Pattern SCRIPT_OR_STYLE = Pattern.compile("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>");
    private static final Pattern BREAK = Pattern.compile("(?i)<\\s*br\\s*/?\\s*>");
    private static final Pattern BLOCK_END = Pattern.compile("(?i)</\\s*(?:p|div|li|h[1-6])\\s*>");
    private static final Pattern TAG = Pattern.compile("(?s)<[^>]*>");
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#(x[0-9a-fA-F]+|[0-9]+);");

    private QuizDescriptionParser() { }

    public static String plainText(String source) {
        if (source == null || source.isBlank()) return "";
        String text = decodeEntities(source);
        text = SCRIPT_OR_STYLE.matcher(text).replaceAll(" ");
        text = BREAK.matcher(text).replaceAll("\n");
        text = BLOCK_END.matcher(text).replaceAll("\n");
        text = TAG.matcher(text).replaceAll("");
        return text.replace('\u00a0', ' ')
                .replaceAll("[\\t\\x0B\\f\\r ]+", " ")
                .replaceAll(" *\\n *", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
    }

    private static String decodeEntities(String source) {
        String named = source.replace("&nbsp;", " ").replace("&amp;", "&")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&ndash;", "–").replace("&mdash;", "—")
                .replace("&hellip;", "…");
        Matcher matcher = NUMERIC_ENTITY.matcher(named);
        StringBuilder decoded = new StringBuilder(named.length());
        int offset = 0;
        while (matcher.find()) {
            decoded.append(named, offset, matcher.start());
            try {
                String value = matcher.group(1);
                int codePoint = value.startsWith("x") || value.startsWith("X")
                        ? Integer.parseInt(value.substring(1), 16) : Integer.parseInt(value);
                if (Character.isValidCodePoint(codePoint) && !Character.isSurrogate((char) codePoint)) decoded.appendCodePoint(codePoint);
                else decoded.append(matcher.group());
            } catch (IllegalArgumentException invalidEntity) {
                decoded.append(matcher.group());
            }
            offset = matcher.end();
        }
        return decoded.append(named, offset, named.length()).toString();
    }
}
