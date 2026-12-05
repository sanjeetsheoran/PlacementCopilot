package com.placementcopilot.common.storage;

import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class LocalFileStorageService {

    private final FileStorageProperties properties;

    public LocalFileStorageService(FileStorageProperties properties) {
        this.properties = properties;
    }

    public String storeUserFile(UUID userId, String extension, byte[] content) {
        String normalizedExt = extension.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (!"pdf".equals(normalizedExt) && !"docx".equals(normalizedExt)) {
            throw new BadRequestException("INVALID_FILE_TYPE", "Unsupported file extension");
        }

        Path baseRoot = getBaseRoot();
        Path userDir = baseRoot.resolve("resumes").resolve(userId.toString()).normalize();
        if (!userDir.startsWith(baseRoot)) {
            throw new BadRequestException("INVALID_STORAGE_PATH", "Invalid user storage directory");
        }

        String storageKey = "resumes/" + userId + "/" + UUID.randomUUID() + "." + normalizedExt;
        Path target = resolveSafePath(storageKey);

        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
            return storageKey;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to persist uploaded file to disk", ex);
        }
    }

    public byte[] readBytes(String storageKey) {
        Path target = resolveSafePath(storageKey);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("Stored resume file not found");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read stored resume file", ex);
        }
    }

    public void deleteIfExists(String storageKey) {
        Path target = resolveSafePath(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to delete stored resume file", ex);
        }
    }

    public Path resolveSafePath(String storageKey) {
        if (!StringUtils.hasText(storageKey)
                || storageKey.contains("..")
                || storageKey.contains("\\")
                || storageKey.indexOf('\0') >= 0) {
            throw new BadRequestException("INVALID_STORAGE_PATH", "Invalid storage path detected");
        }
        Path baseRoot = getBaseRoot();
        Path resolved = baseRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(baseRoot)) {
            throw new BadRequestException("INVALID_STORAGE_PATH", "Path traversal attempt rejected");
        }
        return resolved;
    }

    private Path getBaseRoot() {
        return Path.of(properties.getRoot()).toAbsolutePath().normalize();
    }
}
