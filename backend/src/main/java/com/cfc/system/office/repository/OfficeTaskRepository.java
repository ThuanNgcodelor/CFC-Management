package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeTaskRepository extends JpaRepository<OfficeTask, String> {
    List<OfficeTask> findByDocumentIdOrderByCreatedAtAsc(String documentId);

    long countByDocumentId(String documentId);

    void deleteByDocumentId(String documentId);
}
