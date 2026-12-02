package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeStorageMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeStorageMemberRepository extends JpaRepository<OfficeStorageMember, String> {
    List<OfficeStorageMember> findByUserId(String userId);

    List<OfficeStorageMember> findByStorageId(String storageId);
}
