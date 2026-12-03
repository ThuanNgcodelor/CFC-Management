package com.cfc.system.office.entity;

import jakarta.persistence.Entity;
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
@Table(name = "ofc_import_batches")
public class OfficeImportBatch {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String sourceFileName;
    private int totalRows;
    private int importedRows;
    private String createdBy;
    private LocalDateTime createdAt;
}
