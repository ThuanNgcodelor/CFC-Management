package com.cfc.system.office.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "ofc_import_batch_rows")
public class OfficeImportBatchRow {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String batchId;
    private String documentId;
    @Column(name = "row_index")
    private int rowNumber;
    private String fileName;
}
