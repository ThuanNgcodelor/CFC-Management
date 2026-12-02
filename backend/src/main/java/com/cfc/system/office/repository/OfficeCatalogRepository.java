package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeCatalog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeCatalogRepository extends JpaRepository<OfficeCatalog, String> {
    List<OfficeCatalog> findAllByOrderByCategoryAscNameAsc();
}
