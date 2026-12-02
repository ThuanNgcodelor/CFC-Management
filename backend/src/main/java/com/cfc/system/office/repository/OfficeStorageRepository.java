package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeStorage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeStorageRepository extends JpaRepository<OfficeStorage, String> {
    List<OfficeStorage> findAllByOrderByNameAsc();
}
