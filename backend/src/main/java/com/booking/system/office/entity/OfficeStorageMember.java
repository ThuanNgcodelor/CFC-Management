package com.booking.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "ofc_storage_members")
public class OfficeStorageMember {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String storageId;
    private String userId;
    @Enumerated(EnumType.STRING)
    private OfficeTypes.AccessLevel accessLevel;
}
