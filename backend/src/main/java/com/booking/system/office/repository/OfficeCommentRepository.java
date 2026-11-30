package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeCommentRepository extends JpaRepository<OfficeComment, String> {
    Page<OfficeComment> findByDocumentIdOrderByCreatedAtDesc(String documentId, Pageable pageable);
}
