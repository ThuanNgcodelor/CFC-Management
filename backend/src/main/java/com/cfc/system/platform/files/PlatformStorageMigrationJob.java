package com.cfc.system.platform.files;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "plt_file_storage_migration_jobs")
public class PlatformStorageMigrationJob {

    public enum Status { RUNNING, DONE, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String fromRoot;
    private String toRoot;
    @Enumerated(EnumType.STRING)
    private Status status;
    private int totalFiles;
    private int copiedFiles;
    private int failedFiles;
    private String errorMessage;
    private String startedBy;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
