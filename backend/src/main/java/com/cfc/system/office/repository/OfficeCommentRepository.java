package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficeCommentRepository extends JpaRepository<OfficeComment, String> {
    Page<OfficeComment> findByDocumentIdOrderByCreatedAtDesc(String documentId, Pageable pageable);

    void deleteByDocumentId(String documentId);
}
