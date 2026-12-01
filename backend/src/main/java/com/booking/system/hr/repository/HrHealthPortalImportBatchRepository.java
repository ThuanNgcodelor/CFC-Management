package com.booking.system.hr.repository;

import com.booking.system.hr.entity.HrHealthPortalImportBatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface HrHealthPortalImportBatchRepository extends HrRepository<HrHealthPortalImportBatch, String> {

    boolean existsByFileSha256(String fileSha256);

    Optional<HrHealthPortalImportBatch> findByFileSha256(String fileSha256);

    Page<HrHealthPortalImportBatch> findAllByOrderByUploadedAtDesc(Pageable pageable);
}
