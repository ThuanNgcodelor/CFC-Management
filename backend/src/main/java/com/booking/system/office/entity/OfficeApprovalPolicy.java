package com.booking.system.office.entity;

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
@Table(name = "ofc_approval_policies")
public class OfficeApprovalPolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String storageId;
    private String typeId;
    private String scopeKey;
    private String approverUserId;
    @Version
    private long rowVersion;
}
