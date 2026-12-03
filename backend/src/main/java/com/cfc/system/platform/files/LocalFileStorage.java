package com.cfc.system.platform.files;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Root is resolved per call from {@link PlatformStorageRootService}, so an admin root change takes
 * effect immediately without a restart. */
@Component
@RequiredArgsConstructor
public class LocalFileStorage implements FileStorage {

    private final PlatformStorageRootService rootService;

    @Override
    public StoredContent store(InputStream input) throws IOException {
        Path root = rootService.currentRoot();
        Path temporaryDirectory = Files.createDirectories(root.resolve("tmp"));
        Path temporary = Files.createTempFile(temporaryDirectory, "upload-", ".part");
        try {
            MessageDigest digest = sha256();
            long size;
            try (DigestInputStream source = new DigestInputStream(input, digest)) {
                size = Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
            }
            String hash = HexFormat.of().formatHex(digest.digest());
            Path target = FileStorageLayout.path(root, hash);
            Files.createDirectories(target.getParent());
            if (!Files.exists(target)) {
                moveInto(temporary, target);
            }
            return new StoredContent(hash, size);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @Override
    public Path locate(String sha256) throws IOException {
        Path file = FileStorageLayout.path(rootService.currentRoot(), sha256);
        if (!Files.isRegularFile(file)) {
            throw new NoSuchFileException("Stored content is missing: " + sha256);
        }
        return file;
    }

    private static void moveInto(Path temporary, Path target) throws IOException {
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (FileAlreadyExistsException identicalContentStoredConcurrently) {
            // Same hash means same bytes, so the other upload's copy is equally valid.
            if (!Files.isRegularFile(target)) {
                throw identicalContentStoredConcurrently;
            }
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
