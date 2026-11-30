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

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "ofc_audit_events")
public class OfficeAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Enumerated(EnumType.STRING)
    private OfficeTypes.EntityType entityType;
    private String entityId;
    private String action;
    private String actorUserId;
    private String onBehalfOf;
    private String detail;
    private LocalDateTime createdAt;
}
