package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeTaskRepository extends JpaRepository<OfficeTask, String> {
    List<OfficeTask> findByDocumentIdOrderByCreatedAtAsc(String documentId);

    long countByDocumentId(String documentId);
}
