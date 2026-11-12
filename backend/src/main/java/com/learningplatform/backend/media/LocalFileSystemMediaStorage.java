package com.learningplatform.backend.media;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Stores files under a configured root directory using only server-generated keys. Keys are
 * validated against a strict pattern and the resolved path must stay inside the root, so a bad key
 * can never reach outside it.
 */
@Component
public class LocalFileSystemMediaStorage implements MediaStorage {

    private static final Pattern KEY_PATTERN = Pattern.compile("^[0-9a-f-]{36}$");

    private final Path root;

    public LocalFileSystemMediaStorage(@Value("${app.media.local-root}") String localRoot) throws IOException {
        this.root = Path.of(localRoot).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    @Override
    public void put(String key, InputStream content) throws IOException {
        Path target = resolve(key);
        // Write next to the target first so a failed upload never leaves a half-written file under its key.
        Path temp = Files.createTempFile(root, "upload-", ".tmp");
        try {
            Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public Resource load(String key) {
        Path path = resolve(key);
        if (!Files.isRegularFile(path)) {
            throw new NoSuchElementException("Stored file not found.");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String key) throws IOException {
        Files.deleteIfExists(resolve(key));
    }

    private Path resolve(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid storage key.");
        }
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key.");
        }
        return path;
    }
}
