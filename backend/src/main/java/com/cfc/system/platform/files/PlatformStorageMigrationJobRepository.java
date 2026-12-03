package com.cfc.system.platform.files;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlatformStorageMigrationJobRepository extends JpaRepository<PlatformStorageMigrationJob, String> {
    List<PlatformStorageMigrationJob> findAllByOrderByStartedAtDesc();

    Optional<PlatformStorageMigrationJob> findFirstByStatusOrderByStartedAtDesc(PlatformStorageMigrationJob.Status status);
}
