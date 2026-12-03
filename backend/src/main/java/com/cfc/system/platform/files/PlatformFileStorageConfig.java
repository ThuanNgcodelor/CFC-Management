package com.cfc.system.platform.files;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Singleton row: the root path currently used by {@link LocalFileStorage}. */
@Getter
@Setter
@Entity
@Table(name = "plt_file_storage_config")
public class PlatformFileStorageConfig {
    @Id
    private String id;
    private String rootPath;
    private String updatedBy;
    private LocalDateTime updatedAt;
    @Version
    private long rowVersion;
}
