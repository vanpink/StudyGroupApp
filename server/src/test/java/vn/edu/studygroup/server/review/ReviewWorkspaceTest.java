package vn.edu.studygroup.server.review;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ReviewWorkspaceTest {
    @TempDir Path directory;

    @Test void neverSeedsAnExistingInstanceEvenIfOnlyPartiallyCreated() throws Exception {
        Path existing = Files.createDirectory(directory.resolve("review"));
        Path original = Files.writeString(existing.resolve("server.properties"), "port=12345");
        assertThrows(FileAlreadyExistsException.class, () ->
                ReviewWorkspace.create(existing, "Example42".toCharArray(), LocalDate.now()));
        assertEquals("port=12345", Files.readString(original));
        assertFalse(Files.exists(existing.resolve("data")));
    }

    @Test void rejectsWeakCredentialsBeforeCreatingAnyFiles() {
        Path target = directory.resolve("unused");
        assertThrows(IllegalArgumentException.class, () ->
                ReviewWorkspace.create(target, "short".toCharArray(), LocalDate.now()));
        assertFalse(Files.exists(target));
    }
}
