package com.cfc.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

/** "Sổ văn bản": owns one running counter used by {@link OfficeCatalog#getNumberingTemplate()}. */
@Getter
@Setter
@Entity
@Table(name = "ofc_document_books")
public class OfficeDocumentBook {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String storageId;
    // Null = usable by any document type created in the storage; set = reserved for one type.
    private String typeId;
    private String name;
    private long counter;
    private boolean active;
    @Version
    private long rowVersion;
}
