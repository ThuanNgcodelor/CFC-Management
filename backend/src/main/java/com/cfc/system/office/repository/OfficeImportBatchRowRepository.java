package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeImportBatchRow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OfficeImportBatchRowRepository extends JpaRepository<OfficeImportBatchRow, String> {
    List<OfficeImportBatchRow> findByBatchIdOrderByRowNumberAsc(String batchId);
}
