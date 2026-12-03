package com.cfc.system.platform.files;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

/**
 * Copies every stored file from the old root to the new one before the admin-chosen root becomes
 * active. Runs outside any request transaction; each file copy is independently resumable because
 * the store is content-addressed (same hash = same bytes, so a half-done retry just skips what is
 * already correct at the destination).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformStorageMigrationService {

    private final PlatformStorageMigrationJobRepository jobs;
    private final PlatformFileRepository files;
    private final PlatformStorageRootService rootService;

    @Async("taskExecutor")
    public void migrateAsync(String jobId) {
        PlatformStorageMigrationJob job = jobs.findById(jobId).orElse(null);
        if (job == null) {
            log.warn("Storage migration job {} disappeared before it could start.", jobId);
            return;
        }
        Path fromRoot = Path.of(job.getFromRoot());
        Path toRoot = Path.of(job.getToRoot());
        List<String> hashes = files.findAll().stream().map(PlatformFile::getSha256).distinct().toList();
        int copied = 0;
        int failed = 0;
        for (String hash : hashes) {
            try {
                copyAndVerify(fromRoot, toRoot, hash);
                copied++;
            } catch (Exception exception) {
                failed++;
                log.warn("Storage migration job {} could not copy content {}: {}", jobId, hash, exception.getMessage());
            }
            job.setCopiedFiles(copied);
            job.setFailedFiles(failed);
            jobs.save(job);
        }
        finish(job, failed == 0);
    }

    private void copyAndVerify(Path fromRoot, Path toRoot, String hash) throws IOException {
        Path source = FileStorageLayout.path(fromRoot, hash);
        Path destination = FileStorageLayout.path(toRoot, hash);
        if (Files.isRegularFile(destination) && Files.size(destination) == Files.size(source)
                && hash.equals(sha256Of(destination))) {
            return; // Already copied and verified by an earlier, interrupted run.
        }
        if (!Files.isRegularFile(source)) {
            throw new IOException("Thiếu file nguồn cho nội dung " + hash);
        }
        Files.createDirectories(destination.getParent());
        Path temporary = Files.createTempFile(destination.getParent(), "migrate-", ".part");
        try {
            Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
            String actual = sha256Of(temporary);
            if (!hash.equals(actual)) {
                throw new IOException("Sai checksum sau khi sao chép nội dung " + hash);
            }
            Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    // No @Transactional here: a self-invocation inside this class would bypass the Spring proxy
    // anyway (AGENTS.md backend rule), and each call below (jobs.save / rootService.activate, which
    // itself saves through a repository) is already transactional on its own at the repository level.
    private void finish(PlatformStorageMigrationJob job, boolean success) {
        job.setFinishedAt(LocalDateTime.now());
        if (success) {
            job.setStatus(PlatformStorageMigrationJob.Status.DONE);
            rootService.activate(job.getToRoot(), job.getStartedBy());
        } else {
            job.setStatus(PlatformStorageMigrationJob.Status.FAILED);
            job.setErrorMessage("Còn " + job.getFailedFiles() + " tệp sao chép lỗi; ổ cũ vẫn đang dùng. Có thể thử lại.");
        }
        jobs.save(job);
    }

    private static String sha256Of(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(path); var digestStream = new DigestInputStream(input, digest)) {
                digestStream.readAllBytes();
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
