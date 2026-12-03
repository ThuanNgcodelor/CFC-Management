package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeDocumentBook;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OfficeDocumentBookRepository extends JpaRepository<OfficeDocumentBook, String> {

    List<OfficeDocumentBook> findByStorageIdOrderByNameAsc(String storageId);

    List<OfficeDocumentBook> findAllByOrderByNameAsc();

    /**
     * Atomic row-level increment. The UPDATE statement itself takes an implicit lock on the row for
     * the rest of the caller's transaction, so concurrent document creates against the same book
     * serialize on that lock instead of retrying through optimistic @Version conflicts — see
     * DECISIONS.md (2026-12-03) for why this was chosen over a retry loop.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update OfficeDocumentBook b set b.counter = b.counter + 1 where b.id = :id and b.active = true")
    int increment(@Param("id") String id);
}
