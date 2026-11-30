package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeAuditEvent;
import com.booking.system.office.entity.OfficeTypes;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Append-only on purpose: no update or delete operations. */
public interface OfficeAuditEventRepository extends Repository<OfficeAuditEvent, String> {
    OfficeAuditEvent save(OfficeAuditEvent event);

    Page<OfficeAuditEvent> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(
            OfficeTypes.EntityType entityType, String entityId, Pageable pageable);
}
