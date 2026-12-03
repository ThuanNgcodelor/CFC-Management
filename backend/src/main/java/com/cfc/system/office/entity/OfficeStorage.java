package com.cfc.system.office.entity;

import jakarta.persistence.Entity;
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
@Table(name = "ofc_storages")
public class OfficeStorage {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String parentId;
    private String name;
    private boolean active;
    // Optional "mã đơn vị ban hành" used by the {publisher} numbering variable (OfficeCatalog).
    private String issuingUnitCode;
    @Version
    private long rowVersion;
}
