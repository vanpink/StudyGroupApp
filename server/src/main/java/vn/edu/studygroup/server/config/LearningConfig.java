package vn.edu.studygroup.server.config;

import java.nio.file.Path;
import java.util.*;

/** File limits and deadline worker settings, independent of transport frame limits. */
public record LearningConfig(Path directory, long maxFileBytes, Set<String> extensions, int scanMillis) {
    public LearningConfig {
        if (directory == null || maxFileBytes < 1 || maxFileBytes > 1024L * 1024 * 1024
                || extensions == null || extensions.isEmpty() || scanMillis < 100 || scanMillis > 3600000)
            throw new IllegalArgumentException("Invalid document/deadline configuration");
        directory = directory.toAbsolutePath().normalize();
        extensions = Set.copyOf(extensions);
        if (extensions.stream().anyMatch(e -> !e.matches("[a-z0-9]{1,10}")))
            throw new IllegalArgumentException("Invalid allowed extension");
    }
    public static LearningConfig defaults(Path database) {
        return new LearningConfig(database.toAbsolutePath().getParent().resolve("documents"), 10L * 1024 * 1024,
                Set.of("pdf", "txt", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "png", "jpg", "jpeg", "zip"), 60000);
    }
}
