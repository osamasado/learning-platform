package com.learningplatform.backend.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFileSystemMediaStorageTest {

    @TempDir
    Path root;

    @Test
    void storesLoadsAndDeletesByGeneratedKey() throws IOException {
        LocalFileSystemMediaStorage storage = new LocalFileSystemMediaStorage(root.toString());
        String key = UUID.randomUUID().toString();

        storage.put(key, new ByteArrayInputStream(new byte[] {1, 2, 3}));

        assertThat(storage.load(key).getContentAsByteArray()).containsExactly(1, 2, 3);
        storage.delete(key);
        assertThatThrownBy(() -> storage.load(key)).isInstanceOf(NoSuchElementException.class);
        try (var files = Files.list(root)) {
            assertThat(files).as("no temp files left behind").isEmpty();
        }
    }

    @Test
    void rejectsKeysThatCouldEscapeTheRoot() throws IOException {
        LocalFileSystemMediaStorage storage = new LocalFileSystemMediaStorage(root.toString());

        for (String badKey : new String[] {"../secret", "..\\secret", "/etc/passwd", "a/b", "", "not-a-uuid"}) {
            assertThatThrownBy(() -> storage.load(badKey)).as(badKey).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void sanitizeFilenameKeepsOnlyTheLastSegmentWithoutControlCharacters() {
        assertThat(MediaService.sanitizeFilename("../../etc/passwd.pdf")).isEqualTo("passwd.pdf");
        assertThat(MediaService.sanitizeFilename("C:\\Users\\me\\notes.pdf")).isEqualTo("notes.pdf");
        assertThat(MediaService.sanitizeFilename("bad\u0000name\r\n.pdf")).isEqualTo("badname.pdf");
        assertThat(MediaService.sanitizeFilename("x".repeat(300) + ".pdf")).hasSize(200).endsWith(".pdf");
    }
}
