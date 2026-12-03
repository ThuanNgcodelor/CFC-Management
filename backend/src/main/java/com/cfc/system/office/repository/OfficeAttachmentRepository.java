package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeAttachmentRepository extends JpaRepository<OfficeAttachment, String> {
    List<OfficeAttachment> findByDocumentIdOrderByCreatedAtAsc(String documentId);

    long countByDocumentId(String documentId);

    List<OfficeAttachment> findByDocumentIdInOrderByDocumentIdAscCreatedAtAsc(Collection<String> documentIds);

    @org.springframework.data.jpa.repository.Query("select distinct a.documentId from OfficeAttachment a where a.documentId in :documentIds")
    List<String> findDocumentIdsWithAttachments(Collection<String> documentIds);

    void deleteByDocumentId(String documentId);
}
