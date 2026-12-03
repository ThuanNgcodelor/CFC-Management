package com.cfc.system.platform.files;

import com.cfc.system.account.entity.User;
import com.cfc.system.account.enums.RoleEnum;
import com.cfc.system.platform.files.api.PlatformStorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the one active file-storage root. No Spring Cache/Caffeine here on purpose: this project
 * has no cache infrastructure yet (see documents/CONFIG_AND_CACHE.md) and a single DB row looked up
 * by primary key does not justify adding one; a plain in-process holder, invalidated the moment an
 * admin changes the root, is simpler and has the same effect.
 */
@Component
public class PlatformStorageRootService {

    private static final String SINGLETON_ID = "default";

    private final PlatformFileStorageConfigRepository configs;
    private final PlatformFileRepository files;
    private final PlatformStorageMigrationJobRepository jobs;
    private final String defaultRoot;

    private final AtomicReference<String> cachedRoot = new AtomicReference<>();

    public PlatformStorageRootService(PlatformFileStorageConfigRepository configs, PlatformFileRepository files,
                                      PlatformStorageMigrationJobRepository jobs,
                                      @Value("${cfc.files.root:${CFC_FILES_ROOT:${user.home}/cfc-files}}") String defaultRoot) {
        this.configs = configs;
        this.files = files;
        this.jobs = jobs;
        this.defaultRoot = defaultRoot;
    }

    public synchronized Path currentRoot() {
        String path = cachedRoot.get();
        if (path == null) {
            path = configs.findById(SINGLETON_ID).map(PlatformFileStorageConfig::getRootPath)
                    .orElseGet(() -> seed(defaultRoot));
            cachedRoot.set(path);
        }
        return Path.of(path).toAbsolutePath().normalize();
    }

    public record StorageUsage(String rootPath, long usedBytes, long fileCount, long diskTotalBytes,
                               long diskUsableBytes) {
    }

    public StorageUsage usage() {
        Path root = currentRoot();
        long used = files.sumSizeBytes();
        long count = files.count();
        long total = 0;
        long usable = 0;
        try {
            Files.createDirectories(root);
            FileStore store = Files.getFileStore(root);
            total = store.getTotalSpace();
            usable = store.getUsableSpace();
        } catch (IOException ignored) {
            // Thư mục chưa sẵn sàng (ví dụ ổ mạng chưa mount); vẫn trả về số liệu đã có.
        }
        return new StorageUsage(root.toString(), used, count, total, usable);
    }

    public List<PlatformStorageMigrationJob> jobs() {
        return jobs.findAllByOrderByStartedAtDesc();
    }

    /**
     * Validates the new root and records a migration job; the caller still has to start the actual
     * background copy via {@code PlatformStorageMigrationService.migrateAsync(job.getId())} (kept out
     * of this service to avoid a constructor cycle between the two beans).
     */
    public PlatformStorageMigrationJob changeRoot(User admin, String newRootRaw) {
        requireAdmin(admin);
        if (newRootRaw == null || newRootRaw.isBlank()) {
            throw PlatformStorageException.badRequest("Đường dẫn ổ lưu trữ mới không được để trống.");
        }
        jobs.findFirstByStatusOrderByStartedAtDesc(PlatformStorageMigrationJob.Status.RUNNING)
                .ifPresent(running -> {
                    throw PlatformStorageException.conflict("Đang có một lần đổi ổ chạy dở; chờ hoàn tất trước khi đổi tiếp.");
                });
        Path oldRoot = currentRoot();
        Path newRoot = Path.of(newRootRaw.trim()).toAbsolutePath().normalize();
        if (newRoot.equals(oldRoot)) {
            throw PlatformStorageException.badRequest("Ổ lưu trữ mới trùng với ổ đang dùng.");
        }
        try {
            Files.createDirectories(newRoot);
            if (!Files.isWritable(newRoot)) {
                throw PlatformStorageException.badRequest("Không thể ghi vào đường dẫn ổ lưu trữ mới.");
            }
        } catch (IOException exception) {
            throw PlatformStorageException.badRequest("Không tạo được đường dẫn ổ lưu trữ mới: " + exception.getMessage());
        }
        PlatformStorageMigrationJob job = new PlatformStorageMigrationJob();
        job.setFromRoot(oldRoot.toString());
        job.setToRoot(newRoot.toString());
        job.setStatus(PlatformStorageMigrationJob.Status.RUNNING);
        job.setTotalFiles((int) files.count());
        job.setCopiedFiles(0);
        job.setFailedFiles(0);
        job.setStartedBy(admin.getId());
        job.setStartedAt(LocalDateTime.now());
        return jobs.save(job);
    }

    /** Called only by {@link PlatformStorageMigrationService} once every file copied and verified. */
    void activate(String newRoot, String actorId) {
        PlatformFileStorageConfig config = configs.findById(SINGLETON_ID).orElseGet(() -> {
            PlatformFileStorageConfig created = new PlatformFileStorageConfig();
            created.setId(SINGLETON_ID);
            return created;
        });
        config.setRootPath(newRoot);
        config.setUpdatedBy(actorId);
        config.setUpdatedAt(LocalDateTime.now());
        configs.save(config);
        cachedRoot.set(newRoot);
    }

    private String seed(String root) {
        PlatformFileStorageConfig config = new PlatformFileStorageConfig();
        config.setId(SINGLETON_ID);
        config.setRootPath(root);
        config.setUpdatedBy("system");
        config.setUpdatedAt(LocalDateTime.now());
        configs.save(config);
        return root;
    }

    private static void requireAdmin(User user) {
        if (user == null || user.getRole() != RoleEnum.ADMIN) {
            throw PlatformStorageException.forbidden("Chỉ quản trị hệ thống được đổi ổ lưu trữ.");
        }
    }
}
