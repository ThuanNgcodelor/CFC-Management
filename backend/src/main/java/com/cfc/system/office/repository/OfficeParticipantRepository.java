package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeParticipantRepository extends JpaRepository<OfficeParticipant, String> {
    List<OfficeParticipant> findByDocumentIdOrderByCreatedAtAsc(String documentId);

    void deleteByDocumentId(String documentId);
}
