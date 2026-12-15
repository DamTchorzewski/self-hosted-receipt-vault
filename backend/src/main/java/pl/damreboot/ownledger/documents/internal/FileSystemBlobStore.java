package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Objects;

/** Blobs as files under one directory (the {@code data} volume); written to a temporary file, then renamed. */
class FileSystemBlobStore implements BlobStore {

    private final Path root;

    FileSystemBlobStore(Path root) throws IOException {
        this.root = Files.createDirectories(root).toRealPath();
    }

    @Override
    public void put(String key, Path file, String contentType) throws IOException {
        var target = resolve(key);
        var temporary = temporaryNextTo(target);
        try {
            Files.copy(file, temporary, StandardCopyOption.REPLACE_EXISTING);
            move(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @Override
    public void put(String key, byte[] content, String contentType) throws IOException {
        var target = resolve(key);
        var temporary = temporaryNextTo(target);
        try {
            Files.write(temporary, content);
            move(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @Override
    public InputStream open(String key) throws IOException {
        var file = resolve(key);
        if (!Files.isRegularFile(file)) {
            throw new NoSuchFileException(key);
        }
        return Files.newInputStream(file);
    }

    @Override
    public void deleteAll(String prefix) throws IOException {
        var directory = resolve(prefix);
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (var path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    /** A key never leaves the root: {@code ..}, absolute paths and empty segments are refused. */
    private Path resolve(String key) {
        var relative = key.endsWith("/") ? key.substring(0, key.length() - 1) : key;
        if (relative.isEmpty()
                || relative.startsWith("/")
                || relative.contains("\\")
                || relative.contains("//")
                || relative.contains("..")) {
            throw new IllegalArgumentException("Not a blob key: " + key);
        }
        var path = root.resolve(relative).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Not a blob key: " + key);
        }
        return path;
    }

    private static Path temporaryNextTo(Path target) throws IOException {
        var directory = Files.createDirectories(Objects.requireNonNull(target.getParent()));
        return Files.createTempFile(directory, ".upload-", ".tmp");
    }

    private static void move(Path temporary, Path target) throws IOException {
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
