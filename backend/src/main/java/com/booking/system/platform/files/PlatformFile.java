package com.booking.system.platform.files;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Metadata of one uploaded file; the bytes live in {@link FileStorage}. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "plt_files")
public class PlatformFile {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    // CHAR(64) in the schema.
    @Column(nullable = false, columnDefinition = "char(64)")
    private String sha256;
    private long sizeBytes;
    private String fileName;
    private String contentType;
    private String createdBy;
    private LocalDateTime createdAt;

    public PlatformFile(String sha256, long sizeBytes, String fileName, String contentType, String createdBy) {
        this.sha256 = sha256;
        this.sizeBytes = sizeBytes;
        this.fileName = fileName;
        this.contentType = contentType;
        this.createdBy = createdBy;
        this.createdAt = LocalDateTime.now();
    }
}
