package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OfficeImportBatchRepository extends JpaRepository<OfficeImportBatch, String> {
    List<OfficeImportBatch> findAllByOrderByCreatedAtDesc();
}
