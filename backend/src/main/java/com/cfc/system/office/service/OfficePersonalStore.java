package com.cfc.system.office.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Views and favorites: one row per user and document, written idempotently. */
@Repository
@RequiredArgsConstructor
public class OfficePersonalStore {

    private static final int VIEWER_LIMIT = 200;

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;

    public record View(String userId, LocalDateTime firstViewedAt, LocalDateTime lastViewedAt) {
    }

    public void recordView(String documentId, String userId) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO ofc_document_views (document_id, user_id, first_viewed_at, last_viewed_at)"
                + " VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE last_viewed_at = ?", documentId, userId, now, now, now);
    }

    public List<View> views(String documentId) {
        return jdbc.query("SELECT user_id, first_viewed_at, last_viewed_at FROM ofc_document_views"
                        + " WHERE document_id = ? ORDER BY last_viewed_at DESC LIMIT " + VIEWER_LIMIT,
                (row, index) -> new View(row.getString(1), row.getTimestamp(2).toLocalDateTime(),
                        row.getTimestamp(3).toLocalDateTime()), documentId);
    }

    public Map<String, Long> viewCounts(Collection<String> documentIds) {
        Map<String, Long> counts = new HashMap<>();
        if (!documentIds.isEmpty()) {
            named.query("SELECT document_id, COUNT(*) FROM ofc_document_views WHERE document_id IN (:ids)"
                    + " GROUP BY document_id", new MapSqlParameterSource("ids", documentIds),
                    row -> { counts.put(row.getString(1), row.getLong(2)); });
        }
        return counts;
    }

    public Set<String> favorites(Collection<String> documentIds, String userId) {
        if (documentIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(named.queryForList("SELECT document_id FROM ofc_favorites WHERE user_id = :user"
                        + " AND document_id IN (:ids)",
                new MapSqlParameterSource("ids", documentIds).addValue("user", userId), String.class));
    }

    /** Used only when a DRAFT document is hard-deleted; published documents are only ever soft-deleted. */
    public void deleteDocument(String documentId) {
        jdbc.update("DELETE FROM ofc_document_views WHERE document_id = ?", documentId);
        jdbc.update("DELETE FROM ofc_favorites WHERE document_id = ?", documentId);
    }

    public void setFavorite(String documentId, String userId, boolean favorite) {
        if (favorite) {
            jdbc.update("INSERT INTO ofc_favorites (document_id, user_id) VALUES (?, ?)"
                    + " ON DUPLICATE KEY UPDATE user_id = user_id", documentId, userId);
        } else {
            jdbc.update("DELETE FROM ofc_favorites WHERE document_id = ? AND user_id = ?", documentId, userId);
        }
    }
}
