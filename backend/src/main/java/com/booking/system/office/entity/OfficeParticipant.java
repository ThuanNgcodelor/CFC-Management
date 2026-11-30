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
@Table(name = "ofc_document_participants")
public class OfficeParticipant {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String documentId;
    private String userId;
    @Enumerated(EnumType.STRING)
    private OfficeTypes.ParticipantRole role;
    @Enumerated(EnumType.STRING)
    private OfficeTypes.ParticipantSource source;
    private String addedBy;
    private LocalDateTime createdAt;
}
