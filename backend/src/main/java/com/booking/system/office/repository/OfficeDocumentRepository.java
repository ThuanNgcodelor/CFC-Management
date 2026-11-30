package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeDocument;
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
}
