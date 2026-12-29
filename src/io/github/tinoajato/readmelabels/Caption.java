package io.github.tinoajato.readmelabels;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Caption {
    private static final Pattern MARK = Pattern.compile(
        "^<!--\\h*eclipse-description\\h*:\\h*(.*?)\\h*-->$", Pattern.CASE_INSENSITIVE);
    private static final Pattern H1 = Pattern.compile("^#\\h+(.+?)(?:\\h+#+)?$");
    private static final int LIMIT = 65536;

    // Явная подпись приоритетнее заголовка. Пустая подпись отключает декоратор.
    static String read(InputStream stream, String project) throws IOException {
        byte[] bytes = stream.readNBytes(LIMIT + 1);
        String body = new String(bytes, StandardCharsets.UTF_8);
        if (bytes.length > LIMIT) {
            int end = body.lastIndexOf('\n');
            if (end < 0) return "";
            body = body.substring(0, end);
        }
        String title = "";
        char fence = 0;
        int width = 0;
        for (String raw : body.replaceFirst("^\\uFEFF", "").split("\\R")) {
            String line = raw.strip();
            if (line.startsWith("```") || line.startsWith("~~~")) {
                char ch = line.charAt(0);
                int n = 0;
                while (n < line.length() && line.charAt(n) == ch) n++;
                if (fence == 0) { fence = ch; width = n; }
                else if (fence == ch && n >= width && line.substring(n).isBlank()) fence = 0;
                continue;
            }
            if (fence != 0) continue;
            Matcher explicit = MARK.matcher(line);
            if (explicit.matches()) return clean(explicit.group(1), project);
            Matcher h1 = H1.matcher(line);
            if (title.isEmpty() && h1.matches()) {
                title = h1.group(1).replaceAll("[*`]", "");
                title = title.replaceFirst("(?i)^" + Pattern.quote(project) + "\\h+[-–—]\\h+", "");
            }
        }
        return clean(title, project);
    }

    private static String clean(String text, String project) {
        String value = text.replaceAll("[\\p{Cc}\\h]+", " ").strip();
        if (value.equalsIgnoreCase(project)) return "";
        return value.codePointCount(0, value.length()) <= 64 ? value
            : value.substring(0, value.offsetByCodePoints(0, 63)).stripTrailing() + "…";
    }
}
