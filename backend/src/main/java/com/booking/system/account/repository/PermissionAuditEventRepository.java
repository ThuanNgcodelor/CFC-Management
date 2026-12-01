package com.booking.system.account.repository;

import com.booking.system.account.entity.PermissionAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;

/** Audit is append-only: no update or delete operations are exposed. */
public interface PermissionAuditEventRepository extends Repository<PermissionAuditEvent, String> {

    PermissionAuditEvent save(PermissionAuditEvent event);

    List<PermissionAuditEvent> saveAll(Iterable<PermissionAuditEvent> events);

    Page<PermissionAuditEvent> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<PermissionAuditEvent> findByTargetUserIdOrderByCreatedAtDesc(String targetUserId, Pageable pageable);
}
