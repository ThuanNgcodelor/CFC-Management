package com.booking.system.platform.files;

import org.springframework.beans.factory.annotation.Value;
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
import java.util.regex.Pattern;

@Component
public class LocalFileStorage implements FileStorage {

    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

    private final Path root;

    // Không đặt trong thư mục release: mỗi lần deploy thư mục đó được thay mới.
    public LocalFileStorage(@Value("${cfc.files.root:${CFC_FILES_ROOT:${user.home}/cfc-files}}") String root) {
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    @Override
    public StoredContent store(InputStream input) throws IOException {
        Path temporaryDirectory = Files.createDirectories(root.resolve("tmp"));
        Path temporary = Files.createTempFile(temporaryDirectory, "upload-", ".part");
        try {
            MessageDigest digest = sha256();
            long size;
            try (DigestInputStream source = new DigestInputStream(input, digest)) {
                size = Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
            }
            String hash = HexFormat.of().formatHex(digest.digest());
            Path target = path(hash);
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
        Path file = path(sha256);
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

    private Path path(String hash) {
        if (hash == null || !SHA256.matcher(hash).matches()) {
            throw new IllegalArgumentException("Invalid content hash");
        }
        return root.resolve(hash.substring(0, 2)).resolve(hash.substring(2, 4)).resolve(hash);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
