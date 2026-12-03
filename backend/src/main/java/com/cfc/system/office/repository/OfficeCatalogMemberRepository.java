package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeCatalogMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeCatalogMemberRepository extends JpaRepository<OfficeCatalogMember, String> {
    List<OfficeCatalogMember> findByUserId(String userId);

    List<OfficeCatalogMember> findByCatalogId(String catalogId);
}
