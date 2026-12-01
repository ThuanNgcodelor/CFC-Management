package com.booking.system.hr.repository;

import com.booking.system.hr.entity.HrHealthPortalImportRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

public interface HrHealthPortalImportRowRepository extends HrRepository<HrHealthPortalImportRow, String> {

    @EntityGraph(attributePaths = "employee")
    Page<HrHealthPortalImportRow> findByBatch_IdOrderByRowNumber(String batchId, Pageable pageable);
}
