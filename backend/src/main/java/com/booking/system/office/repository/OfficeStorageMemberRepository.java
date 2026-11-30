package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeStorageMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeStorageMemberRepository extends JpaRepository<OfficeStorageMember, String> {
    List<OfficeStorageMember> findByUserId(String userId);

    List<OfficeStorageMember> findByStorageId(String storageId);
}
