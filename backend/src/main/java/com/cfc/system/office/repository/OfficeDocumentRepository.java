package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeTypes.Status;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeDocumentRepository extends JpaRepository<OfficeDocument, String> {
    // Every workflow change locks the document row, so approve/withdraw/upload never interleave.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from OfficeDocument d where d.id = :id")
    Optional<OfficeDocument> findForUpdate(String id);

    // Candidates for OfficeExpiryReminderService; each list excludes documents already
    // notified for that stage (expiryWarnedAt / expiryOverdueNotifiedAt not yet set).
    List<OfficeDocument> findByStatusAndArchivedFalseAndDeletedAtIsNullAndExpiryDateIsNotNullAndExpiryWarnedAtIsNull(
            Status status);

    List<OfficeDocument> findByStatusAndArchivedFalseAndDeletedAtIsNullAndExpiryDateIsNotNullAndExpiryOverdueNotifiedAtIsNull(
            Status status);
}
