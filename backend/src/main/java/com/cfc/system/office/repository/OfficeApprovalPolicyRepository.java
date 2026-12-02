package com.cfc.system.office.repository;

import com.cfc.system.office.entity.OfficeApprovalPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeApprovalPolicyRepository extends JpaRepository<OfficeApprovalPolicy, String> {
    List<OfficeApprovalPolicy> findByScopeKeyIn(Collection<String> scopeKeys);
}
