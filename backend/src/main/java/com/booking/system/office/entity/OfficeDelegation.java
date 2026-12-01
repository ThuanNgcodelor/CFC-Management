package com.booking.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "ofc_approval_delegations")
public class OfficeDelegation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String delegatorUserId;
    private String delegateUserId;
    private LocalDate startDate;
    private LocalDate endDate;
    private String reason;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime revokedAt;
}
