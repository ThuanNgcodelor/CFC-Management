package com.cfc.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A user allowed to see a restricted CONTENT_GROUP folder; same shape as OfficeStorageMember. */
@Getter
@Setter
@Entity
@Table(name = "ofc_catalog_members")
public class OfficeCatalogMember {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String catalogId;
    private String userId;
}
