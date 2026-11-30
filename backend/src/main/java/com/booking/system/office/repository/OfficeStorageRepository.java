package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeStorage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeStorageRepository extends JpaRepository<OfficeStorage, String> {
    List<OfficeStorage> findAllByOrderByNameAsc();
}
