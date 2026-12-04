package com.cfc.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "ofc_catalogs")
public class OfficeCatalog {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Enumerated(EnumType.STRING)
    private OfficeTypes.CatalogCategory category;
    private String name;
    private boolean active;
    // Only meaningful for CONTENT_GROUP: nested folder tree, same pattern as OfficeStorage.parentId.
    private String parentId;
    // When true, only ofc_catalog_members (or ADMIN) may see documents filed under this folder.
    private boolean restricted;
    // Only meaningful for DOCUMENT_TYPE: a numbering template such as "SO-{counter}/{year}-{publisher}".
    // Null/blank means this type keeps the plain manually-typed documentNumber (unchanged behavior).
    private String numberingTemplate;
    // Only meaningful for DOCUMENT_TYPE with a template: true lets the clerk's own documentNumber
    // override the generated text (the sequence still advances); false forces the generated value.
    private boolean manualOverrideAllowed = true;
    // Only meaningful for DEPARTMENT_IN_CHARGE: the department's single "trưởng phòng" — auto-added
    // as a FOLLOWER participant whenever a task is assigned to this department (OfficeInteractionService).
    private String headUserId;
    @Version
    private long rowVersion;
}
