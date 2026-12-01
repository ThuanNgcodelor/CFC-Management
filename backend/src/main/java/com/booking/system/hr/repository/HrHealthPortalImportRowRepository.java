package com.booking.system.hr.repository;

import com.booking.system.hr.entity.HrHealthPortalImportRow;
import com.booking.system.hr.enums.HrHealthPortalEmailStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.Collection;
import java.util.List;

public interface HrHealthPortalImportRowRepository extends HrRepository<HrHealthPortalImportRow, String> {

    @EntityGraph(attributePaths = "employee")
    Page<HrHealthPortalImportRow> findByBatch_IdOrderByRowNumber(String batchId, Pageable pageable);

    List<HrHealthPortalImportRow> findByEmployeeCodeInAndEmailStatus(
            Collection<String> employeeCodes, HrHealthPortalEmailStatus emailStatus);
}
