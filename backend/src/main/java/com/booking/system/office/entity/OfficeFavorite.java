package com.booking.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/** Read-only mapping; rows are written with idempotent SQL in OfficePersonalStore. */
@Getter
@Setter
@Entity
@IdClass(OfficeFavorite.Key.class)
@Table(name = "ofc_favorites")
public class OfficeFavorite {
    @Id
    private String documentId;
    @Id
    private String userId;

    public record Key(String documentId, String userId) implements Serializable {
    }
}
