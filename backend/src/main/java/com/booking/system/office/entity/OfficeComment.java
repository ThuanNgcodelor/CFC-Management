package com.booking.system.office.entity;

import jakarta.persistence.Entity;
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
@Table(name = "ofc_comments")
public class OfficeComment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String documentId;
    private String authorUserId;
    private String body;
    private LocalDateTime createdAt;
}
